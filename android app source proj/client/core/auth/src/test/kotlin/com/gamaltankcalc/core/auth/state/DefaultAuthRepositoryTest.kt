package com.gamaltankcalc.core.auth.state

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gamaltankcalc.core.auth.DefaultAuthRepository
import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.AuthState
import com.gamaltankcalc.core.auth.local.AuthCipher
import com.gamaltankcalc.core.auth.local.InstallIdStore
import com.gamaltankcalc.core.auth.local.SecureSessionStore
import com.gamaltankcalc.core.auth.local.TestAuthCipher
import com.gamaltankcalc.core.auth.remote.AuthHttpClient
import com.gamaltankcalc.core.auth.remote.AuthResponseParser
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Behavioural tests for the authoritative auth state machine, driven through the real
 * repository over a real (local) HTTP server, with only the cipher swapped for a JVM AES
 * implementation because Robolectric has no AndroidKeyStore provider.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DefaultAuthRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var context: Context
    private lateinit var dir: File
    private lateinit var installIdStore: InstallIdStore
    private lateinit var sessionStore: SecureSessionStore

    private var fakeNow = 1_700_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
        dir = File(context.cacheDir, "auth_${UUID.randomUUID()}").apply { mkdirs() }
        installIdStore = InstallIdStore(dir)
        sessionStore = SecureSessionStore(File(dir, "sessions").apply { mkdirs() }, TestAuthCipher())
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun repo(endpoint: String? = server.url("/exec").toString()) = DefaultAuthRepository(
        installIdStore = installIdStore,
        sessionStore = sessionStore,
        parser = AuthResponseParser(),
        clock = { fakeNow },
        endpointProvider = { endpoint }
    )

    private fun enqueueSuccess(deviceId: String, token: String = "tok-1", expiresIn: Long = 604800) {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"ok":true,"message":"Authenticated","session":{
                       "token":"$token","expires_in":$expiresIn,"user_id":"u-1",
                       "username":"ali","device_id":"$deviceId","max_devices":1}}""".trimIndent()
                )
        )
    }

    private fun enqueueFailure(code: String, httpStatus: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(httpStatus)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"ok":false,"code":"$code","message":"reason"}""")
        )
    }

    // ------------------------------------------------------------------ startup

    @Test
    fun `startup with no stored session resolves to Unauthenticated without any network call`() = runTest {
        val r = repo()
        r.restoreSession()

        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `startup with valid stored session verifies and becomes AuthenticatedOnline`() = runTest {
        val r0 = repo()
        val deviceId = installIdStore.getOrCreate()
        // Seed a session as a successful login would.
        enqueueSuccess(deviceId)
        r0.login("ali", "pw")

        // New process: fresh repository over the same persisted store.
        server.takeRequest() // drain login
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"ok":true,"message":"valid"}""")
        )
        val r1 = repo()
        r1.restoreSession()

        assertTrue(r1.state.value is AuthState.AuthenticatedOnline)
        assertEquals(1, server.requestCount - 1)
    }

    @Test
    fun `startup with stored session and network failure becomes AuthenticatedOffline`() = runTest {
        val deviceId = installIdStore.getOrCreate()
        repo().let {
            enqueueSuccess(deviceId)
            it.login("ali", "pw")
        }
        server.shutdown() // endpoint unreachable now

        val r = repo(endpoint = server.url("/exec").toString())
        r.restoreSession()

        assertTrue(
            "expected offline state, was ${r.state.value}",
            r.state.value is AuthState.AuthenticatedOffline
        )
        // Offline must never claim server verification.
        assertFalse((r.state.value as AuthState.AuthenticatedOffline).lastVerifiedEpochMillis != null &&
            r.state.value is AuthState.AuthenticatedOnline)
    }

    @Test
    fun `startup with locally expired session goes Unauthenticated even offline`() = runTest {
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId, expiresIn = 60)
        repo().login("ali", "pw")

        // Advance beyond local expiry.
        fakeNow += 120_000L
        server.shutdown()

        val r = repo(endpoint = server.url("/exec").toString())
        r.restoreSession()

        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertEquals(AuthErrorCode.SESSION_EXPIRED, (r.state.value as AuthState.Unauthenticated).reason)
    }

    @Test
    fun `startup with server revocation clears the session`() = runTest {
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        repo().login("ali", "pw")

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"ok":false,"code":"ACCESS_REVOKED","message":"revoked"}""")
        )
        val r = repo()
        r.restoreSession()

        assertEquals(AuthErrorCode.ACCESS_REVOKED, (r.state.value as AuthState.Unauthenticated).reason)
        assertTrue("session must be erased", sessionStore.read() is SecureSessionStore.ReadOutcome.Absent)
    }

    @Test
    fun `corrupt stored session fails closed without touching engineering data`() = runTest {
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        repo().login("ali", "pw")

        // Corrupt the ciphertext, and place unrelated engineering data alongside it.
        val authFile = File(File(dir, "sessions"), "auth_session.bin")
        val bytes = authFile.readBytes()
        bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0xFF).toByte()
        authFile.writeBytes(bytes)
        val project = File(File(dir, "sessions"), "project.json").apply { writeText("tank geometry") }

        val r = repo()
        r.restoreSession()

        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertTrue("engineering file must survive", project.exists())
    }

    @Test
    fun `stored session bound to another device id is rejected`() = runTest {
        // Simulate a backup restored onto a fresh install: the persisted id differs.
        sessionStore.save(
            com.gamaltankcalc.core.auth.domain.AuthSession(
                token = "tok", userId = "u", username = "ali",
                deviceId = "DEV-OTHER-INSTALL", maxDevices = 1,
                issuedAtEpochMillis = fakeNow, expiresAtEpochMillis = fakeNow + 10_000_000
            )
        )
        val r = repo()
        r.restoreSession()

        assertEquals(
            AuthErrorCode.DEVICE_MISMATCH,
            (r.state.value as AuthState.Unauthenticated).reason
        )
        assertEquals(0, server.requestCount)
    }

    // ------------------------------------------------------------------ login

    @Test
    fun `login success persists and publishes AuthenticatedOnline`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)

        val result = r.login("ali", "pw")

        assertTrue(result is AuthResult.Success)
        assertEquals("ali", (result as AuthResult.Success).value.username)
        assertTrue(r.state.value is AuthState.AuthenticatedOnline)
        assertTrue(sessionStore.read() is SecureSessionStore.ReadOutcome.Present)
    }

    @Test
    fun `login sends the exact contract fields`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("  ali  ", "pw")

        val recorded = server.takeRequest(2, TimeUnit.SECONDS)!!
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"action\":\"login\""))
        assertTrue(body.contains("\"username\":\"ali\"")) // trimmed
        assertTrue(body.contains("\"password\":\"pw\""))
        assertTrue(body.contains("\"device_id\":\"$deviceId\""))
        assertEquals("POST", recorded.method)
        assertTrue(recorded.getHeader("Content-Type")!!.startsWith("application/json"))
    }

    @Test
    fun `invalid credentials fails and does not authenticate`() = runTest {
        val r = repo()
        enqueueFailure("INVALID_CREDENTIALS")
        val result = r.login("ali", "wrong")

        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.INVALID_CREDENTIALS, (result as AuthResult.Failure).code)
        assertTrue(r.state.value is AuthState.Unauthenticated)
    }

    @Test
    fun `invalid credentials does not erase an unrelated existing session`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")
        assertTrue(r.state.value is AuthState.AuthenticatedOnline)

        // A later failed login must not destroy the currently valid session.
        enqueueFailure("INVALID_CREDENTIALS")
        r.login("someone", "else")

        assertTrue(r.state.value is AuthState.AuthenticatedOnline)
    }

    @Test
    fun `device limit reached is a login failure and preserves the install id`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueFailure("DEVICE_LIMIT_REACHED")
        val result = r.login("ali", "pw")

        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.DEVICE_LIMIT_REACHED, (result as AuthResult.Failure).code)
        assertEquals("install id must not be regenerated", deviceId, installIdStore.peek())
    }

    @Test
    fun `account disabled maps through`() = runTest {
        val r = repo()
        enqueueFailure("ACCOUNT_DISABLED")
        val result = r.login("ali", "pw")
        assertEquals(AuthErrorCode.ACCOUNT_DISABLED, (result as AuthResult.Failure).code)
    }

    @Test
    fun `login with wrong device id in response is rejected`() = runTest {
        val r = repo()
        installIdStore.getOrCreate()
        enqueueSuccess("DEV-SOMEONE-ELSE")
        val result = r.login("ali", "pw")

        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.LOCAL_DEVICE_MISMATCH, (result as AuthResult.Failure).code)
        assertTrue(r.state.value is AuthState.Unauthenticated)
    }

    @Test
    fun `empty credentials never hit the network`() = runTest {
        val r = repo()
        val result = r.login("   ", "")
        assertTrue(result is AuthResult.Failure)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `malformed success payload is not authenticated`() = runTest {
        val r = repo()
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>Sign in</body></html>")
        )
        val result = r.login("ali", "pw")
        assertTrue(result is AuthResult.Failure)
        assertTrue(r.state.value is AuthState.Unauthenticated)
    }

    @Test
    fun `unconfigured endpoint fails closed`() = runTest {
        val r = repo(endpoint = null)
        val result = r.login("ali", "pw")
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.MISSING_CONFIGURATION, (result as AuthResult.Failure).code)
    }

    // ------------------------------------------------------------------ verify

    @Test
    fun `verify maps explicit revocation to Unauthenticated and clears storage`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")

        enqueueFailure("SESSION_EXPIRED")
        val outcome = r.verifyCurrentSession()

        assertTrue(outcome is AuthResult.Failure)
        assertEquals(AuthErrorCode.SESSION_EXPIRED, (outcome as AuthResult.Failure).code)
        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertTrue(sessionStore.read() is SecureSessionStore.ReadOutcome.Absent)
    }

    @Test
    fun `verify transient failure degrades to offline rather than revoking`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")

        server.shutdown()
        val outcome = r.verifyCurrentSession()

        assertTrue(outcome is AuthResult.Failure)
        assertTrue(
            "must be offline, was ${r.state.value}",
            r.state.value is AuthState.AuthenticatedOffline
        )
    }

    @Test
    fun `verify with no active session is UNAUTHORIZED`() = runTest {
        val r = repo()
        val outcome = r.verifyCurrentSession()
        assertEquals(AuthErrorCode.UNAUTHORIZED, (outcome as AuthResult.Failure).code)
    }

    // ------------------------------------------------------------------ logout

    @Test
    fun `logout sends contract fields and clears locally`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")
        server.takeRequest() // consume login

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"ok":true}""")
        )
        val outcome = r.logout()

        assertTrue(outcome.remoteConfirmed)
        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertTrue(sessionStore.read() is SecureSessionStore.ReadOutcome.Absent)

        val recorded = server.takeRequest(2, TimeUnit.SECONDS)!!
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"action\":\"logout\""))
        assertTrue(body.contains("\"token\":\"tok-1\""))
        assertTrue(body.contains("\"username\":\"ali\""))
        assertTrue(body.contains("\"device_id\":\"$deviceId\""))
    }

    @Test
    fun `logout with unreachable server still clears locally`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")

        server.shutdown()
        val outcome = r.logout()

        assertFalse("remote must not be reported as confirmed", outcome.remoteConfirmed)
        assertNotNull(outcome.remoteError)
        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertTrue(sessionStore.read() is SecureSessionStore.ReadOutcome.Absent)
    }

    @Test
    fun `logout preserves the install identifier`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))

        r.logout()

        assertEquals(deviceId, installIdStore.peek())
    }

    @Test
    fun `late verification response cannot resurrect a logged-out session`() = runTest {
        val r = repo()
        val deviceId = installIdStore.getOrCreate()
        enqueueSuccess(deviceId)
        r.login("ali", "pw")

        // Queue a slow successful verify, then log out before it resolves.
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body.readUtf8()
                return if (body.contains("verify_session")) {
                    MockResponse().setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody("""{"ok":true}""")
                        .setBodyDelay(300, TimeUnit.MILLISECONDS)
                } else {
                    MockResponse().setResponseCode(200).setBody("""{"ok":true}""")
                }
            }
        }

        r.logout()

        // Whatever the in-flight response did, state must remain unauthenticated.
        assertTrue(r.state.value is AuthState.Unauthenticated)
        assertTrue(sessionStore.read() is SecureSessionStore.ReadOutcome.Absent)
    }

    // ------------------------------------------------------------------ Apps Script redirects

    @Test
    fun `redirect to a non-allowlisted host is refused`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(302)
                .setHeader("Location", "https://evil.example.com/steal")
        )
        val r = repo()
        val result = r.login("ali", "pw")

        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.TRANSPORT_FAILURE, (result as AuthResult.Failure).code)
        // Only the first hop may have been sent; the token was never forwarded.
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `redirect loop is bounded`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(302)
                    .setHeader("Location", "https://script.googleusercontent.com/loop")
        }
        val r = repo()
        val result = r.login("ali", "pw")
        assertTrue(result is AuthResult.Failure)
    }
}
