package com.gamaltankcalc.core.auth.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Request payloads. Field names are fixed by the supplied contract (Section 4.2) and must
 * not be renamed or extended without an explicit contract revision.
 */
@Serializable
data class LoginRequest(
    val action: String = ACTION_LOGIN,
    val username: String,
    val password: String,
    @SerialName("device_id") val deviceId: String
) {
    /** Prevents the password from ever appearing in logs or crash reports. */
    override fun toString(): String =
        "LoginRequest(action=$action, username=$username, password=***, deviceId=$deviceId)"

    companion object {
        const val ACTION_LOGIN = "login"
    }
}

@Serializable
data class VerifySessionRequest(
    val action: String = ACTION_VERIFY,
    val token: String,
    @SerialName("device_id") val deviceId: String
) {
    override fun toString(): String =
        "VerifySessionRequest(action=$action, token=***, deviceId=$deviceId)"

    companion object {
        const val ACTION_VERIFY = "verify_session"
    }
}

@Serializable
data class LogoutRequest(
    val action: String = ACTION_LOGOUT,
    val token: String,
    val username: String,
    @SerialName("device_id") val deviceId: String
) {
    override fun toString(): String =
        "LogoutRequest(action=$action, token=***, username=$username, deviceId=$deviceId)"

    companion object {
        const val ACTION_LOGOUT = "logout"
    }
}

/**
 * Raw success envelope (Section 4.3).
 *
 * Every field is nullable because the wire is attacker- and misconfiguration-controlled:
 * a missing or wrongly-typed field must surface as a validation failure, never as a
 * half-built session.
 */
@Serializable
data class EnvelopeDto(
    @SerialName("ok") val ok: kotlinx.serialization.json.JsonElement? = null,
    val message: String? = null,
    val session: SessionDto? = null,
    val code: String? = null
)

@Serializable
data class SessionDto(
    val token: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("user_id") val userId: String? = null,
    val username: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("max_devices") val maxDevices: Int? = null,
    /**
     * Account role. Optional on purpose: a deployment predating this field keeps
     * working, and an unknown value is treated as "not an admin" by the UI gate
     * rather than crashing the session. Never trusted for authorization — the
     * server re-derives the role from the sheet on every admin request.
     */
    val role: String? = null
)
