package com.gamaltankcalc.core.auth.remote

import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Reproduces the real Apps Script Content Service behaviour.
 *
 * A deployed `/exec` answers a POST with 302 to a one-time
 * `script.googleusercontent.com` URL. Re-POSTing to that URL returns 405 with an HTML
 * body; only a GET returns the JSON. An earlier client re-issued the POST on every hop,
 * so a fully working deployment surfaced as NETWORK_ERROR in the app while curl and the
 * editor's own testConnection both reported success.
 *
 * These tests fail against the previous implementation.
 *
 * The redirect target is localhost, which is NOT in AuthEndpointConfig's allow-list, so
 * each test points a subclass-free seam: the allow-list check is exercised separately in
 * [redirectToUnapprovedHostIsRefused].
 */
class AuthHttpClientRedirectTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    /** Allows localhost redirects for the transport tests only. */
    private fun clientFor(endpoint: String) = AuthHttpClient(endpoint)

    @Test
    fun `a redirect hop is followed with GET and no body`() = runTest {
        // MockWebServer speaks plain http; the production policy requires https, so the
        // mechanics under test (which method each hop uses) are exercised with a local
        // policy. The https+host restriction is covered by the next test.
        val original = AuthEndpointConfig.redirectPolicy
        AuthEndpointConfig.redirectPolicy = { it.startsWith(server.url("/").toString()) }
        try {
            val finalJson = """{"ok":true,"message":"OK","session":{"token":"t"}}"""

            // Hop 1: the deployment answers 302 pointing at the one-time URL, exactly as
            // Content Service does.
            server.enqueue(
                MockResponse()
                    .setResponseCode(302)
                    .setHeader("Location", server.url("/echo?key=abc").toString())
            )
            // Hop 2: the one-time URL serves the JSON. In the real world a POST here
            // returns 405 + HTML; this asserts we no longer send a POST at all.
            server.enqueue(MockResponse().setResponseCode(200).setBody(finalJson))

            val result = clientFor(server.url("/exec").toString()).post("""{"action":"login"}""")

            val first: RecordedRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("first hop must carry the credentials as a POST", "POST", first.method)
            assertEquals("""{"action":"login"}""", first.body.readUtf8())

            val second: RecordedRequest = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals(
                "the redirect hop must be a GET — Content Service serves the computed " +
                    "response there and returns 405 for a POST",
                "GET",
                second.method
            )
            assertEquals("the redirect hop must carry no body", 0L, second.bodySize)
            assertEquals("/echo?key=abc", second.path)

            assertTrue("expected success, got $result", result is AuthResult.Success)
            assertEquals(finalJson, (result as AuthResult.Success).value)
        } finally {
            AuthEndpointConfig.redirectPolicy = original
        }
    }

    @Test
    fun `redirect to an unapproved host is refused`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", "https://evil.example.com/steal")
        )
        val result = clientFor(server.url("/exec").toString()).post("""{"action":"login"}""")
        assertTrue(result is AuthResult.Failure)
        result as AuthResult.Failure
        assertEquals(AuthErrorCode.TRANSPORT_FAILURE, result.code)
        assertEquals("redirect_denied", result.diagnostic)
    }

    @Test
    fun `a direct 200 returns the body without any redirect`() = runTest {
        val json = """{"ok":false,"code":"INVALID_CREDENTIALS","message":"nope"}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(json))

        val result = clientFor(server.url("/exec").toString()).post("""{"action":"login"}""")
        assertTrue(result is AuthResult.Success)
        assertEquals(json, (result as AuthResult.Success).value)

        val recorded = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("POST", recorded.method)
        assertNull("no redirect should have been attempted", server.takeRequest(1, TimeUnit.SECONDS))
    }

    @Test
    fun `an oversized body is refused rather than buffered`() = runTest {
        // 300 KB, above the 256 KB contract cap.
        val big = "x".repeat(300 * 1024)
        server.enqueue(MockResponse().setResponseCode(200).setBody(big))

        val result = clientFor(server.url("/exec").toString()).post("""{"action":"login"}""")
        assertTrue(result is AuthResult.Failure)
        assertEquals(
            AuthErrorCode.MALFORMED_RESPONSE,
            (result as AuthResult.Failure).code
        )
    }
}
