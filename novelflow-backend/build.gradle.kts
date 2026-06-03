val kotlinVersion: String by project

plugins {
    java
    kotlin("jvm") version "2.3.21" apply false
}

allprojects {
    group = "dev.novelflow"
    version = "1.0.0-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}

subprojects {
    afterEvaluate {
        dependencies {
            implementation(kotlin("stdlib"))
            runtimeOnly("ch.qos.logback:logback-classic:1.5.6")
            testImplementation(kotlin("test"))
            testImplementation("org.junit.jupiter:junit-jupiter:5.11.0")
        }

        tasks.withType<Test> {
            useJUnitPlatform()
        }

        tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile> {
            compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
            }
        }
    }
}
