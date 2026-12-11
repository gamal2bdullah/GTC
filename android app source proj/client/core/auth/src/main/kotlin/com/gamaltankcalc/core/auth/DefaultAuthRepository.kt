package com.gamaltankcalc.core.auth

import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthIdentity
import com.gamaltankcalc.core.auth.domain.AuthRepository
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.AuthSession
import com.gamaltankcalc.core.auth.domain.AuthState
import com.gamaltankcalc.core.auth.local.InstallIdStore
import com.gamaltankcalc.core.auth.local.SecureSessionStore
import com.gamaltankcalc.core.auth.remote.AuthHttpClient
import com.gamaltankcalc.core.auth.remote.AuthResponseParser
import com.gamaltankcalc.core.auth.remote.LoginRequest
import com.gamaltankcalc.core.auth.remote.LogoutRequest
import com.gamaltankcalc.core.auth.remote.VerifySessionRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Production implementation of [AuthRepository].
 *
 * Concurrency model (Section 13.4):
 *  - [operationMutex] serialises login / restore / verify / logout so the four can never
 *    interleave into an inconsistent state.
 *  - [generation] is bumped on every logout and on every new operation. Any in-flight
 *    response carrying a stale generation is discarded, so a slow `verify_session` can
 *    never resurrect a session that logout already destroyed.
 *  - A second concurrent login returns immediately instead of issuing a duplicate request.
 */
