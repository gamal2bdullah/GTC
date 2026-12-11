package com.gamaltankcalc.core.auth.domain

/**
 * The single authoritative authentication state (Section 8.1).
 *
 * A closed sealed hierarchy is used instead of a set of independent Booleans so that
 * contradictory combinations (e.g. "authenticated" and "logging out" simultaneously)
 * are not representable.
 */
sealed interface AuthState {

    /** Cold start; nothing resolved yet. */
    data object Initializing : AuthState

    /** Reading the encrypted session record from secure storage. */
    data object LoadingStoredSession : AuthState

    /** A stored session exists and a `verify_session` call is in flight. */
    data object VerifyingSession : AuthState

    /** No valid session. [reason] explains why, when there is something worth telling the user. */
    data class Unauthenticated(val reason: AuthErrorCode? = null) : AuthState

    /** A login request is in flight. */
    data object Authenticating : AuthState

    /** Session confirmed by the server during this process lifetime. */
    data class AuthenticatedOnline(val identity: AuthIdentity) : AuthState

    /**
     * A locally unexpired session is being used without fresh server confirmation because
     * the endpoint was unreachable. This must never be presented as server-verified.
     */
    data class AuthenticatedOffline(
        val identity: AuthIdentity,
        val lastVerifiedEpochMillis: Long?
    ) : AuthState

    /** A logout is in flight; duplicate logout must be rejected. */
    data object LoggingOut : AuthState

    /** Secure storage could not be read or written; authentication cannot proceed safely. */
    data class SecureStorageFailure(val diagnostic: String? = null) : AuthState;

    /** Convenience: any state in which protected UI may be shown. */
    val isAuthenticated: Boolean
        get() = this is AuthenticatedOnline || this is AuthenticatedOffline

    /** Convenience: any state in which the gate must block protected UI. */
    val isResolved: Boolean
        get() = this !is Initializing && this !is LoadingStoredSession
}
