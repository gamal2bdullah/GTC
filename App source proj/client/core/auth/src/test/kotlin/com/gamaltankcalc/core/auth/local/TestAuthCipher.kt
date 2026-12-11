package com.gamaltankcalc.core.auth.local

import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * JVM-only stand-in for [KeystoreAuthCipher].
 *
 * The Android Keystore provider does not exist under Robolectric, so the real Keystore
 * class cannot be instantiated in unit tests. This implementation uses a software AES key
 * with the *identical* payload format and GCM semantics, which lets the session-store tests
 * verify round-tripping, IV freshness, tamper detection and key separation for real.
 *
 * It is never compiled into the app; it lives in `src/test`.
 */
class TestAuthCipher(key: SecretKey = generateKey()) : AuthCipher {

    private val secretKey: SecretKey = key

    override fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return AuthCipherFormat.pack(cipher.iv, cipher.doFinal(plaintext))
    }

    override fun decrypt(blob: ByteArray): ByteArray {
        val iv: ByteArray
        val ciphertext: ByteArray
        try {
            iv = AuthCipherFormat.ivOf(blob)
            ciphertext = AuthCipherFormat.ciphertextOf(blob)
        } catch (e: IllegalArgumentException) {
            throw AuthCipher.CipherFailure(e.message ?: "invalid payload")
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        return try {
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(AuthCipherFormat.TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw AuthCipher.CipherFailure("decrypt failed: ${e.javaClass.simpleName}")
        }
    }

    companion object {
        fun generateKey(): SecretKey =
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }
}
