plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}

val kotlinxSerializationVersion: String by project

dependencies {
    implementation(project(":es-core"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$kotlinxSerializationVersion")
}
