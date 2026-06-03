val ktorVersion: String by project
val graphqlKtorVersion: String by project
val exposedVersion: String by project

plugins {
    kotlin("jvm")
    id("io.ktor.plugin")
}

application {
    mainClass.set("dev.novelflow.api.MainKt")
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(project(":es-core"))
    implementation(project(":infrastructure"))

    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-websockets:$ktorVersion")
    implementation("com.expediagroup:graphql-kotlin-ktor-server:$graphqlKtorVersion")
    implementation("io.ktor:ktor-server-auth:$ktorVersion")
    implementation("io.ktor:ktor-server-auth-jwt:$ktorVersion")
    implementation("io.ktor:ktor-server-cors:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("org.jetbrains.exposed:exposed-core:$exposedVersion")
}
