package dev.novelflow.infrastructure.config

import dev.novelflow.application.port.*

/**
 * Wires an [AppConfig] from environment variables via [EnvConfig].
 */
fun EnvConfig.toAppConfig(): AppConfig = AppConfig(
    db = DatabaseConfig(
        host = getString("DB_HOST"),
        port = getInt("DB_PORT"),
        name = getString("DB_NAME"),
        user = getString("DB_USER"),
        password = getString("DB_PASSWORD"),
    ),
    auth = AuthConfig(
        jwtSecret = getString("JWT_SECRET"),
        jwtExpirationMs = getLong("JWT_EXPIRATION_MS"),
        jwtIssuer = getString("JWT_ISSUER"),
    ),
    ai = AIConfig(
        apiKey = getString("AI_API_KEY"),
        baseUrl = getString("AI_API_BASE_URL"),
        modelName = getString("AI_MODEL_NAME"),
        maxTokens = getInt("AI_MAX_TOKENS"),
        temperature = getDouble("AI_TEMPERATURE"),
    ),
    projector = ProjectorConfig(
        pollIntervalMs = getLong("PROJECTOR_POLL_INTERVAL_MS"),
    ),
)
