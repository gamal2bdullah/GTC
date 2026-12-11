package com.gamaltankcalc.android

import android.app.Application
import com.gamaltankcalc.android.auth.AuthDependencies
import com.gamaltankcalc.core.auth.DefaultAuthRepository
import com.gamaltankcalc.core.auth.domain.UserAdminRepository
import com.gamaltankcalc.core.auth.DefaultUserAdminRepository
import com.gamaltankcalc.core.auth.domain.AuthRepository
import com.gamaltankcalc.core.auth.local.InstallIdStore
import com.gamaltankcalc.core.auth.local.KeystoreAuthCipher
import com.gamaltankcalc.core.auth.local.SecureSessionStore
import com.gamaltankcalc.core.auth.remote.AuthEndpointConfig
import com.gamaltankcalc.core.auth.remote.AuthResponseParser
import com.gamaltankcalc.core.database.GamalTankDatabase
import com.gamaltankcalc.core.database.UserPreferencesStore
import com.gamaltankcalc.data.repositories.GamalWorkspaceRepository
import java.io.File

class GamalTankCalcApplication : Application() {

    val database: GamalTankDatabase by lazy {
        GamalTankDatabase.getInstance(this)
    }

    val preferencesStore: UserPreferencesStore by lazy {
        UserPreferencesStore(this)
    }

    val repository: GamalWorkspaceRepository by lazy {
        GamalWorkspaceRepository(this, database)
    }

    /**
     * Authentication subsystem.
     *
     * `AUTH_ENDPOINT_URL` is injected by Gradle at build time from
     * `-PauthEndpointUrl` / `GTC_AUTH_ENDPOINT_URL`. It is read HERE and nowhere else,
     * so a build that was not configured produces a repository whose endpoint is null
     * and whose login path refuses locally instead of posting to nothing.
     *
     * Manual DI matches the rest of the app; introducing a container for one module
     * would be an inconsistent architectural change smuggled in under an auth ticket.
     */
    val authRepository: AuthRepository by lazy {
        val authDir = File(filesDir, "auth").apply { mkdirs() }
        DefaultAuthRepository(
            installIdStore = InstallIdStore(authDir),
            sessionStore = SecureSessionStore(
                directory = authDir,
                crypto = KeystoreAuthCipher()
            ),
            parser = AuthResponseParser(),
            endpointProvider = {
                AuthEndpointConfig.validateEndpoint(BuildConfig.AUTH_ENDPOINT_URL)
            }
        )
    }

    /**
     * User management, for administrators.
     *
     * Shares the SAME session store and endpoint resolver as [authRepository], so an
     * admin request is authenticated by the very session that signed in — there is no
     * second credential path to keep in sync.
     */
    val userAdminRepository: UserAdminRepository? by lazy {
        val endpoint = AuthEndpointConfig.validateEndpoint(BuildConfig.AUTH_ENDPOINT_URL)
        if (endpoint == null) {
            // No endpoint configured: the admin surface cannot work. Exposing null
            // removes the menu entry rather than showing a button that can only fail.
            null
        } else {
            DefaultUserAdminRepository(
                sessionStore = SecureSessionStore(
                    directory = File(filesDir, "auth").apply { mkdirs() },
                    crypto = KeystoreAuthCipher()
                ),
                endpointProvider = {
                    AuthEndpointConfig.validateEndpoint(BuildConfig.AUTH_ENDPOINT_URL)
                }
            )
        }
    }

    /** Everything the UI needs from auth, handed over as one immutable value. */
    val authDependencies: AuthDependencies by lazy {
        AuthDependencies(
            repository = authRepository,
            userAdmin = userAdminRepository
        )
    }
}
