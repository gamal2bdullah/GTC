package com.gamaltankcalc.android

import com.gamaltankcalc.core.auth.domain.AuthIdentity
import com.gamaltankcalc.core.auth.domain.ManagedUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The product rule: user management is visible ONLY to administrators.
 *
 * These tests pin the rule at the model layer, where the visibility decision is
 * actually made. The server enforces the same rule independently (see
 * backend/test/useradmin.test.js); this file covers the "does the menu appear"
 * half, which the server cannot enforce and which a user would notice first.
 */
class UserAdminGateTest {

    private fun identity(role: String) = AuthIdentity(
        userId = "usr_x",
        username = "someone",
        deviceId = "DEV-00000000-0000-4000-8000-000000000000",
        maxDevices = 2,
        role = role
    )

    @Test
    fun `an admin identity is recognised`() {
        assertTrue(identity("admin").isAdmin)
    }

    @Test
    fun `a plain user is not an admin`() {
        assertFalse(identity("user").isAdmin)
    }

    @Test
    fun `role comparison ignores case and surrounding space`() {
        // The server sends lowercase, but a hand-edited sheet could hold "Admin".
        // Being strict here would hide the menu from a real administrator.
        assertTrue(identity("Admin").isAdmin)
        assertTrue(identity("ADMIN").isAdmin)
    }

    @Test
    fun `an unknown role is never treated as admin`() {
        // Fail closed: a future role name, a typo, or an empty cell must not
        // accidentally unlock the administrative surface.
        listOf("", "  ", "administrator", "owner", "superuser", "root", "user ")
            .forEach { role ->
                assertFalse(
                    "role '$role' must not grant admin",
                    identity(role).isAdmin
                )
            }
    }

    @Test
    fun `a missing role defaults to user`() {
        val noRole = AuthIdentity(
            userId = "usr_x",
            username = "someone",
            deviceId = "DEV-00000000-0000-4000-8000-000000000000",
            maxDevices = 2
        )
        assertEquals(AuthIdentity.ROLE_USER, noRole.role)
        assertFalse(noRole.isAdmin)
    }

    @Test
    fun `managed user exposes whether it is an active admin`() {
        val activeAdmin = ManagedUser(
            userId = "u1", username = "boss", displayName = "Boss",
            role = "admin", status = "active",
            maxDevices = 3, activeDevices = 1, createdAt = "", lastLoginAt = ""
        )
        assertTrue(activeAdmin.isActiveAdmin)

        // A DISABLED admin cannot administer anything, so the UI must not show
        // them as an admin for the purpose of "is there still an admin here".
        val disabledAdmin = activeAdmin.copy(status = "disabled")
        assertFalse(disabledAdmin.isActiveAdmin)

        val plainUser = activeAdmin.copy(role = "user")
        assertFalse(plainUser.isActiveAdmin)
    }

    @Test
    fun `active status is case insensitive`() {
        val user = ManagedUser(
            userId = "u1", username = "someone", displayName = "",
            role = "user", status = "ACTIVE",
            maxDevices = 1, activeDevices = 0, createdAt = "", lastLoginAt = ""
        )
        assertTrue(user.isActive)
    }
}
