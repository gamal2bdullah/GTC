package com.gamaltankcalc.core.auth.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed authenticated encryption (Section 7.2).
 *
 * Design:
 *  - AES-256/GCM/NoPadding, key generated once inside `AndroidKeyStore` and non-exportable.
 *  - A fresh random IV for **every** encryption (never reused, never derived from data).
 *  - Payload layout: `[1-byte version][12-byte IV][ciphertext+16-byte GCM tag]`.
 *  - GCM authentication is verified on decrypt; tampered ciphertext throws.
 *
 * `EncryptedSharedPreferences` / `MasterKey` are deliberately NOT used: AndroidX Security
 * Crypto 1.1.0 deprecates them in favour of raw Keystore primitives.
 */
class KeystoreAuthCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : AuthCipher {

    private fun cryptoError(message: String, cause: Throwable? = null) =
        AuthCipher.CipherFailure(message, cause)

    /** Encrypt [plaintext] into a self-describing versioned byte blob. */
    override fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obtainOrCreateKey())
        // Cipher generates a unique IV; we must persist it alongside the ciphertext.
        val iv = cipher.iv
        if (iv.size != AuthCipherFormat.IV_LENGTH) {
            throw cryptoError("Unexpected IV length ${iv.size}")
        }
        val ciphertext = cipher.doFinal(plaintext)
        return AuthCipherFormat.pack(iv, ciphertext)
    }

    /** Decrypt a blob produced by [encrypt]; throws [CryptoException] on any failure. */
    override fun decrypt(blob: ByteArray): ByteArray {
        val iv: ByteArray
        val ciphertext: ByteArray
        try {
            iv = AuthCipherFormat.ivOf(blob)
            ciphertext = AuthCipherFormat.ciphertextOf(blob)
        } catch (e: IllegalArgumentException) {
            throw cryptoError(e.message ?: "invalid payload")
        }

        val key = existingKeyOrNull() ?: throw cryptoError("Keystore key missing")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        try {
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(AuthCipherFormat.TAG_BITS, iv))
            return cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            // AEAD authentication failure, key invalidation, or corrupt input.
            throw cryptoError("Decrypt failed: ${e.javaClass.simpleName}", e)
        }
    }

    /** Remove the key. Used only when a key is provably unusable. */
    fun deleteKey() {
        runCatching { keyStore().deleteEntry(keyAlias) }
    }

    private fun obtainOrCreateKey(): SecretKey = existingKeyOrNull() ?: createKey()

    private fun existingKeyOrNull(): SecretKey? = try {
        val ks = keyStore()
        (ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
    } catch (e: Exception) {
        null
    }

    private fun createKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            // No user-authentication requirement: the session must be readable at cold
            // start without a biometric prompt. The key remains non-exportable.
            .setUserAuthenticationRequired(false)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    companion object {
        const val DEFAULT_KEY_ALIAS = "gamaltankcalc_auth_session_key_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
    }
}
