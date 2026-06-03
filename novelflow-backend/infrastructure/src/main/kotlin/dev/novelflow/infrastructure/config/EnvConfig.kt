package dev.novelflow.infrastructure.config

import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/**
 * Exception thrown when a required environment variable is missing.
 *
 * @param key the name of the missing configuration key
 */
class ConfigException(key: String) : RuntimeException("Missing required configuration key: $key")

/**
 * Environment configuration loader.
 *
 * Loads key-value pairs from a `.env` file in the working directory on first access
 * and caches them. Falls back to [System.getenv] if the `.env` file does not exist.
 *
 * Usage:
 * ```
 * val env = EnvConfig()
 * val host = env.getString("DB_HOST")
 * val port = env.getInt("DB_PORT")
 * ```
 */
class EnvConfig {

    private val props: Map<String, String> by lazy { loadEnv() }

    /**
     * Returns the string value for [key], or throws [ConfigException] if not found.
     */
    fun getString(key: String): String =
        props[key] ?: throw ConfigException(key)

    /**
     * Returns the integer value for [key], or throws [ConfigException] if missing or malformed.
     */
    fun getInt(key: String): Int =
        getString(key).toInt()

    /**
     * Returns the long value for [key], or throws [ConfigException] if missing or malformed.
     */
    fun getLong(key: String): Long =
        getString(key).toLong()

    /**
     * Returns the double value for [key], or throws [ConfigException] if missing or malformed.
     */
    fun getDouble(key: String): Double =
        getString(key).toDouble()

    // -----------------------------------------------------------------------
    // Private helpers
    // -----------------------------------------------------------------------

    private fun loadEnv(): Map<String, String> {
        val envFile = Path.of(".env")
        return if (Files.exists(envFile)) {
            loadDotEnvFile(envFile)
        } else {
            System.getenv()
        }
    }

    private fun loadDotEnvFile(path: Path): Map<String, String> {
        val props = Properties()
        FileInputStream(path.toFile()).use { stream ->
            props.load(stream)
        }
        @Suppress("UNCHECKED_CAST")
        return props.entries.associate { (k, v) ->
            k.toString() to v.toString()
        }
    }
}
