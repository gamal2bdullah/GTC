package com.gamaltankcalc.core.auth.local

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Payload-format and AEAD semantics, exercised on the JVM with an AES/GCM cipher that
 * matches [KeystoreAuthCipher]'s format exactly.
 */
class AuthCipherTest {

    @Test
    fun `round trip preserves plaintext`() {
        val cipher = TestAuthCipher()
        val plaintext = """{"token":"secret-token","user_id":"u1"}""".toByteArray()
        assertArrayEquals(plaintext, cipher.decrypt(cipher.encrypt(plaintext)))
    }

    @Test
    fun `every encryption uses a fresh IV`() {
        val cipher = TestAuthCipher()
        val plaintext = "same input every time".toByteArray()
        val a = cipher.encrypt(plaintext)
        val b = cipher.encrypt(plaintext)
        val ivA = a.copyOfRange(1, 13)
        val ivB = b.copyOfRange(1, 13)
        assertFalse("IVs must not repeat", ivA.contentEquals(ivB))
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun `payload carries a version byte`() {
        assertEquals(1, TestAuthCipher().encrypt("x".toByteArray())[0].toInt())
    }

    @Test
    fun `tampered ciphertext fails authentication`() {
        val cipher = TestAuthCipher()
        val blob = cipher.encrypt("sensitive".toByteArray())
        blob[blob.lastIndex] = (blob[blob.lastIndex].toInt() xor 0xFF).toByte()
        assertThrows { cipher.decrypt(blob) }
    }

    @Test
    fun `tampered IV fails authentication`() {
        val cipher = TestAuthCipher()
        val blob = cipher.encrypt("sensitive".toByteArray())
        blob[2] = (blob[2].toInt() xor 0x01).toByte()
        assertThrows { cipher.decrypt(blob) }
    }

    @Test
    fun `truncated payload fails safely`() {
        val blob = TestAuthCipher().encrypt("abc".toByteArray())
        assertThrows { TestAuthCipher().decrypt(blob.copyOfRange(0, 5)) }
    }

    @Test
    fun `unknown version is rejected`() {
        val cipher = TestAuthCipher()
        val blob = cipher.encrypt("abc".toByteArray())
        blob[0] = 99
        assertThrows { cipher.decrypt(blob) }
    }

    @Test
    fun `a different key cannot decrypt`() {
        val blob = TestAuthCipher(TestAuthCipher.generateKey()).encrypt("data".toByteArray())
        assertThrows { TestAuthCipher(TestAuthCipher.generateKey()).decrypt(blob) }
    }

    @Test
    fun `empty file is rejected`() {
        assertThrows { TestAuthCipher().decrypt(ByteArray(0)) }
    }

    private fun assertThrows(block: () -> Unit) {
        var threw = false
        try {
            block()
        } catch (e: AuthCipher.CipherFailure) {
            threw = true
        }
        assertTrue("expected CipherFailure", threw)
    }
}
