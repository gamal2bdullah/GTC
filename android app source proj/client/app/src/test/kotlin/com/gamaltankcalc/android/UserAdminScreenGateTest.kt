package com.gamaltankcalc.android

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import com.gamaltankcalc.android.auth.UserAdminScreen
import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.ManagedUser
import com.gamaltankcalc.core.auth.domain.UserAdminRepository
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.AppThemeMode
import com.gamaltankcalc.core.designsystem.GamalTankCalcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Behavioural proof of the product rule: a normal user never gets the management
 * surface, an administrator does.
 *
 * A fake repository records every call, so these tests also prove that a
 * refused render does not even reach the network layer.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserAdminScreenGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    @org.junit.After
    fun tearDown() {
        // Let any queued recomposition and the LaunchedEffect coroutine finish
        // before the next test class starts. Without this, a pending frame can
        // surface as UncaughtExceptionsBeforeTest on an unrelated test that
        // happens to run next — a failure that accuses the innocent.
        composeRule.waitForIdle()
    }

    /** Records calls; optionally fails so the error path can be exercised. */
    private class FakeRepo(
        private val users: List<ManagedUser> = emptyList(),
        private val listError: AuthErrorCode? = null
    ) : UserAdminRepository {
        var listCalls = 0

        override suspend fun listUsers(): AuthResult<List<ManagedUser>> {
            kotlinx.coroutines.yield()
            listCalls++
            return listError?.let { AuthResult.Failure(it) } ?: AuthResult.Success(users)
        }

        override suspend fun createUser(
            username: String, password: String, displayName: String, role: String, maxDevices: Int
        ): AuthResult<Unit> = AuthResult.Success(Unit)

        override suspend fun setPassword(targetUsername: String, newPassword: String): AuthResult<Unit> =
            AuthResult.Success(Unit)

        override suspend fun setStatus(targetUsername: String, status: String): AuthResult<Unit> =
            AuthResult.Success(Unit)

        override suspend fun setRole(targetUsername: String, role: String): AuthResult<Unit> =
            AuthResult.Success(Unit)

        override suspend fun releaseDevices(targetUsername: String): AuthResult<Int> =
            AuthResult.Success(0)
    }

    private fun sampleUser(username: String = "operator") = ManagedUser(
        userId = "usr_$username",
        username = username,
        displayName = username,
        role = "user",
        status = "active",
        maxDevices = 2,
        activeDevices = 1,
        createdAt = "",
        lastLoginAt = ""
    )

    @Test
    fun `a non-admin sees the refusal, not the account list`() {
        val repo = FakeRepo(listOf(sampleUser()))

        composeRule.setContent {
            GamalTankCalcTheme(language = AppLanguage.ENGLISH, themeMode = AppThemeMode.DARK) {
                UserAdminScreen(
                    repository = repo,
                    callerIsAdmin = false,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // The refusal is on screen…
        composeRule.onNodeWithTag("useradmin_denied").assertIsDisplayed()
        // …and the list, the create button and the rows are simply absent.
        composeRule.onNodeWithTag("useradmin_list").assertDoesNotExist()
        composeRule.onNodeWithTag("useradmin_create_open").assertDoesNotExist()
        composeRule.onNodeWithTag("useradmin_row_operator").assertDoesNotExist()

        // Strongest form of the guarantee: the refusal happens WITHOUT any request.
        assertEquals("a non-admin must not even query the server", 0, repo.listCalls)
    }

    @Test
    fun `an admin sees the management surface`() {
        val repo = FakeRepo(listOf(sampleUser("operator"), sampleUser("boss")))

        composeRule.setContent {
            GamalTankCalcTheme(language = AppLanguage.ENGLISH, themeMode = AppThemeMode.DARK) {
                UserAdminScreen(
                    repository = repo,
                    callerIsAdmin = true,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("useradmin_create_open").assertIsDisplayed()
        composeRule.onNodeWithTag("useradmin_list").assertIsDisplayed()
        composeRule.onNodeWithTag("useradmin_row_operator").assertIsDisplayed()
        composeRule.onNodeWithTag("useradmin_row_boss").assertIsDisplayed()
        composeRule.onNodeWithTag("useradmin_denied").assertDoesNotExist()

        assertTrue("an admin does query the server", repo.listCalls >= 1)
    }

    @Test
    fun `a server refusal is surfaced as an error, not an empty list`() {
        val repo = FakeRepo(listError = AuthErrorCode.UNAUTHORIZED)

        composeRule.setContent {
            GamalTankCalcTheme(language = AppLanguage.ENGLISH, themeMode = AppThemeMode.DARK) {
                UserAdminScreen(
                    repository = repo,
                    callerIsAdmin = true,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // An admin whose role was revoked server-side must see WHY the list is
        // empty; showing "No accounts" would be a lie that looks like data loss.
        composeRule.onNodeWithTag("useradmin_error").assertIsDisplayed()
    }

    @Test
    fun `the admin screen renders in Arabic too`() {
        val repo = FakeRepo(listOf(sampleUser()))

        composeRule.setContent {
            GamalTankCalcTheme(language = AppLanguage.ARABIC, themeMode = AppThemeMode.DARK) {
                UserAdminScreen(
                    repository = repo,
                    callerIsAdmin = true,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("useradmin_create_open").assertIsDisplayed()
        composeRule.onAllNodesWithTag("useradmin_list").fetchSemanticsNodes().isNotEmpty()
    }
}