class DefaultAuthRepository(
    private val installIdStore: InstallIdStore,
    private val sessionStore: SecureSessionStore,
    private val parser: AuthResponseParser,
    // encodeDefaults MUST stay true: `action` is declared with a default value in the
    // request DTOs, and kotlinx.serialization omits default-valued fields unless told
    // otherwise. Without it the endpoint receives a request with no `action` key and
    // answers UNAUTHORIZED, which looks like a credential problem and is not.
    private val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    },
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** Resolves the endpoint for this build; may be null when unconfigured. */
    private val endpointProvider: () -> String?,
    /** Overridable for tests; defaults to the real transport. */
    private val httpClientFactory: (String?) -> AuthHttpClient = { AuthHttpClient(it) }
) : AuthRepository {

    private val _state = MutableStateFlow<AuthState>(AuthState.Initializing)
    override val state: StateFlow<AuthState> = _state.asStateFlow()

    private val operationMutex = Mutex()
    private val generation = java.util.concurrent.atomic.AtomicLong(0)

    private var activeSession: AuthSession? = null
    private var lastVerifiedEpochMillis: Long? = null

    override fun nowEpochMillis(): Long = clock()

    // -- startup -------------------------------------------------------------

    override suspend fun restoreSession() {
        if (_state.value.isResolved) return

        operationMutex.withLock {
            if (_state.value.isResolved) return

            _state.value = AuthState.LoadingStoredSession

            // Reading the install id may generate one; it must never throw.
            val deviceId = try {
                installIdStore.getOrCreate()
            } catch (e: Exception) {
                _state.value = AuthState.SecureStorageFailure("install_id_unavailable")
                return
            }

            when (val outcome = sessionStore.read()) {
                is SecureSessionStore.ReadOutcome.Absent -> {
                    _state.value = AuthState.Unauthenticated()
                }

                is SecureSessionStore.ReadOutcome.Corrupt,
                is SecureSessionStore.ReadOutcome.Unavailable -> {
                    // Corrupt or unreadable auth data: fail closed to login, keep engineering data.
                    _state.value = AuthState.Unauthenticated(AuthErrorCode.SECURE_STORAGE_FAILURE)
                }

                is SecureSessionStore.ReadOutcome.Present -> {
                    val stored = outcome.session

                    // Device binding sanity: a session restored onto a different install
                    // (e.g. via a backup restore that slipped through) is not usable.
                    if (stored.deviceId != deviceId) {
                        sessionStore.clear()
                        _state.value = AuthState.Unauthenticated(AuthErrorCode.DEVICE_MISMATCH)
                        return
                    }

                    // Detect gross clock rollback: expiry recorded before issuance.
                    if (stored.expiresAtEpochMillis <= stored.issuedAtEpochMillis) {
                        sessionStore.clear()
                        _state.value = AuthState.Unauthenticated(AuthErrorCode.SESSION_EXPIRED)
                        return
                    }

                    if (stored.isExpiredAt(nowEpochMillis())) {
                        // Locally expired: do not represent as authenticated even offline.
                        sessionStore.clear()
                        _state.value = AuthState.Unauthenticated(AuthErrorCode.SESSION_EXPIRED)
                        return
                    }

                    activeSession = stored
                    verifyAfterRestore(stored)
                }
            }
        }
    }

    private suspend fun verifyAfterRestore(session: AuthSession) {
        _state.value = AuthState.VerifyingSession
        val gen = generation.get()

        when (val result = callVerify(session)) {
            is AuthResult.Success -> {
                if (gen != generation.get()) return // superseded by a logout
                val refreshed = result.value ?: session
                activeSession = refreshed
                lastVerifiedEpochMillis = nowEpochMillis()
                if (refreshed !== session) {
                    sessionStore.save(refreshed)
                }
                _state.value = AuthState.AuthenticatedOnline(refreshed.identity())
            }

            is AuthResult.Failure -> {
                if (gen != generation.get()) return
                when {
                    result.code.invalidatesSession -> {
                        sessionStore.clear()
                        activeSession = null
                        _state.value = AuthState.Unauthenticated(result.code)
                    }
                    // Transient: fall back to the locally unexpired session (Section 9.2).
                    result.code.isTransient ->
                        _state.value = AuthState.AuthenticatedOffline(
                            identity = session.identity(),
                            lastVerifiedEpochMillis = lastVerifiedEpochMillis
                        )
                    else -> {
                        sessionStore.clear()
                        activeSession = null
                        _state.value = AuthState.Unauthenticated(result.code)
                    }
                }
            }
        }
    }

    /**
     * A login attempt can only ever transition *into* the authenticated state. If the
     * user is already authenticated (a stale form submitting again), a rejection must be
     * reported to the caller without destroying the session that is still valid.
     */
    private fun publishLoginFailure(prior: AuthState, code: AuthErrorCode) {
        val wasAuthenticated =
            prior is AuthState.AuthenticatedOnline || prior is AuthState.AuthenticatedOffline
        _state.value = if (wasAuthenticated) prior else AuthState.Unauthenticated(code)
    }

    // -- login ---------------------------------------------------------------

    override suspend fun login(username: String, password: String): AuthResult<AuthIdentity> {
        val trimmedUser = username.trim()
        if (trimmedUser.isEmpty() || password.isEmpty()) {
            return AuthResult.Failure(AuthErrorCode.INVALID_CREDENTIALS, diagnostic = "empty_input")
        }

        // Single-flight: refuse rather than queue, so rapid taps cannot create sessions.
        if (!operationMutex.tryLock()) {
            return AuthResult.Failure(AuthErrorCode.CANCELLED, diagnostic = "login_in_flight")
        }

        try {
            val gen = generation.get()
            // Captured before the transition below, because Authenticating overwrites it.
            val priorState = _state.value
            _state.value = AuthState.Authenticating

            val deviceId = try {
                installIdStore.getOrCreate()
            } catch (e: Exception) {
                _state.value = AuthState.SecureStorageFailure("install_id_unavailable")
                return AuthResult.Failure(AuthErrorCode.SECURE_STORAGE_FAILURE)
            }

            val request = LoginRequest(username = trimmedUser, password = password, deviceId = deviceId)
            val body = json.encodeToString(LoginRequest.serializer(), request)

            val httpResult = httpClientFactory(endpointProvider()).post(body)
            return when (httpResult) {
                is AuthResult.Failure -> {
                    publishLoginFailure(priorState, httpResult.code)
                    httpResult
                }

                is AuthResult.Success -> {
                    val parsed = parser.parseAuthenticated(
                        rawBody = httpResult.value,
                        expectedDeviceId = deviceId,
                        nowEpochMillis = nowEpochMillis()
                    )
                    when (parsed) {
                        is AuthResult.Failure -> {
                            publishLoginFailure(priorState, parsed.code)
                            parsed
                        }

                        is AuthResult.Success -> {
                            // Persist BEFORE publishing authenticated state.
                            val saved = sessionStore.save(parsed.value)
                            if (saved.isFailure) {
                                // Remote success but we cannot store it safely: do not enter
                                // the app with an unpersisted token. Best-effort remote logout.
                                bestEffortRemoteLogout(parsed.value, deviceId)
                                _state.value = AuthState.SecureStorageFailure("session_write_failed")
                                AuthResult.Failure(AuthErrorCode.SECURE_STORAGE_FAILURE)
                            } else {
                                if (gen != generation.get()) {
                                    // Logout raced us; do not publish.
                                    sessionStore.clear()
                                    return AuthResult.Failure(AuthErrorCode.CANCELLED)
                                }
                                activeSession = parsed.value
                                lastVerifiedEpochMillis = nowEpochMillis()
                                _state.value = AuthState.AuthenticatedOnline(parsed.value.identity())
                                AuthResult.Success(parsed.value.identity())
                            }
                        }
                    }
                }
            }
        } finally {
            operationMutex.unlock()
        }
    }

    // -- verify --------------------------------------------------------------

    override suspend fun verifyCurrentSession(): AuthResult<Unit> {
        val session = activeSession
            ?: return AuthResult.Failure(AuthErrorCode.UNAUTHORIZED, diagnostic = "no_active_session")

        if (!operationMutex.tryLock()) {
            // A verify is already running; do not stack requests.
            return AuthResult.Failure(AuthErrorCode.CANCELLED, diagnostic = "verify_in_flight")
        }

        try {
            val gen = generation.get()
            _state.value = AuthState.VerifyingSession

            return when (val result = callVerify(session)) {
                is AuthResult.Success -> {
                    if (gen != generation.get()) return AuthResult.Failure(AuthErrorCode.CANCELLED)
                    val refreshed = result.value ?: session
                    activeSession = refreshed
                    lastVerifiedEpochMillis = nowEpochMillis()
                    _state.value = AuthState.AuthenticatedOnline(refreshed.identity())
                    AuthResult.Success(Unit)
                }

                is AuthResult.Failure -> {
                    if (gen != generation.get()) return AuthResult.Failure(AuthErrorCode.CANCELLED)
                    when {
                        result.code.invalidatesSession -> {
                            sessionStore.clear()
                            activeSession = null
                            _state.value = AuthState.Unauthenticated(result.code)
                        }
                        result.code.isTransient && !session.isExpiredAt(nowEpochMillis()) ->
                            _state.value = AuthState.AuthenticatedOffline(
                                identity = session.identity(),
                                lastVerifiedEpochMillis = lastVerifiedEpochMillis
                            )
                        result.code.isTransient -> {
                            sessionStore.clear()
                            activeSession = null
                            _state.value = AuthState.Unauthenticated(AuthErrorCode.SESSION_EXPIRED)
                        }
                        else -> {
                            _state.value = AuthState.Unauthenticated(result.code)
                        }
                    }
                    result
                }
            }
        } finally {
            operationMutex.unlock()
        }
    }

    // -- logout --------------------------------------------------------------

    override suspend fun logout(): AuthRepository.LogoutOutcome {
        // Bump first: any in-flight verify/login becomes stale immediately.
        val gen = generation.incrementAndGet()

        val session = activeSession
        val deviceId = runCatching { installIdStore.peek() }.getOrNull()

        _state.value = AuthState.LoggingOut

        var remoteConfirmed = false
        var remoteError: AuthErrorCode? = null

        if (session != null && deviceId != null) {
            val request = LogoutRequest(
                token = session.token,
                username = session.username,
                deviceId = deviceId
            )
            val body = json.encodeToString(LogoutRequest.serializer(), request)
            when (val httpResult = httpClientFactory(endpointProvider()).post(body)) {
                is AuthResult.Success -> when (val parsed = parser.parseLogout(httpResult.value)) {
                    is AuthResult.Success -> remoteConfirmed = true
                    is AuthResult.Failure -> remoteError = parsed.code
                }
                is AuthResult.Failure -> remoteError = httpResult.code
            }
        } else {
            remoteError = AuthErrorCode.UNAUTHORIZED
        }

        // Local cleanup is unconditional and must not depend on the network.
        sessionStore.clear()
        activeSession = null
        lastVerifiedEpochMillis = null
        _state.value = AuthState.Unauthenticated()

        // Guard against a late operation having completed during cleanup.
        if (gen != generation.get()) {
            sessionStore.clear()
            activeSession = null
        }

        return AuthRepository.LogoutOutcome(
            remoteConfirmed = remoteConfirmed,
            remoteError = if (remoteConfirmed) null else remoteError
        )
    }

    override fun hasUnexpiredLocalSession(): Boolean {
        val session = activeSession ?: return false
        return !session.isExpiredAt(nowEpochMillis())
    }

    // -- internals -----------------------------------------------------------

    private suspend fun callVerify(session: AuthSession): AuthResult<AuthSession?> {
        val deviceId = runCatching { installIdStore.getOrCreate() }.getOrNull()
            ?: return AuthResult.Failure(AuthErrorCode.SECURE_STORAGE_FAILURE)

        val request = VerifySessionRequest(token = session.token, deviceId = deviceId)
        val body = json.encodeToString(VerifySessionRequest.serializer(), request)

        return when (val httpResult = httpClientFactory(endpointProvider()).post(body)) {
            is AuthResult.Failure -> httpResult
            is AuthResult.Success -> parser.parseVerification(
                rawBody = httpResult.value,
                expectedDeviceId = deviceId,
                nowEpochMillis = nowEpochMillis()
            )
        }
    }

    private suspend fun bestEffortRemoteLogout(session: AuthSession, deviceId: String) {
        try {
            val request = LogoutRequest(
                token = session.token,
                username = session.username,
                deviceId = deviceId
            )
            val body = json.encodeToString(LogoutRequest.serializer(), request)
            httpClientFactory(endpointProvider()).post(body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort only; never surfaced and never contains the token.
        }
    }
}

private fun AuthSession.identity(): AuthIdentity = AuthIdentity(
    userId = userId,
    username = username,
    deviceId = deviceId,
    maxDevices = maxDevices,
    role = role
)
