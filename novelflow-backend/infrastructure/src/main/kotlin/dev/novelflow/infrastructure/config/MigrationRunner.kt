package dev.novelflow.infrastructure.config

import org.flywaydb.core.Flyway
import org.slf4j.LoggerFactory
import javax.sql.DataSource

object MigrationRunner {

    private val logger = LoggerFactory.getLogger(MigrationRunner::class.java)

    private const val MIGRATIONS_LOCATION = "db/migration"

    fun migrate(dataSource: DataSource) {
        val flyway = Flyway.configure()
            .dataSource(dataSource)
            .locations(MIGRATIONS_LOCATION)
            .load()

        val result = flyway.migrate()

        if (result.migrationsExecuted > 0) {
            logger.info(
                "Flyway migration completed: {} migration(s) executed.",
                result.migrationsExecuted
            )
            result.migrations.forEach { migration ->
                logger.info(
                    "  Applied: {} (version={})",
                    migration.description,
                    migration.version
                )
            }
        } else {
            logger.info("Flyway migration: no new migrations to apply. Schema is up to date.")
        }

        if (result.warnings.isNotEmpty()) {
            result.warnings.forEach { warning ->
                logger.warn("Flyway warning: {}", warning)
            }
        }
    }
}
