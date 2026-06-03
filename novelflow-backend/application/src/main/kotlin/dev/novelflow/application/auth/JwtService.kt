package dev.novelflow.application.auth

import dev.novelflow.application.port.AuthConfig
import java.time.Instant
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Manual JWT implementation using HMAC-SHA256.
 *
 * No external JWT library dependency. Builds and verifies JWTs
 * using standard Java crypto APIs and manual JSON construction.
 *
 * Header:  Base64URL({"alg":"HS256","typ":"JWT"})
 * Payload: Base64URL({"sub":"<userId>","email":"<email>","iat":<epochSec>,"exp":<epochSec>})
 * Signature: HMAC-SHA256 of "header.payload" using config.jwtSecret
 */
class JwtService(private val config: AuthConfig) {

    private val base64UrlEncoder = Base64.getUrlEncoder().withoutPadding()
    private val base64UrlDecoder = Base64.getUrlDecoder()

    /**
     * Generate a signed JWT for the given user principal.
     */
    fun generateToken(user: UserPrincipal): String {
        val header = """{"alg":"HS256","typ":"JWT"}"""
        val now = Instant.now()
        val exp = now.plusMillis(config.jwtExpirationMs)

        val payload = buildJsonPayload(user, now.epochSecond, exp.epochSecond)

        val headerEncoded = base64UrlEncoder.encodeToString(header.toByteArray())
        val payloadEncoded = base64UrlEncoder.encodeToString(payload.toByteArray())
        val signingInput = "$headerEncoded.$payloadEncoded"

        val signature = hmacSha256(signingInput)
        val signatureEncoded = base64UrlEncoder.encodeToString(signature)

        return "$headerEncoded.$payloadEncoded.$signatureEncoded"
    }

    /**
     * Validate a JWT and return the [UserPrincipal] if valid, or null if:
     * - The token format is malformed
     * - The signature does not match
     * - The token has expired
     */
    fun validateToken(token: String): UserPrincipal? {
        val parts = token.split(".")
        if (parts.size != 3) {
            println("[JWT] FAIL: ${parts.size} parts instead of 3")
            return null
        }

        val (headerEncoded, payloadEncoded, signatureEncoded) = parts

        // Recompute and verify signature
        val signingInput = "$headerEncoded.$payloadEncoded"
        val expectedSignature = hmacSha256(signingInput)
        val expectedSignatureEncoded = base64UrlEncoder.encodeToString(expectedSignature)

        if (signatureEncoded != expectedSignatureEncoded) {
            println("[JWT] FAIL: signature mismatch")
            println("[JWT]   sig: ${signatureEncoded.take(20)}...")
            println("[JWT]   exp: ${expectedSignatureEncoded.take(20)}...")
            return null
        }

        // Decode and parse payload
        val payloadJson = try {
            String(base64UrlDecoder.decode(payloadEncoded))
        } catch (e: IllegalArgumentException) {
            println("[JWT] FAIL: base64 decode: ${e.message}")
            return null
        }

        val userId = extractJsonString(payloadJson, "sub")
        if (userId == null) {
            println("[JWT] FAIL: no 'sub' in payload: $payloadJson")
            return null
        }
        val email = extractJsonString(payloadJson, "email")
        if (email == null) {
            println("[JWT] FAIL: no 'email' in payload: $payloadJson")
            return null
        }
        val exp = extractJsonLong(payloadJson, "exp")
        if (exp == null) {
            println("[JWT] FAIL: no 'exp' in payload: $payloadJson")
            return null
        }

        if (Instant.now().epochSecond >= exp) {
            println("[JWT] FAIL: expired (now=${Instant.now().epochSecond}, exp=$exp)")
            return null
        }

        println("[JWT] OK: userId=$userId email=$email")
        return UserPrincipal(userId = userId, email = email)
    }

    /**
     * Compute HMAC-SHA256 of the input using the configured secret.
     */
    private fun hmacSha256(input: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val key = SecretKeySpec(config.jwtSecret.toByteArray(), "HmacSHA256")
        mac.init(key)
        return mac.doFinal(input.toByteArray())
    }

    /**
     * Build a minimal JSON payload string.
     * Escapes double quotes and backslashes in the email field.
     */
    private fun buildJsonPayload(user: UserPrincipal, iat: Long, exp: Long): String {
        val escapedEmail = user.email
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        return """{"sub":"${user.userId}","email":"$escapedEmail","iat":$iat,"exp":$exp}"""
    }

    /**
     * Extract a string value for the given key from a simple JSON string.
     * Expects: "key":"value" (simple values without nested quotes).
     * Uses indexOf/substring to avoid regex edge cases with numeric-suffix keys.
     */
    private fun extractJsonString(json: String, key: String): String? {
        val searchKey = "\"$key\":\""
        val idx = json.indexOf(searchKey)
        if (idx < 0) return null
        val start = idx + searchKey.length
        val end = json.indexOf('"', start)
        if (end < 0) return null
        return json.substring(start, end)
    }

    /**
     * Extract a numeric value for the given key from a simple JSON string.
     * Expects: "key":<number>
     */
    private fun extractJsonLong(json: String, key: String): Long? {
        val searchKey = "\"$key\":"
        val idx = json.indexOf(searchKey)
        if (idx < 0) return null
        val start = idx + searchKey.length
        val after = json.drop(start)
        val commaIdx = after.indexOf(',')
        val braceIdx = after.indexOf('}')
        val end = when {
            commaIdx >= 0 -> if (braceIdx >= 0) minOf(commaIdx, braceIdx) else commaIdx
            braceIdx >= 0 -> braceIdx
            else -> after.length
        }
        return after.substring(0, end).trim().toLongOrNull()
    }
}
