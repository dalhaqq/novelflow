## 2026-06-01 14:00 — JDK 25 incompatibility (RESOLVED)

**Status**: Resolved — JDK 21 is now set via `JAVA_HOME=E:\jdks\ms-21.0.11`.

---

## 2026-06-01 — Pre-existing broken dependencies

**Issue 1**: `io.github.microutils:kotlin-logging-jvm:7.0.5` doesn't exist on Maven Central (group was renamed to `io.github.oshai`).

**Fix**: Changed group to `io.github.oshai:kotlin-logging-jvm:7.0.5` in `es-core/build.gradle.kts`.

**Issue 2**: `io.ktor:ktor-server-graphql:3.1.2` never existed on Maven Central. Ktor does not publish a graphql artifact.

**Fix**: Replaced with `com.expediagroup:graphql-kotlin-ktor-server:9.0.0` in `api/build.gradle.kts`. Version added as `graphqlKtorVersion` in `gradle.properties`.

---

## Build Verification — PASSED ✅
`.\gradlew build --no-daemon` exit code 0 (2m 53s). All 5 subprojects compile successfully:
- es-core ✓
- domain ✓
- application ✓
- infrastructure ✓
- api ✓
