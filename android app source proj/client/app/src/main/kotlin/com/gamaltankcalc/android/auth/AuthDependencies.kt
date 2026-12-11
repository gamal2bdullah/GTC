package com.gamaltankcalc.android.auth

import com.gamaltankcalc.core.auth.domain.AuthRepository
import com.gamaltankcalc.core.auth.domain.UserAdminRepository

/**
 * Handoff object between the Application and the Compose UI.
 *
 * A data class rather than a raw repository reference so the UI cannot reach past the
 * auth contract, and so tests can construct one without an Android Application.
 *
 * [userAdmin] is null when the build has no endpoint configured: the admin surface
 * cannot function without a server, and a null here removes the menu item entirely
 * rather than offering a button that can only fail.
 */
data class AuthDependencies(
    val repository: AuthRepository,
    val userAdmin: UserAdminRepository? = null
)
