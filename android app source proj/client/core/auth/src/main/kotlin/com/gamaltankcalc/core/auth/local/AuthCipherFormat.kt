package com.gamaltankcalc.core.auth.local

/**
 * Shared on-disk payload layout, used by every [AuthCipher] implementation so that the
 * format is defined in exactly one place:
 *
 * ```
 * byte 0            payload version (currently 1)
 * bytes 1..12       GCM IV (12 bytes, fresh per encryption)
 * bytes 13..n       ciphertext followed by the 16-byte GCM authentication tag
 * ```
 */
internal object AuthCipherFormat {
    const val VERSION: Byte = 1
    const val IV_LENGTH: Int = 12
    const val TAG_BITS: Int = 128

    fun pack(iv: ByteArray, ciphertext: ByteArray): ByteArray {
        require(iv.size == IV_LENGTH) { "IV must be $IV_LENGTH bytes" }
        val out = ByteArray(1 + iv.size + ciphertext.size)
        out[0] = VERSION
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(ciphertext, 0, out, 1 + iv.size, ciphertext.size)
        return out
    }

    fun ivOf(blob: ByteArray): ByteArray {
        require(blob.size > 1 + IV_LENGTH) { "payload too short" }
        require(blob[0] == VERSION) { "unsupported payload version ${blob[0]}" }
        return blob.copyOfRange(1, 1 + IV_LENGTH)
    }

    fun ciphertextOf(blob: ByteArray): ByteArray = blob.copyOfRange(1 + IV_LENGTH, blob.size)
}
