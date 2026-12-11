package com.gamaltankcalc.core.auth.local

import com.gamaltankcalc.core.auth.domain.AuthIdentity
import com.gamaltankcalc.core.auth.domain.AuthSession
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Atomic, encrypted persistence for the active session (Sections 7.2 / 7.4).
 *
 * Only ciphertext touches disk. Layout of the on-disk file is exactly the [AuthCrypto]
 * payload: `[version][IV][ciphertext+tag]`. A single file keeps save/clear atomic — there is
 * no window in which a token exists without its metadata.
 *
 * Read outcomes are explicit so the caller can distinguish "no session" from "corrupt
 * session" and fail safely in both cases without ever crashing startup.
 */
class SecureSessionStore(
    private val directory: File,
    private val crypto: AuthCipher,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {

    sealed interface ReadOutcome {
        data class Present(val session: AuthSession) : ReadOutcome
        data object Absent : ReadOutcome
        data class Corrupt(val diagnostic: String) : ReadOutcome
        data class Unavailable(val diagnostic: String) : ReadOutcome
    }

    @Serializable
    private data class StoredSession(
        val token: String,
        @SerialName("user_id") val userId: String,
        val username: String,
        @SerialName("device_id") val deviceId: String,
        @SerialName("max_devices") val maxDevices: Int? = null,
        @SerialName("issued_at") val issuedAt: Long,
        @SerialName("expires_at") val expiresAt: Long,
        // Defaulted so a session stored by a build without this field still
        // decrypts after an update — otherwise every existing user would be
        // silently logged out by the upgrade.
        val role: String = AuthIdentity.ROLE_USER
    )

    private val file: File get() = File(directory, FILE_NAME)

    /** Encrypt-and-write the whole session in one operation. */
    fun save(session: AuthSession): Result<Unit> = runCatching {
        val payload = StoredSession(
            token = session.token,
            userId = session.userId,
            username = session.username,
            deviceId = session.deviceId,
            maxDevices = session.maxDevices,
            issuedAt = session.issuedAtEpochMillis,
            expiresAt = session.expiresAtEpochMillis,
            role = session.role
        )
        val plaintext = json.encodeToString(StoredSession.serializer(), payload).toByteArray()
        val ciphertext = crypto.encrypt(plaintext)

        directory.mkdirs()
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.outputStream().use { it.write(ciphertext) }
        if (!tmp.renameTo(file)) {
            file.outputStream().use { it.write(ciphertext) }
            tmp.delete()
        }
    }

    /** Read and decrypt. Never throws. */
    fun read(): ReadOutcome {
        if (!file.exists()) return ReadOutcome.Absent
        val blob = runCatching { file.readBytes() }.getOrElse {
            return ReadOutcome.Unavailable("read_failed")
        }
        if (blob.isEmpty()) {
            // A zero-length file can only be a failed earlier write.
            clear()
            return ReadOutcome.Absent
        }
        val plaintext = try {
            crypto.decrypt(blob)
        } catch (e: AuthCipher.CipherFailure) {
            // Corrupt payload or invalidated key. Remove *only* the auth record so that
            // startup cannot loop, and require a fresh login. Engineering data untouched.
            clear()
            return ReadOutcome.Corrupt(e.message ?: "decrypt_failed")
        }
        val stored = try {
            json.decodeFromString(StoredSession.serializer(), plaintext.decodeToString())
        } catch (e: Exception) {
            clear()
            return ReadOutcome.Corrupt("json_invalid")
        }
        return ReadOutcome.Present(
            AuthSession(
                token = stored.token,
                userId = stored.userId,
                username = stored.username,
                deviceId = stored.deviceId,
                maxDevices = stored.maxDevices,
                issuedAtEpochMillis = stored.issuedAt,
                expiresAtEpochMillis = stored.expiresAt,
                role = stored.role
            )
        )
    }

    /**
     * Delete the auth record only.
     *
     * Deliberately scoped to this single file — projects, tanks, calculations, reports and
     * preferences live in unrelated storage and must never be touched by logout.
     */
    fun clear() {
        runCatching { file.delete() }
        runCatching { File(directory, "$FILE_NAME.tmp").delete() }
    }

    /** Exposed for tests: verifies the raw bytes on disk contain no plaintext token. */
    fun rawBytesOrNull(): ByteArray? = if (file.exists()) runCatching { file.readBytes() }.getOrNull() else null

    companion object {
        private const val FILE_NAME = "auth_session.bin"
    }
}
