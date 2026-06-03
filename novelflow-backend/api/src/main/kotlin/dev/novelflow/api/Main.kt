package dev.novelflow.api

import dev.novelflow.infrastructure.config.DatabaseConfig
import dev.novelflow.infrastructure.config.EnvConfig
import dev.novelflow.infrastructure.config.MigrationRunner
import dev.novelflow.infrastructure.config.toAppConfig
import io.ktor.server.engine.*
import io.ktor.server.netty.*

/**
 * NovelFlow API entry point.
 *
 * 1. Loads environment configuration via [EnvConfig]
 * 2. Initialises the PostgreSQL connection pool and runs Flyway migrations
 * 3. Builds the full application dependency graph ([AppModule])
 * 4. Starts the Ktor Netty embedded server
 */
fun main() {
    // ---- 1. Environment configuration ---------------------------------------
    val envConfig = EnvConfig()
    val appConfig = envConfig.toAppConfig()

    // ---- 2. Database --------------------------------------------------------
    val dataSource = DatabaseConfig.createDataSource(appConfig.db)
    MigrationRunner.migrate(dataSource)

    // ---- 3. Dependency graph ------------------------------------------------
    val appModule = AppModule(appConfig)

    // ---- 4. HTTP server -----------------------------------------------------
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080

    embeddedServer(Netty, port = port) {
        module(appConfig, appModule)
    }.start(wait = true)
}
