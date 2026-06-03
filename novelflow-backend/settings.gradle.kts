pluginManagement {
    val kotlinVersion: String by settings
    val ktorVersion: String by settings
    plugins {
        kotlin("jvm") version kotlinVersion
        kotlin("plugin.serialization") version kotlinVersion
        id("io.ktor.plugin") version ktorVersion
    }
}

rootProject.name = "novelflow-backend"

include(":es-core")
include(":domain")
include(":application")
include(":infrastructure")
include(":api")
