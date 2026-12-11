package com.gamaltankcalc.core.auth.remote

import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthResponseParserTest {

    private val parser = AuthResponseParser()
    private val deviceId = "DEV-11111111-2222-3333-4444-555555555555"
    private val now = 1_700_000_000_000L

    private fun successBody(
        token: String = "tok-abc",
        expiresIn: String = "604800",
        device: String = "DEV-11111111-2222-3333-4444-555555555555",
        ok: String = "true",
        userId: String = "\"u-1\"",
        username: String = "\"ali\""
    ) = """
        {"ok":$ok,"message":"Authenticated","session":{
          "token":"$token","expires_in":$expiresIn,"user_id":$userId,
          "username":$username,"device_id":"$device","max_devices":1}}
    """.trimIndent()

    // ---------- happy path ----------

    @Test
    fun `valid success envelope yields a session with derived expiry`() {
        val result = parser.parseAuthenticated(successBody(), deviceId, now)
        assertTrue(result is AuthResult.Success)
        val session = (result as AuthResult.Success).value
        assertEquals("tok-abc", session.token)
        assertEquals("u-1", session.userId)
        assertEquals("ali", session.username)
        assertEquals(deviceId, session.deviceId)
        assertEquals(1, session.maxDevices)
        assertEquals(now, session.issuedAtEpochMillis)
        // 604800 s == 7 days
        assertEquals(now + 604_800_000L, session.expiresAtEpochMillis)
    }

    @Test
    fun `session toString does not leak the token`() {
        val session = (parser.parseAuthenticated(successBody(), deviceId, now) as AuthResult.Success).value
        assertTrue("token must not appear in toString", !session.toString().contains("tok-abc"))
        assertTrue(session.toString().contains("token=***"))
    }

    @Test
    fun `login request toString masks the password`() {
        val req = LoginRequest(username = "ali", password = "hunter2", deviceId = deviceId)
        assertTrue(!req.toString().contains("hunter2"))
        assertTrue(req.toString().contains("password=***"))
    }

    // ---------- server failure envelope ----------

    @Test
    fun `every documented error code maps through`() {
        val codes = listOf(
            "INVALID_CREDENTIALS", "ACCOUNT_DISABLED", "DEVICE_LIMIT_REACHED",
            "SESSION_EXPIRED", "DEVICE_MISMATCH", "ACCESS_REVOKED",
            "UNAUTHORIZED", "NETWORK_ERROR", "SERVER_ERROR"
        )
        codes.forEach { wire ->
            val body = """{"ok":false,"code":"$wire","message":"nope"}"""
            val result = parser.parseAuthenticated(body, deviceId, now)
            assertTrue("$wire should fail", result is AuthResult.Failure)
            assertEquals(
                "code mapping for $wire",
                wire,
                (result as AuthResult.Failure).code.wireCode
            )
        }
    }

    @Test
    fun `unknown error code is UNKNOWN, not success`() {
        val result = parser.parseAuthenticated("""{"ok":false,"code":"TOTALLY_NEW","message":"?"}""", deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.UNKNOWN, (result as AuthResult.Failure).code)
    }

    @Test
    fun `handle ok false with missing code`() {
        val result = parser.parseAuthenticated("""{"ok":false}""", deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.UNKNOWN, (result as AuthResult.Failure).code)
    }

    @Test
    fun `HTTP 200 with ok false is a failure`() {
        val result = parser.parseAuthenticated("""{"ok":false,"code":"ACCESS_REVOKED"}""", deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertTrue((result as AuthResult.Failure).code.invalidatesSession)
    }

    // ---------- malformed / hostile input ----------

    @Test
    fun `empty body fails`() {
        assertTrue(parser.parseAuthenticated("", deviceId, now) is AuthResult.Failure)
        assertTrue(parser.parseAuthenticated(null, deviceId, now) is AuthResult.Failure)
        assertTrue(parser.parseAuthenticated("   ", deviceId, now) is AuthResult.Failure)
    }

    @Test
    fun `HTML error page fails without crashing`() {
        val html = "<!DOCTYPE html><html><body>Sign in - Google Accounts</body></html>"
        val result = parser.parseAuthenticated(html, deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.MALFORMED_RESPONSE, (result as AuthResult.Failure).code)
    }

    @Test
    fun `malformed JSON fails`() {
        val result = parser.parseAuthenticated("""{"ok":true,"session":{""", deviceId, now)
        assertTrue(result is AuthResult.Failure)
    }

    @Test
    fun `missing ok field fails closed`() {
        val body = """{"session":{"token":"t","expires_in":10,"user_id":"u","username":"n","device_id":"$deviceId"}}"""
        val result = parser.parseAuthenticated(body, deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.MALFORMED_RESPONSE, (result as AuthResult.Failure).code)
    }

    @Test
    fun `ok as string is not accepted as boolean`() {
        val result = parser.parseAuthenticated(successBody(ok = "\"true\""), deviceId, now)
        assertTrue(result is AuthResult.Failure)
    }

    @Test
    fun `missing session object fails`() {
        val result = parser.parseAuthenticated("""{"ok":true}""", deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.MALFORMED_RESPONSE, (result as AuthResult.Failure).code)
    }

    @Test
    fun `partial session fields fail`() {
        listOf(
            """{"ok":true,"session":{"expires_in":10,"user_id":"u","username":"n","device_id":"$deviceId"}}""",
            """{"ok":true,"session":{"token":"t","user_id":"u","username":"n","device_id":"$deviceId"}}""",
            """{"ok":true,"session":{"token":"t","expires_in":10,"username":"n","device_id":"$deviceId"}}""",
            """{"ok":true,"session":{"token":"t","expires_in":10,"user_id":"u","device_id":"$deviceId"}}""",
            """{"ok":true,"session":{"token":"t","expires_in":10,"user_id":"u","username":"n"}}"""
        ).forEach { body ->
            val result = parser.parseAuthenticated(body, deviceId, now)
            assertTrue("should fail: $body", result is AuthResult.Failure)
        }
    }

    @Test
    fun `empty token is rejected`() {
        val result = parser.parseAuthenticated(successBody(token = ""), deviceId, now)
        assertTrue(result is AuthResult.Failure)
    }

    @Test
    fun `expires_in zero or negative is rejected`() {
        listOf("0", "-1", "-604800").forEach { v ->
            val result = parser.parseAuthenticated(successBody(expiresIn = v), deviceId, now)
            assertTrue("expires_in=$v must fail", result is AuthResult.Failure)
        }
    }

    @Test
    fun `excessive expires_in is bounded`() {
        val absurd = (AuthResponseParser.MAX_EXPIRES_IN_SECONDS + 1).toString()
        val result = parser.parseAuthenticated(successBody(expiresIn = absurd), deviceId, now)
        assertTrue(result is AuthResult.Failure)
    }

    @Test
    fun `expires_in at the bound is accepted`() {
        val atBound = AuthResponseParser.MAX_EXPIRES_IN_SECONDS.toString()
        val result = parser.parseAuthenticated(successBody(expiresIn = atBound), deviceId, now)
        assertTrue(result is AuthResult.Success)
    }

    @Test
    fun `max_devices must be positive when present`() {
        val body = """{"ok":true,"session":{"token":"t","expires_in":10,"user_id":"u",
            "username":"n","device_id":"$deviceId","max_devices":0}}""".trimIndent()
        assertTrue(parser.parseAuthenticated(body, deviceId, now) is AuthResult.Failure)
    }

    @Test
    fun `max_devices absent is allowed`() {
        val body = """{"ok":true,"session":{"token":"t","expires_in":10,"user_id":"u",
            "username":"n","device_id":"$deviceId"}}""".trimIndent()
        assertTrue(parser.parseAuthenticated(body, deviceId, now) is AuthResult.Success)
    }

    @Test
    fun `device id mismatch is rejected`() {
        val result = parser.parseAuthenticated(
            successBody(device = "DEV-99999999-9999-9999-9999-999999999999"),
            deviceId,
            now
        )
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.LOCAL_DEVICE_MISMATCH, (result as AuthResult.Failure).code)
    }

    @Test
    fun `excessively large body fails at transport, parser still safe`() {
        val huge = "x".repeat(400_000)
        val result = parser.parseAuthenticated(huge, deviceId, now)
        assertTrue(result is AuthResult.Failure)
    }

    // ---------- verification ----------

    @Test
    fun `verify accepts ok true without session`() {
        val result = parser.parseVerification("""{"ok":true,"message":"valid"}""", deviceId, now)
        assertTrue(result is AuthResult.Success)
        assertEquals(null, (result as AuthResult.Success).value)
    }

    @Test
    fun `verify accepts full session`() {
        val result = parser.parseVerification(successBody(), deviceId, now)
        assertTrue(result is AuthResult.Success)
        assertEquals("tok-abc", (result as AuthResult.Success).value?.token)
    }

    @Test
    fun `verify rejects ok false with expired`() {
        val result = parser.parseVerification("""{"ok":false,"code":"SESSION_EXPIRED"}""", deviceId, now)
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthErrorCode.SESSION_EXPIRED, (result as AuthResult.Failure).code)
    }

    @Test
    fun `verify rejects garbage`() {
        assertTrue(parser.parseVerification("not json", deviceId, now) is AuthResult.Failure)
        assertTrue(parser.parseVerification("", deviceId, now) is AuthResult.Failure)
    }

    // ---------- logout ----------

    @Test
    fun `logout ok true succeeds`() {
        assertTrue(parser.parseLogout("""{"ok":true}""") is AuthResult.Success)
    }

    @Test
    fun `logout with already-invalid token is treated as locally logged out`() {
        listOf("SESSION_EXPIRED", "UNAUTHORIZED", "ACCESS_REVOKED").forEach { code ->
            val result = parser.parseLogout("""{"ok":false,"code":"$code"}""")
            assertTrue("$code should count as success", result is AuthResult.Success)
        }
    }

    @Test
    fun `logout with server error reports failure`() {
        val result = parser.parseLogout("""{"ok":false,"code":"SERVER_ERROR"}""")
        assertTrue(result is AuthResult.Failure)
    }

    @Test
    fun `logout garbage fails`() {
        assertTrue(parser.parseLogout("<html/>") is AuthResult.Failure)
        assertTrue(parser.parseLogout("") is AuthResult.Failure)
    }
}
