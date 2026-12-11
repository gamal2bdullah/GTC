package com.gamaltankcalc.android

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.gamaltankcalc.android.auth.AuthGate
import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthIdentity
import com.gamaltankcalc.core.auth.domain.AuthState
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.AppThemeMode
import com.gamaltankcalc.core.designsystem.GamalTankCalcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the structural guarantee that matters most: protected engineering content is
 * not composed unless the auth state is one of the two authenticated states.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val identity = AuthIdentity(
        userId = "u-1",
        username = "ali",
        deviceId = "DEV-00000000-0000-4000-8000-000000000001",
        maxDevices = 1
    )

    private var protectedComposed = false

    private fun setGate(state: AuthState, language: AppLanguage = AppLanguage.ENGLISH) {
        protectedComposed = false
        composeRule.setContent {
            GamalTankCalcTheme(language = language, themeMode = AppThemeMode.LIGHT) {
                AuthGate(
                    state = state,
                    onLogin = { _, _ -> },
                    onRetryRestore = {},
                    onRetryVerify = {}
                ) {
                    protectedComposed = true
                    Text("PROTECTED_WORKSPACE")
                }
            }
        }
    }

    @Test
    fun `protected content is not composed while initializing`() {
        setGate(AuthState.Initializing)
        assertFalse("workspace must not exist before auth resolves", protectedComposed)
        composeRule.onNodeWithText("Starting up…").assertIsDisplayed()
    }

    @Test
    fun `protected content is not composed while unauthenticated`() {
        setGate(AuthState.Unauthenticated())
        assertFalse(protectedComposed)
        composeRule.onNodeWithTag("login_submit").assertIsDisplayed()
    }

    @Test
    fun `protected content is not composed after session expiry`() {
        setGate(AuthState.Unauthenticated(AuthErrorCode.SESSION_EXPIRED))
        assertFalse(protectedComposed)
        composeRule.onNodeWithText("Your session has expired. Sign in again.").assertIsDisplayed()
    }

    @Test
    fun `protected content is not composed on secure storage failure`() {
        setGate(AuthState.SecureStorageFailure("keystore_unavailable"))
        assertFalse(protectedComposed)
        composeRule.onNodeWithText("Secure storage unavailable").assertIsDisplayed()
    }

    @Test
    fun `protected content is composed when authenticated online`() {
        setGate(AuthState.AuthenticatedOnline(identity))
        assertEquals(true, protectedComposed)
        composeRule.onNodeWithText("PROTECTED_WORKSPACE").assertIsDisplayed()
        composeRule.onNodeWithTag("login_submit").assertDoesNotExist()
    }

    @Test
    fun `protected content is composed when authenticated offline with an explicit banner`() {
        setGate(AuthState.AuthenticatedOffline(identity, lastVerifiedEpochMillis = 1_700_000_000_000L))
        assertEquals(true, protectedComposed)
        composeRule.onNodeWithText("PROTECTED_WORKSPACE").assertIsDisplayed()
        composeRule.onNodeWithText("Offline — session not verified with the server.").assertIsDisplayed()
    }

    @Test
    fun `login submit rejects an empty username without calling the network`() {
        var calls = 0
        composeRule.setContent {
            GamalTankCalcTheme(language = AppLanguage.ENGLISH, themeMode = AppThemeMode.LIGHT) {
                AuthGate(
                    state = AuthState.Unauthenticated(),
                    onLogin = { _, _ -> calls++ },
                    onRetryRestore = {},
                    onRetryVerify = {}
                ) { Text("PROTECTED_WORKSPACE") }
            }
        }
        composeRule.onNodeWithTag("login_submit").performClick()
        composeRule.onNodeWithText("Enter your username.").assertIsDisplayed()
        assertEquals(0, calls)
    }

    @Test
    fun `login submit requires a password`() {
        var calls = 0
        composeRule.setContent {
            GamalTankCalcTheme(language = AppLanguage.ENGLISH, themeMode = AppThemeMode.LIGHT) {
                AuthGate(
                    state = AuthState.Unauthenticated(),
                    onLogin = { _, _ -> calls++ },
                    onRetryRestore = {},
                    onRetryVerify = {}
                ) { Text("PROTECTED_WORKSPACE") }
            }
        }
        composeRule.onNodeWithTag("login_username").performTextInput("ali")
        composeRule.onNodeWithTag("login_submit").performClick()
        composeRule.onNodeWithText("Enter your password.").assertIsDisplayed()
        assertEquals(0, calls)
    }

    @Test
    fun `submit is disabled while a login is in flight`() {
        setGate(AuthState.Authenticating)
        composeRule.onNodeWithTag("login_submit").assertIsNotEnabled()
        assertFalse(protectedComposed)
    }

    @Test
    fun `submit is enabled when idle`() {
        setGate(AuthState.Unauthenticated())
        composeRule.onNodeWithTag("login_submit").assertIsEnabled()
    }

    @Test
    fun `device limit rejection is surfaced in English`() {
        setGate(AuthState.Unauthenticated(AuthErrorCode.DEVICE_LIMIT_REACHED))
        composeRule
            .onNodeWithText(
                "This account has reached its device limit. Sign out on another device, then try again."
            )
            .assertIsDisplayed()
    }

    @Test
    fun `device limit rejection is localized into Arabic`() {
        setGate(
            AuthState.Unauthenticated(AuthErrorCode.DEVICE_LIMIT_REACHED),
            language = AppLanguage.ARABIC
        )
        composeRule
            .onNodeWithText("هذا الحساب وصل إلى الحد الأقصى للأجهزة. سجّل الخروج من جهاز آخر ثم أعد المحاولة.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("تسجيل الدخول").assertIsDisplayed()
    }

    @Test
    fun `missing endpoint disables sign-in instead of sending a request nowhere`() {
        setGate(AuthState.Unauthenticated(AuthErrorCode.MISSING_CONFIGURATION))
        composeRule.onNodeWithTag("login_submit").assertIsNotEnabled()
        composeRule.onNodeWithText("Authentication is not configured on this build.").assertIsDisplayed()
    }

    @Test
    fun `no forgot-password or register affordance is presented`() {
        setGate(AuthState.Unauthenticated())
        composeRule.onNodeWithText("Forgot password").assertDoesNotExist()
        composeRule.onNodeWithText("Register").assertDoesNotExist()
        composeRule.onNodeWithText("Sign up").assertDoesNotExist()
    }
}
