package com.gamaltankcalc.core.auth.local

/**
 * Authenticated-encryption boundary.
 *
 * Extracted as an interface for one concrete reason: the Android Keystore provider does
 * not exist in a JVM/Robolectric test runtime, so the session-store logic would be
 * untestable if it were welded to `AndroidKeyStore`. Production always uses
 * [KeystoreAuthCipher]; tests substitute a JCE `AES/GCM/NoPadding` implementation that
 * exercises the identical payload format and tamper detection.
 */
interface AuthCipher {

    class CipherFailure(message: String, cause: Throwable? = null) : Exception(message, cause)

    /** Encrypt [plaintext] into a self-describing versioned blob. */
    fun encrypt(plaintext: ByteArray): ByteArray

    /** Decrypt a blob produced by [encrypt]; throws [CipherFailure] on any failure. */
    fun decrypt(blob: ByteArray): ByteArray
}
