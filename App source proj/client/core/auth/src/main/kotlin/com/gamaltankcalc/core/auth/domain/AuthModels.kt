package com.gamaltankcalc.core.auth.domain

import java.util.concurrent.TimeUnit

/**
 * Validated, immutable representation of an authenticated server session.
 *
 * This type is only ever constructed by the response validator after every contract field
 * has been checked. It is never built from partially-parsed or user-supplied data.
 *
 * [token] is deliberately excluded from [toString] so that accidental logging of this data
 * class can never leak a session secret.
 */
data class AuthSession(
    val token: String,
    val userId: String,
    val username: String,
    val deviceId: String,
    val maxDevices: Int?,
    /** Wall-clock time (epoch millis) at which the server response was received. */
    val issuedAtEpochMillis: Long,
    /** Local absolute expiry derived from the server's relative `expires_in`. */
    val expiresAtEpochMillis: Long,
    /** Role at sign-in; absent means "user". UI gating only, never authorization. */
    val role: String = AuthIdentity.ROLE_USER
) {
    fun isExpiredAt(nowEpochMillis: Long): Boolean = nowEpochMillis >= expiresAtEpochMillis

    /** Remaining lifetime in seconds; never negative. */
    fun remainingSecondsAt(nowEpochMillis: Long): Long =
        ((expiresAtEpochMillis - nowEpochMillis) / 1000L).coerceAtLeast(0L)

    override fun toString(): String =
        "AuthSession(token=***, userId=$userId, username=$username, " +
            "deviceId=$deviceId, maxDevices=$maxDevices, expiresAt=$expiresAtEpochMillis)"
}

/**
 * Identity and non-secret metadata of a session, safe to render in the UI.
 */
data class AuthIdentity(
    val userId: String,
    val username: String,
    val deviceId: String,
    val maxDevices: Int?,
    /**
     * Role reported by the server at sign-in. Defaults to "user" when the
     * deployment does not send one, so an unknown or missing role never grants
     * access to administrative screens.
     */
    val role: String = ROLE_USER
) {
    /** Convenience for UI gating. The server enforces this independently. */
    val isAdmin: Boolean get() = role.equals(ROLE_ADMIN, ignoreCase = true)

    companion object {
        const val ROLE_ADMIN = "admin"
        const val ROLE_USER = "user"
    }
}

/**
 * Stable, transport- and contract-level error taxonomy.
 *
 * Server-originated codes and client-classified transport/contract failures are kept in a
 * single closed set so that every surface (state machine, UI, tests) maps them identically.
 */
enum class AuthErrorCode(val wireCode: String?) {
    INVALID_CREDENTIALS("INVALID_CREDENTIALS"),
    ACCOUNT_DISABLED("ACCOUNT_DISABLED"),
    DEVICE_LIMIT_REACHED("DEVICE_LIMIT_REACHED"),
    SESSION_EXPIRED("SESSION_EXPIRED"),
    DEVICE_MISMATCH("DEVICE_MISMATCH"),
    ACCESS_REVOKED("ACCESS_REVOKED"),
    UNAUTHORIZED("UNAUTHORIZED"),
    NETWORK_ERROR("NETWORK_ERROR"),
    SERVER_ERROR("SERVER_ERROR"),

    /** Client-side: endpoint unreachable, DNS, TLS, socket, timeout. */
    TRANSPORT_FAILURE(null),

    /** Client-side: body was not valid JSON / wrong shape / wrong types. */
    MALFORMED_RESPONSE(null),

    /** Client-side: device id in the response does not match the local install id. */
    LOCAL_DEVICE_MISMATCH(null),

    /** Client-side: Keystore-backed storage unavailable or corrupt. */
    SECURE_STORAGE_FAILURE(null),

    /** Client-side: request was cancelled or superseded. */
    CANCELLED(null),

    /** Client-side: no endpoint configured for this build. */
    MISSING_CONFIGURATION(null),

    UNKNOWN(null);

    /**
     * True when the server has explicitly determined that the session is no longer
     * authorized. These must invalidate the local session.
     *
     * Note: [INVALID_CREDENTIALS] and [DEVICE_LIMIT_REACHED] are deliberately excluded —
     * they are login-time failures and must not erase an unrelated valid session or the
     * install identifier.
     */
    val invalidatesSession: Boolean
        get() = when (this) {
            SESSION_EXPIRED, DEVICE_MISMATCH, ACCESS_REVOKED, ACCOUNT_DISABLED, UNAUTHORIZED -> true
            else -> false
        }

    /** True for failures that are plausibly transient and must not be treated as revocation. */
    val isTransient: Boolean
        get() = when (this) {
            NETWORK_ERROR, SERVER_ERROR, TRANSPORT_FAILURE -> true
            else -> false
        }

    companion object {
        fun fromWire(code: String?): AuthErrorCode {
            if (code == null) return UNKNOWN
            return entries.firstOrNull { it.wireCode == code } ?: UNKNOWN
        }
    }
}

/**
 * Typed result of a single authentication operation.
 */
sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>

    data class Failure(
        val code: AuthErrorCode,
        /** Server-supplied message, already sanitised for display fallback. Never raw JSON. */
        val serverMessage: String? = null,
        /** Non-sensitive diagnostic detail for logging. Must never contain secrets. */
        val diagnostic: String? = null
    ) : AuthResult<Nothing>
}

/** Bounded, documented HTTP timeouts (Section 13.3). */
object AuthTimeouts {
    val CONNECT_SECONDS: Long = 15
    val READ_SECONDS: Long = 20
    val WRITE_SECONDS: Long = 20
    val CALL_SECONDS: Long = 45

    /** A single login/logout attempt; login is never auto-retried with credentials. */
    const val MAX_REDIRECTS: Int = 3

    /** Upper bound for a response body we are willing to buffer. */
    const val MAX_BODY_BYTES: Long = 256L * 1024L

    fun callMillis(): Long = TimeUnit.SECONDS.toMillis(CALL_SECONDS)
}
