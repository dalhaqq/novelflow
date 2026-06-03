package dev.novelflow.infrastructure.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database
import javax.sql.DataSource

object DatabaseConfig {

    private const val ENV_DB_HOST = "DB_HOST"
    private const val ENV_DB_PORT = "DB_PORT"
    private const val ENV_DB_NAME = "DB_NAME"
    private const val ENV_DB_USER = "DB_USER"
    private const val ENV_DB_PASSWORD = "DB_PASSWORD"

    private const val DEFAULT_POOL_SIZE = 10
    private const val DEFAULT_CONNECTION_TIMEOUT_MS = 30_000L
    private const val DEFAULT_IDLE_TIMEOUT_MS = 600_000L

    fun createDataSource(): DataSource {
        val host = getRequiredEnv(ENV_DB_HOST)
        val port = getRequiredEnv(ENV_DB_PORT)
        val dbName = getRequiredEnv(ENV_DB_NAME)
        val user = getRequiredEnv(ENV_DB_USER)
        val password = getRequiredEnv(ENV_DB_PASSWORD)

        val jdbcUrl = "jdbc:postgresql://$host:$port/$dbName"

        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            this.username = user
            this.password = password
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = DEFAULT_POOL_SIZE
            connectionTimeout = DEFAULT_CONNECTION_TIMEOUT_MS
            idleTimeout = DEFAULT_IDLE_TIMEOUT_MS
            poolName = "NovelFlowPool"
            validate()
        }

        return HikariDataSource(hikariConfig)
    }

    /**
     * Create a [HikariDataSource] from an already-parsed [dev.novelflow.application.port.DatabaseConfig].
     * Used by [dev.novelflow.api.AppModule] when config values come from the factory chain
     * rather than raw environment variables.
     */
    fun createDataSource(config: dev.novelflow.application.port.DatabaseConfig): DataSource {
        val jdbcUrl = "jdbc:postgresql://${config.host}:${config.port}/${config.name}"

        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            username = config.user
            password = config.password
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = DEFAULT_POOL_SIZE
            connectionTimeout = DEFAULT_CONNECTION_TIMEOUT_MS
            idleTimeout = DEFAULT_IDLE_TIMEOUT_MS
            poolName = "NovelFlowPool"
            validate()
        }

        return HikariDataSource(hikariConfig)
    }

    fun connect(dataSource: DataSource): Database =
        Database.connect(dataSource)

    private fun getRequiredEnv(key: String): String =
        System.getenv(key) ?: throw IllegalStateException(
            "Missing required environment variable: $key. " +
                "Ensure it is set in .env or system environment."
        )
}
