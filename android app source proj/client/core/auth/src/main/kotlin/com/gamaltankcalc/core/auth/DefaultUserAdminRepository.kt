package com.gamaltankcalc.core.auth

import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.AuthSession
import com.gamaltankcalc.core.auth.domain.ManagedUser
import com.gamaltankcalc.core.auth.domain.UserAdminRepository
import com.gamaltankcalc.core.auth.local.SecureSessionStore
import com.gamaltankcalc.core.auth.remote.AuthHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Talks to the admin_* actions on the Apps Script backend.
 *
 * Design notes:
 *  - The caller never supplies a username to prove identity. Identity comes from
 *    the stored session token, which this class reads from secure storage on
 *    every call. There is no "currentUser" parameter to spoof.
 *  - A missing or expired session fails BEFORE any network traffic, so the app
 *    cannot accidentally issue an unauthenticated admin request.
 *  - The server re-checks the role independently. Everything here is convenience.
 */
class DefaultUserAdminRepository(
    private val sessionStore: SecureSessionStore,
    private val endpointProvider: () -> String?,
    private val httpClientFactory: (String?) -> AuthHttpClient = { AuthHttpClient(it) },
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
) : UserAdminRepository {

    // ---- wire shapes -------------------------------------------------------

    @Serializable
    private data class ListUsersRequest(
        val action: String = "admin_list_users",
        val token: String,
        @SerialName("device_id") val deviceId: String
    )

    @Serializable
    private data class CreateUserRequest(
        val action: String = "admin_create_user",
        val token: String,
        @SerialName("device_id") val deviceId: String,
        val username: String,
        val password: String,
        @SerialName("display_name") val displayName: String,
        val role: String,
        @SerialName("max_devices") val maxDevices: Int
    )

    @Serializable
    private data class SetPasswordRequest(
        val action: String = "admin_set_password",
        val token: String,
        @SerialName("device_id") val deviceId: String,
        @SerialName("target_username") val targetUsername: String,
        @SerialName("new_password") val newPassword: String
    )

    @Serializable
    private data class SetStatusRequest(
        val action: String = "admin_set_status",
        val token: String,
        @SerialName("device_id") val deviceId: String,
        @SerialName("target_username") val targetUsername: String,
        val status: String
    )

    @Serializable
    private data class SetRoleRequest(
        val action: String = "admin_set_role",
        val token: String,
        @SerialName("device_id") val deviceId: String,
        @SerialName("target_username") val targetUsername: String,
        val role: String
    )

    @Serializable
    private data class ReleaseDevicesRequest(
        val action: String = "admin_release_devices",
        val token: String,
        @SerialName("device_id") val deviceId: String,
        @SerialName("target_username") val targetUsername: String
    )

    @Serializable
    private data class AdminEnvelope(
        val ok: kotlinx.serialization.json.JsonElement? = null,
        val code: String? = null,
        val message: String? = null,
        val users: List<ManagedUserDto>? = null,
        val released: Int? = null
    )

    @Serializable
    private data class ManagedUserDto(
        @SerialName("user_id") val userId: String? = null,
        val username: String? = null,
        @SerialName("display_name") val displayName: String? = null,
        val role: String? = null,
        val status: String? = null,
        @SerialName("max_devices") val maxDevices: Int? = null,
        @SerialName("active_devices") val activeDevices: Int? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("last_login_at") val lastLoginAt: String? = null
    )

    // ---- transport ---------------------------------------------------------

    /**
     * Reads the live session, refusing locally when it is absent or expired.
     * Returns the token/device pair every admin request needs.
     */
    private fun currentSession(): AuthResult<AuthSession> {
        val outcome = sessionStore.read()
        val session = (outcome as? SecureSessionStore.ReadOutcome.Present)?.session
            ?: return AuthResult.Failure(
                AuthErrorCode.SESSION_EXPIRED,
                diagnostic = "no_local_session"
            )
        if (session.isExpiredAt(System.currentTimeMillis())) {
            return AuthResult.Failure(AuthErrorCode.SESSION_EXPIRED, diagnostic = "local_expired")
        }
        return AuthResult.Success(session)
    }

    /** Sends a request and normalises the envelope into [AuthResult]. */
    private suspend fun send(bodyJson: String): AuthResult<AdminEnvelope> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        // Guard against a caller building a request without going through
        // currentSession(); the body must already contain this device's id.
        if (!bodyJson.contains(session.deviceId)) {
            return AuthResult.Failure(
                AuthErrorCode.LOCAL_DEVICE_MISMATCH,
                diagnostic = "device_not_bound"
            )
        }

        val http = try {
            httpClientFactory(endpointProvider()).post(bodyJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return AuthResult.Failure(AuthErrorCode.NETWORK_ERROR, diagnostic = "transport")
        }

        return when (http) {
            is AuthResult.Failure -> http
            is AuthResult.Success -> parseEnvelope(http.value)
        }
    }

    private fun parseEnvelope(raw: String?): AuthResult<AdminEnvelope> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) {
            return AuthResult.Failure(AuthErrorCode.MALFORMED_RESPONSE, diagnostic = "empty")
        }
        val envelope = try {
            json.decodeFromString(AdminEnvelope.serializer(), text)
        } catch (e: Exception) {
            return AuthResult.Failure(AuthErrorCode.MALFORMED_RESPONSE, diagnostic = "unparseable")
        }

        return when (val flag = strictBoolean(envelope.ok)) {
            true -> AuthResult.Success(envelope)
            false -> AuthResult.Failure(
                code = AuthErrorCode.fromWire(envelope.code),
                serverMessage = envelope.message?.takeIf { it.isNotBlank() },
                diagnostic = "server_refused"
            )
            null -> AuthResult.Failure(AuthErrorCode.MALFORMED_RESPONSE, diagnostic = "missing_ok")
        }
    }

    /** `ok` must be a real JSON boolean; anything else is a contract violation. */
    private fun strictBoolean(element: kotlinx.serialization.json.JsonElement?): Boolean? {
        val primitive = element as? kotlinx.serialization.json.JsonPrimitive ?: return null
        return when (primitive.content) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    // ---- operations --------------------------------------------------------

    override suspend fun listUsers(): AuthResult<List<ManagedUser>> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        val body = json.encodeToString(
            ListUsersRequest.serializer(),
            ListUsersRequest(token = session.token, deviceId = session.deviceId)
        )
        return when (val envelope = send(body)) {
            is AuthResult.Failure -> envelope
            is AuthResult.Success -> {
                val dtos = envelope.value.users ?: emptyList()
                AuthResult.Success(
                    dtos.map {
                        ManagedUser(
                            userId = it.userId.orEmpty(),
                            username = it.username.orEmpty(),
                            displayName = it.displayName.orEmpty(),
                            role = it.role?.ifBlank { ManagedUser.ROLE_USER } ?: ManagedUser.ROLE_USER,
                            status = it.status?.ifBlank { ManagedUser.STATUS_ACTIVE }
                                ?: ManagedUser.STATUS_ACTIVE,
                            maxDevices = it.maxDevices ?: 0,
                            activeDevices = it.activeDevices ?: 0,
                            createdAt = it.createdAt.orEmpty(),
                            lastLoginAt = it.lastLoginAt.orEmpty()
                        )
                    }
                )
            }
        }
    }

    override suspend fun createUser(
        username: String,
        password: String,
        displayName: String,
        role: String,
        maxDevices: Int
    ): AuthResult<Unit> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        val body = json.encodeToString(
            CreateUserRequest.serializer(),
            CreateUserRequest(
                token = session.token,
                deviceId = session.deviceId,
                username = username.trim(),
                password = password,
                displayName = displayName.trim().ifEmpty { username.trim() },
                role = role,
                maxDevices = maxDevices
            )
        )
        return when (val r = send(body)) {
            is AuthResult.Failure -> r
            is AuthResult.Success -> AuthResult.Success(Unit)
        }
    }

    override suspend fun setPassword(targetUsername: String, newPassword: String): AuthResult<Unit> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        val body = json.encodeToString(
            SetPasswordRequest.serializer(),
            SetPasswordRequest(
                token = session.token,
                deviceId = session.deviceId,
                targetUsername = targetUsername,
                newPassword = newPassword
            )
        )
        return when (val r = send(body)) {
            is AuthResult.Failure -> r
            is AuthResult.Success -> AuthResult.Success(Unit)
        }
    }

    override suspend fun setStatus(targetUsername: String, status: String): AuthResult<Unit> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        val body = json.encodeToString(
            SetStatusRequest.serializer(),
            SetStatusRequest(
                token = session.token,
                deviceId = session.deviceId,
                targetUsername = targetUsername,
                status = status
            )
        )
        return when (val r = send(body)) {
            is AuthResult.Failure -> r
            is AuthResult.Success -> AuthResult.Success(Unit)
        }
    }

    override suspend fun setRole(targetUsername: String, role: String): AuthResult<Unit> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        val body = json.encodeToString(
            SetRoleRequest.serializer(),
            SetRoleRequest(
                token = session.token,
                deviceId = session.deviceId,
                targetUsername = targetUsername,
                role = role
            )
        )
        return when (val r = send(body)) {
            is AuthResult.Failure -> r
            is AuthResult.Success -> AuthResult.Success(Unit)
        }
    }

    override suspend fun releaseDevices(targetUsername: String): AuthResult<Int> {
        val session = when (val s = currentSession()) {
            is AuthResult.Failure -> return s
            is AuthResult.Success -> s.value
        }
        val body = json.encodeToString(
            ReleaseDevicesRequest.serializer(),
            ReleaseDevicesRequest(
                token = session.token,
                deviceId = session.deviceId,
                targetUsername = targetUsername
            )
        )
        return when (val r = send(body)) {
            is AuthResult.Failure -> r
            is AuthResult.Success -> AuthResult.Success(r.value.released ?: 0)
        }
    }
}
