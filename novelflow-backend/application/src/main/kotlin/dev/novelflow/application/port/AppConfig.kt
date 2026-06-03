package dev.novelflow.application.port

/**
 * Aggregated application configuration bundle.
 *
 * All sub-configs are wired from environment variables.
 * The factory method [AppConfig.fromEnv] lives in the infrastructure module.
 */
data class AppConfig(
    val db: DatabaseConfig,
    val auth: AuthConfig,
    val ai: AIConfig,
    val projector: ProjectorConfig,
)

/**
 * PostgreSQL database connection settings.
 */
data class DatabaseConfig(
    val host: String,
    val port: Int,
    val name: String,
    val user: String,
    val password: String,
)

/**
 * AI / LLM service settings.
 *
 * Used by T34 (OpenAIClient).
 */
data class AIConfig(
    val apiKey: String,
    val baseUrl: String,
    val modelName: String,
    val maxTokens: Int,
    val temperature: Double,
)

/**
 * Novel Projector polling settings.
 */
data class ProjectorConfig(
    val pollIntervalMs: Long,
)
