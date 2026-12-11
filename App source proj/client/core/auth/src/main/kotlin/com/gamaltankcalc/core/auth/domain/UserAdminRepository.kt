package com.gamaltankcalc.core.auth.domain

/**
 * One account as an administrator sees it.
 *
 * Deliberately carries no password material: the server never sends a hash or
 * salt, and this model has nowhere to put one if it did.
 */
data class ManagedUser(
    val userId: String,
    val username: String,
    val displayName: String,
    val role: String,
    val status: String,
    val maxDevices: Int,
    val activeDevices: Int,
    val createdAt: String,
    val lastLoginAt: String
) {
    /** True when this account can still administer the system. */
    val isActiveAdmin: Boolean
        get() = role.equals("admin", ignoreCase = true) &&
            status.equals("active", ignoreCase = true)

    val isActive: Boolean get() = status.equals("active", ignoreCase = true)

    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_DISABLED = "disabled"
        const val STATUS_SUSPENDED = "suspended"
        const val ROLE_ADMIN = "admin"
        const val ROLE_USER = "user"
    }
}

/**
 * What the admin screen may ask the server to do.
 *
 * Every operation is authorized server-side from the session token. Nothing here
 * implies the caller's own permission — the UI hides these affordances for
 * non-admins, and the server refuses them regardless.
 */
interface UserAdminRepository {

    /** Lists every account. Requires an admin session. */
    suspend fun listUsers(): AuthResult<List<ManagedUser>>

    /**
     * Creates an account.
     *
     * @param maxDevices seats the account may occupy; 1–10.
     * @param role [ManagedUser.ROLE_USER] or [ManagedUser.ROLE_ADMIN].
     */
    suspend fun createUser(
        username: String,
        password: String,
        displayName: String,
        role: String,
        maxDevices: Int
    ): AuthResult<Unit>

    /** Resets another account's password and revokes its sessions. */
    suspend fun setPassword(targetUsername: String, newPassword: String): AuthResult<Unit>

    /** Enables, disables or suspends another account. */
    suspend fun setStatus(targetUsername: String, status: String): AuthResult<Unit>

    /** Promotes to admin or demotes to user. */
    suspend fun setRole(targetUsername: String, role: String): AuthResult<Unit>

    /** Frees every device seat held by an account. */
    suspend fun releaseDevices(targetUsername: String): AuthResult<Int>
}
