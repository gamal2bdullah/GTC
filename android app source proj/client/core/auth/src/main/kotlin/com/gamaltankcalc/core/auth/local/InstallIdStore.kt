package com.gamaltankcalc.core.auth.local

import java.io.File
import java.util.UUID

/**
 * Persistent application-install identifier (Section 6).
 *
 * This is an *install* identifier, not hardware attestation. It is stable for the lifetime
 * of the app installation, survives process death and logout, and is deliberately destroyed
 * by clearing app data or reinstalling. No IMEI, serial, MAC, Android ID or advertising ID
 * is consulted anywhere.
 *
 * A plain file (rather than DataStore) is used so that the read-modify-write can be made
 * atomic under a process-wide lock, which is what "concurrent first launch must not create
 * two identifiers" actually requires.
 */
class InstallIdStore(
    private val directory: File,
    private val expectedPrefix: String = DEFAULT_PREFIX
) {

    private val file: File get() = File(directory, FILE_NAME)

    /**
     * Return the existing identifier, generating and persisting one if absent or corrupt.
     *
     * Synchronised on a JVM-wide monitor keyed by the target path so that two coroutines
     * racing at first launch cannot each mint an identifier.
     */
    fun getOrCreate(): String = synchronized(lockFor(file.absolutePath)) {
        val existing = readValid()
        if (existing != null) return existing

        // LOWERCASE is mandatory, not cosmetic. The backend validates device ids with
        // /^DEV-[0-9a-f]{8}-...$/ — lowercase hex only. An uppercase id is rejected as
        // "A valid device_id is required." BEFORE the password is ever compared, so
        // login fails with UNAUTHORIZED no matter how correct the credentials are.
        // UUID.toString() is already lowercase; .lowercase() documents the dependency.
        val generated = expectedPrefix + UUID.randomUUID().toString().lowercase()
        directory.mkdirs()
        // Write to a temp file then rename: a torn write can never leave a half id.
        val tmp = File(directory, "$FILE_NAME.tmp")
        tmp.writeText(generated)
        if (!tmp.renameTo(file)) {
            // Fall back to a direct write if the rename is refused by the filesystem.
            file.writeText(generated)
            tmp.delete()
        }
        generated
    }

    /** Read without generating. Returns null when absent or malformed. */
    fun peek(): String? = synchronized(lockFor(file.absolutePath)) { readValid() }

    /** Removes the identifier. Only for explicit admin/test resets — never called on logout. */
    fun clear() = synchronized(lockFor(file.absolutePath)) {
        file.delete()
    }

    private fun readValid(): String? {
        if (!file.exists()) return null
        val raw = runCatching { file.readText().trim() }.getOrNull() ?: return null
        if (isValid(raw)) return raw
        // An id written by a build that upper-cased the UUID is still the SAME install;
        // normalise it rather than minting a new one, which would consume another
        // device seat on every launch after the fix.
        // Lowercase only the UUID part: the "DEV-" prefix is itself uppercase and must
        // stay that way, which is why lowercasing the whole string would fail.
        val normalised = expectedPrefix + raw.removePrefix(expectedPrefix).lowercase()
        if (normalised != raw && isValid(normalised)) {
            runCatching { file.writeText(normalised) }
            return normalised
        }
        return null
    }

    private fun isValid(candidate: String): Boolean {
        if (!candidate.startsWith(expectedPrefix)) return false
        val uuidPart = candidate.removePrefix(expectedPrefix)
        if (uuidPart.isEmpty()) return false
        // Lowercase hex ONLY, mirroring the backend's
        // /^DEV-[0-9a-f]{8}-...$/ exactly. Accepting uppercase here would let a
        // broken id look valid locally while the server rejects it on every login.
        if (uuidPart != uuidPart.lowercase()) return false
        // Must parse as a UUID; anything else is treated as corruption and regenerated.
        return runCatching { UUID.fromString(uuidPart) }.isSuccess
    }

    companion object {
        const val DEFAULT_PREFIX = "DEV-"
        private const val FILE_NAME = "install_id.dat"

        private val locks = HashMap<String, Any>()

        private fun lockFor(path: String): Any = synchronized(locks) {
            locks.getOrPut(path) { Any() }
        }
    }
}
