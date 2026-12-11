package com.gamaltankcalc.core.auth.remote

import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.AuthIdentity
import com.gamaltankcalc.core.auth.domain.AuthSession
import kotlinx.serialization.json.Json

/**
 * Single defensive parser for every auth response (Section 13.5).
 *
 * Contract rules enforced here — and nowhere else — so that no caller can accidentally
 * accept a partially valid payload:
 *
 *  - `ok` must be present and a JSON boolean.
 *  - Success requires `ok == true` *and* a fully valid `session` object.
 *  - `token` non-empty string; `user_id` non-empty; `username` non-empty.
 *  - `expires_in` positive and within [MAX_EXPIRES_IN_SECONDS].
 *  - `device_id` must equal the locally persisted install id.
 *  - `max_devices`, when present, must be a positive integer.
 *
 * An HTTP 200 carrying HTML, an empty body, or malformed JSON is a failure — the JSON
 * contract is authoritative, not the status code.
 */
class AuthResponseParser(
    private val json: Json = defaultJson
) {

    fun parseAuthenticated(
        rawBody: String?,
        expectedDeviceId: String,
        nowEpochMillis: Long
    ): AuthResult<AuthSession> {
        fun failAuth(diagnostic: String): AuthResult.Failure =
            AuthResult.Failure(code = AuthErrorCode.MALFORMED_RESPONSE, diagnostic = diagnostic)

        val body = rawBody?.trim().orEmpty()
        if (body.isEmpty()) {
            return failAuth("Empty response body")
        }

        val envelope = try {
            json.decodeFromString(EnvelopeDto.serializer(), body)
        } catch (e: Exception) {
            // Covers HTML error pages, truncated JSON and wrong top-level shapes.
            return failAuth("Unparseable JSON")
        }

        val okFlag = strictBoolean(envelope.ok)
        if (okFlag == false) {
            val code = AuthErrorCode.fromWire(envelope.code)
            return AuthResult.Failure(
                code = code,
                serverMessage = envelope.message?.takeIf { it.isNotBlank() },
                diagnostic = "server_ok_false"
            )
        }
        if (okFlag == null) {
            // `ok` missing or not a boolean: the contract was not satisfied.
            return failAuth("Missing boolean 'ok'")
        }

        val session = envelope.session ?: return failAuth("Missing session object")

        val token = session.token?.takeIf { it.isNotBlank() } ?: return failAuth("Missing token")
        val userId = session.userId?.takeIf { it.isNotBlank() } ?: return failAuth("Missing user_id")
        val username = session.username?.takeIf { it.isNotBlank() } ?: return failAuth("Missing username")
        val deviceId = session.deviceId?.takeIf { it.isNotBlank() } ?: return failAuth("Missing device_id")

        val expiresIn = session.expiresIn ?: return failAuth("Missing expires_in")
        if (expiresIn <= 0L || expiresIn > MAX_EXPIRES_IN_SECONDS) {
            return failAuth("expires_in out of range")
        }

        val maxDevices = session.maxDevices
        if (maxDevices != null && maxDevices <= 0) {
            return failAuth("max_devices not positive")
        }

        // Device binding is a hard contract rule: a mismatched device_id is not ours to keep.
        if (deviceId != expectedDeviceId) {
            return AuthResult.Failure(
                code = AuthErrorCode.LOCAL_DEVICE_MISMATCH,
                diagnostic = "device_id_mismatch"
            )
        }

        val expiresAt = nowEpochMillis + expiresIn * 1000L
        return AuthResult.Success(
            AuthSession(
                token = token,
                userId = userId,
                username = username,
                deviceId = deviceId,
                maxDevices = maxDevices,
                issuedAtEpochMillis = nowEpochMillis,
                expiresAtEpochMillis = expiresAt,
                role = session.role?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                    ?: AuthIdentity.ROLE_USER
            )
        )
    }

    /**
     * Verify-session acceptance.
     *
     * The contract does not define an explicit verify response variant, so this accepts
     * only two unambiguous shapes: a fully valid session envelope, or a bare
     * `{"ok": true}` acknowledgement with no session object (Server Returns No Session —
     * see the engineering report, assumption A1). Anything else fails closed.
     */
    fun parseVerification(
        rawBody: String?,
        expectedDeviceId: String,
        nowEpochMillis: Long
    ): AuthResult<AuthSession?> {
        fun failVerify(code: AuthErrorCode, diagnostic: String): AuthResult.Failure =
            AuthResult.Failure(code = code, diagnostic = diagnostic)

        val body = rawBody?.trim().orEmpty()
        if (body.isEmpty()) {
            return failVerify(AuthErrorCode.MALFORMED_RESPONSE, "Empty verify body")
        }

        val envelope = try {
            json.decodeFromString(EnvelopeDto.serializer(), body)
        } catch (e: Exception) {
            return failVerify(AuthErrorCode.MALFORMED_RESPONSE, "Unparseable verify JSON")
        }

        val okFlag = strictBoolean(envelope.ok)
        if (okFlag == false) {
            return AuthResult.Failure(
                code = AuthErrorCode.fromWire(envelope.code),
                serverMessage = envelope.message?.takeIf { it.isNotBlank() },
                diagnostic = "verify_ok_false"
            )
        }
        if (okFlag == null) {
            return failVerify(AuthErrorCode.MALFORMED_RESPONSE, "Missing boolean 'ok' in verify")
        }

        return when (envelope.session) {
            null -> AuthResult.Success(null) // explicit acknowledgement, no session echoed
            else -> when (val parsed = parseAuthenticated(body, expectedDeviceId, nowEpochMillis)) {
                is AuthResult.Success -> AuthResult.Success(parsed.value)
                is AuthResult.Failure -> parsed
            }
        }
    }

    /**
     * Logout acknowledgement. A well-formed `ok:true` is success; an already-invalid token
     * counts as locally logged out because the desired end state is already achieved.
     */
    fun parseLogout(rawBody: String?): AuthResult<Unit> {
        fun failLogout(code: AuthErrorCode, diagnostic: String): AuthResult.Failure =
            AuthResult.Failure(code = code, diagnostic = diagnostic)

        val body = rawBody?.trim().orEmpty()
        if (body.isEmpty()) {
            return failLogout(AuthErrorCode.MALFORMED_RESPONSE, "Empty logout body")
        }
        val envelope = try {
            json.decodeFromString(EnvelopeDto.serializer(), body)
        } catch (e: Exception) {
            return failLogout(AuthErrorCode.MALFORMED_RESPONSE, "Unparseable logout JSON")
        }
        if (strictBoolean(envelope.ok) == true) return AuthResult.Success(Unit)

        val code = AuthErrorCode.fromWire(envelope.code)
        return when (code) {
            // Session already gone server-side: the local outcome we wanted is achieved.
            AuthErrorCode.SESSION_EXPIRED,
            AuthErrorCode.UNAUTHORIZED,
            AuthErrorCode.ACCESS_REVOKED -> AuthResult.Success(Unit)

            else -> AuthResult.Failure(
                code = code,
                serverMessage = envelope.message?.takeIf { it.isNotBlank() },
                diagnostic = "logout_ok_false"
            )
        }
    }

    /**
     * Accept only a real JSON boolean. A string "true" or number 1 is a contract violation,
     * not a truthy value.
     */
    private fun strictBoolean(element: kotlinx.serialization.json.JsonElement?): Boolean? {
        val primitive = element as? kotlinx.serialization.json.JsonPrimitive ?: return null
        if (primitive is kotlinx.serialization.json.JsonNull) return null
        return when (primitive.content) {
            "true" -> if (primitive.isString) null else true
            "false" -> if (primitive.isString) null else false
            else -> null
        }
    }

    companion object {
        /** 400 days. Bounds a hostile or misconfigured `expires_in` value. */
        const val MAX_EXPIRES_IN_SECONDS: Long = 400L * 24L * 60L * 60L

        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = false
            explicitNulls = false
        }
    }
}
