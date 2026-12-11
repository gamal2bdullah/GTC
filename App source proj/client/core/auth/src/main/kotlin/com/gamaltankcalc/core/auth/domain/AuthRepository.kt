package com.gamaltankcalc.core.auth.domain

import kotlinx.coroutines.flow.StateFlow

/**
 * The single authoritative authentication source (Section 8.3).
 *
 * Exactly one instance exists per process; every screen observes [state] and no screen
 * decides authentication on its own.
 */
interface AuthRepository {

    /** Authoritative auth state; hot, replayable. */
    val state: StateFlow<AuthState>

    /** Health/clock source, injectable for deterministic tests. */
    fun nowEpochMillis(): Long

    /**
     * Restore from secure storage and, when reachable, verify with the server.
     * Idempotent: repeated calls while already resolved are no-ops.
     */
    suspend fun restoreSession()

    /** Perform a login. Single-flight; a second concurrent call is rejected. */
    suspend fun login(username: String, password: String): AuthResult<AuthIdentity>

    /**
     * Re-check the current session with the server.
     * Used by protected actions and by an explicit "retry" affordance.
     */
    suspend fun verifyCurrentSession(): AuthResult<Unit>

    /** Best-effort remote logout, then unconditional local cleanup. */
    suspend fun logout(): LogoutOutcome

    /** True when the current session has a live, unexpired local record. */
    fun hasUnexpiredLocalSession(): Boolean

    data class LogoutOutcome(
        /** Whether the server explicitly acknowledged the release. */
        val remoteConfirmed: Boolean,
        /** Non-null when the remote call failed; local logout always succeeded. */
        val remoteError: AuthErrorCode? = null
    )
}
