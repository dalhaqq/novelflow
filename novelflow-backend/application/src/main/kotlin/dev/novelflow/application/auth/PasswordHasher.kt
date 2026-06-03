package dev.novelflow.application.auth

import org.mindrot.jbcrypt.BCrypt

/**
 * Password hasher using bcrypt.
 *
 * New passwords are hashed with bcrypt (format: "$2a$...").
 * Legacy SHA-256 hashes (format: "salt:hash") are transparently
 * upgraded to bcrypt on successful login.
 *
 * @see VerificationResult for migration support
 */
object PasswordHasher {

    /**
     * Hash a password with bcrypt.
     * Returns a bcrypt hash string prefixed with "$2a$".
     */
    fun hash(password: String): String = BCrypt.hashpw(password, BCrypt.gensalt())

    /**
     * Verify a password against a stored hash.
     *
     * If the stored hash is a legacy SHA-256 format ("salt:hash"),
     * the password is verified against it and — on success — a new
     * bcrypt hash is returned via [VerificationResult.upgradedHash]
     * so the caller can persist the upgrade.
     */
    fun verify(password: String, storedHash: String): VerificationResult {
        // bcrypt hash — verify directly
        if (storedHash.startsWith("$2a$")) {
            val matches = BCrypt.checkpw(password, storedHash)
            return VerificationResult(matches)
        }

        // Legacy SHA-256 format: "salt:hash"
        val parts = storedHash.split(":")
        if (parts.size != 2) return VerificationResult(false)

        val salt = parts[0].hexToBytesOrNull() ?: return VerificationResult(false)
        val expectedHash = parts[1]

        val actualHash = sha256(salt, password.toByteArray()).toHex()
        if (actualHash != expectedHash) return VerificationResult(false)

        // Upgrade to bcrypt
        val upgradedHash = BCrypt.hashpw(password, BCrypt.gensalt())
        return VerificationResult(matches = true, upgradedHash = upgradedHash)
    }

    /**
     * Result of password verification.
     *
     * @property matches       Whether the password matched the stored hash
     * @property upgradedHash  If non-null, the stored hash was legacy SHA-256
     *                         and the caller should persist this bcrypt hash instead
     */
    data class VerificationResult(
        val matches: Boolean,
        val upgradedHash: String? = null,
    )

    // ── Legacy SHA-256 support (for migration only) ──

    private val sha256Digest = java.security.MessageDigest.getInstance("SHA-256")

    private fun sha256(salt: ByteArray, passwordBytes: ByteArray): ByteArray {
        sha256Digest.update(salt)
        return sha256Digest.digest(passwordBytes)
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(byte)
    }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { index ->
                substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
