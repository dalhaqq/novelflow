package dev.novelflow.application.port

/**
 * Configuration for JWT authentication.
 *
 * Values are expected to be injected from environment variables:
 * - [jwtSecret] from JWT_SECRET
 * - [jwtExpirationMs] from JWT_EXPIRATION_MS
 * - [jwtIssuer] from JWT_ISSUER (default: "novelflow")
 */
data class AuthConfig(
    val jwtSecret: String,
    val jwtExpirationMs: Long,
    val jwtIssuer: String
)
