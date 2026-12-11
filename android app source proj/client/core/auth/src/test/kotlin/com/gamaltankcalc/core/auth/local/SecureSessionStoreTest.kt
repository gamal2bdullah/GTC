package com.gamaltankcalc.core.auth.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gamaltankcalc.core.auth.domain.AuthSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecureSessionStoreTest {

    private fun tempDir(): File {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return File(ctx.cacheDir, "sess_${UUID.randomUUID()}").apply { mkdirs() }
    }

    private fun sampleSession(token: String = "super-secret-token") = AuthSession(
        token = token,
        userId = "user-42",
        username = "operator",
        deviceId = "DEV-aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
        maxDevices = 1,
        issuedAtEpochMillis = 1_700_000_000_000L,
        expiresAtEpochMillis = 1_700_604_800_000L
    )

    private fun newStore(dir: File, cipher: AuthCipher = TestAuthCipher()) =
        SecureSessionStore(dir, cipher)

    @Test
    fun `save then read round trips every field`() {
        val dir = tempDir()
        val store = newStore(dir)
        val session = sampleSession()
        assertTrue(store.save(session).isSuccess)

        val outcome = store.read()
        assertTrue(outcome is SecureSessionStore.ReadOutcome.Present)
        val restored = (outcome as SecureSessionStore.ReadOutcome.Present).session
        assertEquals(session.token, restored.token)
        assertEquals(session.userId, restored.userId)
        assertEquals(session.username, restored.username)
        assertEquals(session.deviceId, restored.deviceId)
        assertEquals(session.maxDevices, restored.maxDevices)
        assertEquals(session.issuedAtEpochMillis, restored.issuedAtEpochMillis)
        assertEquals(session.expiresAtEpochMillis, restored.expiresAtEpochMillis)
    }

    @Test
    fun `absent store reports Absent`() {
        assertTrue(newStore(tempDir()).read() is SecureSessionStore.ReadOutcome.Absent)
    }

    @Test
    fun `token is never written in plaintext`() {
        val dir = tempDir()
        val store = newStore(dir)
        val token = "PLAINTEXT-TOKEN-MARKER-1234567890"
        store.save(sampleSession(token = token))

        val raw = store.rawBytesOrNull()
        assertNotNull(raw)
        val asText = raw!!.toString(Charsets.ISO_8859_1)
        assertFalse("token must not appear in the file", asText.contains(token))
        // Nor should the username or device id.
        assertFalse(asText.contains("operator"))
        assertFalse(asText.contains("DEV-aaaaaaaa"))
    }

    @Test
    fun `clearing removes only the auth record`() {
        val dir = tempDir()
        val store = newStore(dir)
        store.save(sampleSession())

        // An unrelated "engineering" file in the same directory must survive.
        val project = File(dir, "project.json").apply { writeText("tank data") }

        store.clear()

        assertTrue(store.read() is SecureSessionStore.ReadOutcome.Absent)
        assertTrue("engineering data must survive logout", project.exists())
        assertEquals("tank data", project.readText())
    }

    @Test
    fun `tampered file on disk is reported Corrupt and removed`() {
        val dir = tempDir()
        val store = newStore(dir)
        store.save(sampleSession())

        val file = File(dir, "auth_session.bin")
        val bytes = file.readBytes()
        bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0xFF).toByte()
        file.writeBytes(bytes)

        val outcome = store.read()
        assertTrue(outcome is SecureSessionStore.ReadOutcome.Corrupt)
        assertFalse("corrupt record must be removed so startup cannot loop", file.exists())
        // A second read is cleanly Absent rather than looping on corruption.
        assertTrue(store.read() is SecureSessionStore.ReadOutcome.Absent)
    }

    @Test
    fun `empty file is treated as absent not corrupt`() {
        val dir = tempDir()
        File(dir, "auth_session.bin").writeBytes(ByteArray(0))
        assertTrue(newStore(dir).read() is SecureSessionStore.ReadOutcome.Absent)
    }

    @Test
    fun `garbage file is corrupt, not a crash`() {
        val dir = tempDir()
        File(dir, "auth_session.bin").writeBytes(byteArrayOf(9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9))
        val outcome = newStore(dir).read()
        assertTrue(outcome is SecureSessionStore.ReadOutcome.Corrupt)
    }

    @Test
    fun `reading with a different key fails closed and does not resurrect a session`() {
        val dir = tempDir()
        newStore(dir, cipher = TestAuthCipher(TestAuthCipher.generateKey())).save(sampleSession())

        // A store whose Keystore key is different cannot decrypt the payload.
        val other = newStore(dir, cipher = TestAuthCipher(TestAuthCipher.generateKey()))
        val outcome = other.read()
        assertTrue(outcome is SecureSessionStore.ReadOutcome.Corrupt)
    }

    @Test
    fun `overwriting a session replaces it atomically`() {
        val dir = tempDir()
        val store = newStore(dir)
        store.save(sampleSession(token = "first"))
        store.save(sampleSession(token = "second"))
        val restored = (store.read() as SecureSessionStore.ReadOutcome.Present).session
        assertEquals("second", restored.token)
    }
}
