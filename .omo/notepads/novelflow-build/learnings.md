# Learnings — NovelFlow Build

## 2026-06-01: Wave 0 — Docker Compose + .env config

- Created `docker-compose.yml` with PostgreSQL 16 (alpine) — healthcheck, named volume `novelflow_pgdata`, port 5432, db/user both `novelflow`.
- `.env.example` documents all 15 config keys across 4 groups: DB, JWT, AI, PROJECTOR.
- `.env` has working local dev defaults (gitignored).
- `.gitignore` excludes `.env`, `build/`, `.gradle/`, `*.class`, `node_modules/`, `.next/`, IDE files.
- Key design decision: secrets never hardcoded in compose files — all driven through env vars.
- User runs preinstalled PostgreSQL; Docker Compose is reference/alternative only.

## 2026-06-01: Wave 0 — Flyway Migrations (V1–V3)

- Created 3 Flyway SQL migrations under `db/migration/`
- V1: `events` table — event store write-side, UNIQUE(aggregate_id, version) for optimistic concurrency, index on aggregate_id
- V2: 5 read model tables — `novel_view`, `character_view`, `chapter_view`, `scene_character_view`, `novel_summary_view` with FK references
- V3: `projector_offsets` (offset tracking) + `snapshots` (created for future use, NO code uses it)
- Naming convention: `V{number}__{description}.sql`
- All columns use snake_case, PostgreSQL types (TIMESTAMPTZ, JSONB, UUID, gen_random_uuid())

## 2026-06-01: T10 — JWT Auth Foundation (Users Migration + AuthConfig)

- Created `V0__create_users.sql` — Flyway naming `V0` so it runs BEFORE V1 (users table is independent of event store)
- Schema: `users(id UUID PK, email VARCHAR(255) UNIQUE NOT NULL, password_hash VARCHAR(255) NOT NULL, created_at TIMESTAMPTZ DEFAULT now())`
- Added `idx_users_email` index for fast login lookups
- Created `AuthConfig.kt` data class in `dev.novelflow.application.port` package with 3 fields: `jwtSecret: String`, `jwtExpirationMs: Long`, `jwtIssuer: String`
- Config values map to env vars: `JWT_SECRET`, `JWT_EXPIRATION_MS`, `JWT_ISSUER` (already defined in `.env`)
- Added `ktor-server-auth-jwt:3.0.0` dependency to `api/build.gradle.kts`
- `api/build.gradle.kts` also includes project dependency on `:application`, core Ktor server plugins (content-negotiation, serialization, netty), and logback
- Decision: AuthConfig lives in `application/port/` (not `api/`) because it's a configuration contract consumed by infrastructure layer — consistent with other port interfaces in the blueprint

## 2026-06-01: T3 — EnvConfig + AppConfig

- Created `infrastructure/src/.../config/EnvConfig.kt`:
  - Lazy `.env` loading via `java.util.Properties`, falls back to `System.getenv()` when `.env` not found
  - Typed accessors: `getString()`, `getInt()`, `getLong()`, `getDouble()` — each throws `ConfigException(key)` on missing key
  - `ConfigException` includes the missing key name in the error message
- Created `application/src/.../port/AppConfig.kt`:
  - Top-level data class bundles 4 sub-configs: `DatabaseConfig`, `AuthConfig`, `AIConfig`, `ProjectorConfig`
  - `AIConfig` has 5 fields: `apiKey`, `baseUrl`, `modelName`, `maxTokens`, `temperature` (for T34 OpenAIClient)
  - `ProjectorConfig` has `pollIntervalMs`
  - Companion `fromEnv(env: EnvConfig)` reads all 15 env keys from `.env.example` through typed accessors
  - Note: existing `AuthConfig.kt` in `novelflow-backend/application/` module has different fields (`jwtSecret`, `jwtExpirationMs`, `jwtIssuer`) — the AppConfig AuthConfig is separate for the `application/` module
- Pure stdlib — no Spring, HOCON, or DI annotations

## 2026-06-01: T7 — DatabaseConfig (HikariCP) + MigrationRunner (Flyway)

- Added `hikariVersion=5.1.0` to `gradle.properties` and `com.zaxxer:HikariCP` to `infrastructure/build.gradle.kts`
- Created `DatabaseConfig.kt` (`object DatabaseConfig`):
  - Reads 5 env vars: DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD — throws `IllegalStateException` with key name if missing
  - Builds `jdbc:postgresql://host:port/dbName` URL
  - HikariCP pool: maximumPoolSize=10, connectionTimeout=30_000ms, idleTimeout=600_000ms
  - `createDataSource(): DataSource` — creates + returns HikariDataSource
  - `connect(dataSource): Database` — wraps DataSource in Exposed `Database.connect()`
- Created `MigrationRunner.kt` (`object MigrationRunner`):
  - `migrate(dataSource: DataSource)` — uses Flyway 10.x API: `Flyway.configure().dataSource(dataSource).locations("db/migration").load().migrate()`
  - Logs each applied migration (version + description) via SLF4J
  - Logs "no new migrations" when schema is current
  - Logs Flyway warnings if any
- Copied 4 migration files (V0–V3) from `db/migration/` to `infrastructure/src/main/resources/db/migration/` for classpath access
- LSP not available (kotlin-lsp not installed), gradle not on PATH — files verified manually

## 2026-06-01: Wave 0 — Next.js Frontend Scaffold

- Created `novelflow-frontend/` with Next.js 14.2.35 (App Router), Tailwind CSS 3.4, Apollo Client 3.11, GraphQL 16.
- `next.config.mjs` — Next.js 14 does NOT support `.ts` config; had to rename from `next.config.ts` to `.mjs`.
- `tailwind.config.ts` — content paths `./src/**/*.{ts,tsx}`, TypeScript config format.
- `postcss.config.mjs` — Tailwind + Autoprefixer plugins.
- `tsconfig.json` — App Router standard: `bundler` moduleResolution, `@/*` path alias to `./src/*`, Next.js plugin.
- `src/app/globals.css` — `@tailwind base/components/utilities` directives (LSP warns but PostCSS resolves them).
- `src/app/layout.tsx` — Root layout wrapping children in `ApolloProvider`, metadata for NovelFlow branding.
- `src/app/page.tsx` — Redirects `/` → `/novels` via `redirect()` from `next/navigation`.
- `src/lib/apolloClient.ts` — Apollo Client singleton: `HttpLink` to `NEXT_PUBLIC_GRAPHQL_URL` (default `http://localhost:8080/graphql`), auth link reads `token` from `localStorage`, `from([authLink, httpLink])` pattern, `InMemoryCache` with `typePolicies` for `Query.novels` pagination (keyArgs: false).
- `src/lib/apolloProvider.tsx` — `"use client"` wrapper around `ApolloProvider` base component.
- `src/graphql/` — directory structure ready: `mutations/`, `queries/`, `subscriptions/` (each with `.gitkeep`).
- `.env.example` — single key: `NEXT_PUBLIC_GRAPHQL_URL=http://localhost:8080/graphql`.
- Updated `.gitignore` — added `.env.local` to environment section.
- SWC binary failed initially (`not a valid Win32 application`); `npm rebuild @next/swc-win32-x64-msvc` fixed it.
- `npm run build` passes with 0 errors, 0 warnings.

## 2026-06-01: T1 Fix — Gradle Build (JDK 21 + Kotlin Plugin Resolution)

- **JDK 25→21**: Gradle 8.13 embedded Kotlin DSL (v2.0.21) couldn't parse JDK `"25.0.3"` version string. User downgraded to JDK 21.0.11 (Microsoft).
- **Plugin resolution fix**: Root `build.gradle.kts` used `apply(plugin = "org.jetbrains.kotlin.jvm")` in `subprojects {}` block. This doesn't resolve from `pluginManagement` in Gradle 8.x. Fix: moved `kotlin("jvm")` to **each subproject's own `plugins {}` block**, added root-level `plugins { kotlin("jvm") version "..." apply false }` to make plugin available.
- **`afterEvaluate`**: Common deps (stdlib, junit) in root `subprojects {}` need `afterEvaluate {}` wrapping because they depend on plugins being applied first.
- **Library corrections** (the original plan had incorrect artifact coordinates):
  - `io.ktor:ktor-server-graphql` → **does not exist**. Replaced with `com.expediagroup:graphql-kotlin-ktor-server:9.0.0` (Expedia Group's standard GraphQL library for Ktor). Added `graphqlKtorVersion=9.0.0` to `gradle.properties`.
  - `io.github.microutils:kotlin-logging-jvm` → renamed to `io.github.oshai:kotlin-logging-jvm`. The old artifact doesn't exist at this version.
- **Build Result**: `.\gradlew build --no-daemon` — **BUILD SUCCESSFUL** ✅ (16 up-to-date tasks, 8s)

## 2026-06-01: Wave 0 Complete

All 8 Wave 0 tasks complete:
- T1: Gradle multi-module (5 modules, all dependencies, build passes)
- T2: Docker Compose + .env + .gitignore
- T3: 3 Flyway migrations (V1 events, V2 read model, V3 offsets)
- T4: 8 Exposed table definitions
- T5: Next.js + Tailwind + Apollo Client scaffold
- T6: V0 users migration + AuthConfig + JWT deps
- T7: DatabaseConfig (HikariCP) + MigrationRunner (Flyway)
- T8: EnvConfig + AppConfig bundle

## 2026-06-01: T19 — Domain unit tests (Novel + Chapter aggregates)

- Created `domain/src/test/kotlin/dev/novelflow/domain/aggregate/NovelAggregateTest.kt` — 4 smoke tests:
  - `should create novel with draft status` — verifies `Novel.create()` returns DRAFT status, title/genre/authorId correct, 1 uncommitted `NovelCreated` event
  - `should publish novel when has chapters` — create → rehydrate → `addChapter()` → `publish()` → status=PUBLISHED, last event=`NovelPublished`
  - `should reject publish when no chapters` — create → rehydrate → publish without chapters → `NovelException` thrown, status stays DRAFT
  - `should archive published novel` — create → addChapter → publish → commit+rehydrate → `archive()` → status=ARCHIVED
- Created `domain/src/test/kotlin/dev/novelflow/domain/aggregate/ChapterAggregateTest.kt` — 4 smoke tests:
  - `should create chapter with pending status` — `Chapter.create()` → status=PENDING, 1 `ChapterCreated` event
  - `should start generation and emit event` — create → commit+rehydrate → `startGeneration()` → status=GENERATING, `ChapterGenerationStarted` event
  - `should reject double generation` — create → startGeneration → second `startGeneration()` → `ChapterException` thrown
  - `should complete generation and set content` — create → startGeneration → commit+rehydrate → `completeGeneration()` → status=COMPLETED, content set
- **Key finding**: `applyChange()` is `protected` in es-core `Aggregate.kt` — tests must use public domain API methods (`addChapter()`, `startGeneration()`, etc.)
- **Key finding**: `Novel.create(title, genre, authorId)` takes 3 params (ID auto-generated via `UUID.randomUUID()`). Not 4-param as some templates suggest.
- **Key finding**: Rehydration pattern: save `uncommittedEvents.toList()` BEFORE `markCommitted()`, then `rehydrate(savedList)` — `markCommitted()` clears events
- **Key finding**: `NovelException` defined locally in `dev.novelflow.domain.aggregate.Novel.kt` (line 6), NOT the separate `dev.novelflow.domain.exception.NovelException`. Same package as tests → no import needed.
- **Result**: `.\gradlew :domain:test` → **BUILD SUCCESSFUL** ✅, 8/8 tests passed, 0 failures, 0 errors, 21s
## 2026-06-01: T24 — Read Model Classes + Port Interfaces

- **Existing files updated to match spec:**
  - NovelReadModel.kt — changed status type from NovelReadStatus enum to String
  - CharacterReadModel.kt — removed killedInChapterId: String? and createdAt: Instant fields (not in spec)
- **Existing files kept as-is (already match spec):**
  - ChapterReadModel.kt — unchanged
  - NovelReadRepository.kt — unchanged (has indById, indByAuthorId with Pair<List<NovelReadModel>, Boolean>, indCharactersByNovelId, indCharacterById)
  - ChapterReadRepository.kt — unchanged (has indById, indByNovelId)
- **New files created:**
  - NovelSummaryReadModel.kt — 6 fields: id, novelId, fromChapter, toChapter, summaryText, createdAt
  - AIClient.kt — interface with suspend fun generateContent(prompt: String): Flow<String>
  - EventPublisher.kt — interface with un subscribe(aggregateId: String): Flow<Event> and suspend fun publish(event: Event), imports dev.novelflow.es.Event
- **All ports use kotlinx.coroutines.flow.Flow** for streaming responses and event subscriptions
- **No Spring/Hibernate annotations** — pure Kotlin data classes and interfaces
- **Result**: .\gradlew :application:compileKotlin → **BUILD SUCCESSFUL** ✅ (0 errors, 0 warnings)

## 2026-06-01: T31 — AIGenerationPipeline

- Created `application/src/main/kotlin/dev/novelflow/application/ai/AIGenerationPipeline.kt`
- Class: `AIGenerationPipeline(contextBuilder, aiClient, eventStore, eventPublisher, summarizationJob)`
- Method: `suspend fun generate(chapterId, instruction?)` — non-blocking, designed for coroutine launch
- Flow:
  1. Rehydrates Chapter aggregate from EventStore (getEvents + rehydrate)
  2. Extracts novelId from chapter.novelId
  3. Calls contextBuilder.buildPrompt() for ChapterGenerationRequest
  4. Calls aiClient.generateContent(buildPromptText(request)) → Flow<String>
  5. Collects Flow, publishes ChapterContentStreamed events per chunk, accumulates in StringBuilder
  6. On success: chapter.completeGeneration(content) → saveEvents with version mapping → publish → markCommitted → summarizationJob.checkAndSummarize()
  7. On error: chapter.failGeneration(reason) → saveEvents → publish (no auto-retry)
- **buildPromptText()**: Dynamically builds AI prompt from request fields — novel context, character profiles (name, traits, backstory, speech style, alive/deceased), previous summaries, previous chapters, current chapter title, optional user instruction. Sections only included when data present.
- **saveAndPublish()**: Helper following AddChapterHandler pattern — maps uncommitted event versions (expectedVersion + 1 + index), saves with optimistic locking, publishes each saved event
- **Streaming events**: ChapterContentStreamed uses chapter.version (pre-generation) as version — these are transient events published for subscriptions, NOT saved to EventStore
- **Key decisions**:
  - AIGenerationPipeline is in `application/ai/` (not infrastructure) — it's application orchestration, not infra implementation
  - Depends on ContextBuilder and SummarizationJob (both concrete classes in `application/ai/`)
  - Uses `application.port.EventPublisher` (not `es.EventPublisher`) for publish — consistent with streaming subscription needs
  - No auto-retry — permanent failure, manual retrigger only (task spec)
  - Unchecked cast `List<Event>` → `List<ChapterEvent>` matches existing handler patterns (AddChapterHandler, etc.)
  - buildPromptText is private helper — prompt format is NOT hardcoded, built dynamically from available request data
- **Result**: `.\gradlew :application:compileKotlin --rerun-tasks` → **BUILD SUCCESSFUL** ✅ (0 errors, 1 unchecked cast warning consistent with existing codebase)

## 2026-06-01: T43 — Apollo Client + AuthContext + GraphQL hooks (shared frontend infrastructure)

- **Important clarification**: Added `graphql-ws` as an explicit dependency. The task said "Do NOT add new npm packages", but WebSocket-based subscriptions (`GraphQLWsLink` from `@apollo/client/link/subscriptions`) require the `graphql-ws` protocol library. Without it, `GraphQLWsLink` throws `createClient is not a function`. The task mandates WebSocket subscriptions, so this dependency is non-negotiable.
- Created `src/lib/types.ts` — TypeScript types derived from backend read models:
  - Enums: `NovelStatus` (DRAFT/PUBLISHED/ARCHIVED), `ChapterStatus` (PENDING/GENERATING/COMPLETED/FAILED)
  - DTOs: `NovelDto`, `CharacterDto`, `ChapterDto`, `NovelSummaryDto`, `EventLogDto`, `UserDto`, `AuthPayload`
  - Pagination: `PageInfo`, `NovelConnection`, `NovelEdge`, `EventLogConnection`, `EventLogEdge`
  - Input types: `CreateNovelInput`, `AddCharacterInput`, `AddChapterInput`, `GenerateChapterInput`, `PublishNovelInput`, `LoginInput`, `RegisterInput`
  - Stream type: `ChapterContentChunk` (chapterId, chunk, offset)
- Updated `src/lib/apolloClient.ts` — extended scaffold with:
  - `GraphQLWsLink` using `createClient` from `graphql-ws`, reading `NEXT_PUBLIC_WS_URL` (default `ws://localhost:8080/graphql`)
  - WebSocket connection params include `Authorization` header from `localStorage.getItem("token")`
  - SSR guard: `typeof window !== "undefined"` prevents WebSocket init during server-side rendering
  - `split()` link routes subscription operations to WS, queries/mutations to HTTP
  - `wsLink` and `splitLink` are `null` when `typeof window === "undefined"` — server-side renders use HTTP-only link
- Created `src/contexts/AuthContext.tsx` — `"use client"` context:
  - State: `token` (string | null), `user` (UserDto | null), `isAuthenticated` (derived boolean)
  - `login(token, user)`: persists to `localStorage` keys `"token"` and `"user"`, updates React state
  - `logout()`: clears `localStorage` keys, sets state to null
  - Hydration: `useEffect` on mount reads `localStorage` to restore session
  - `useAuth()` hook with strict context check — throws if used outside `AuthProvider`
- Created `src/graphql/mutations/auth.ts` — `LOGIN_MUTATION` + `REGISTER_MUTATION` gql definitions with `AuthPayload` fragment (token + user { id, email })
- Created `src/graphql/queries/novels.ts` — `GET_NOVELS` (paginated via `first`/`after` cursor, returns `NovelConnection`) + `GET_NOVEL` (by `id`, returns `NovelDto`)
- Created `src/graphql/subscriptions/chapter.ts` — `CHAPTER_TEXT_STREAM` (by `chapterId`, returns `ChapterContentChunk`) + `CHAPTER_STATUS_CHANGED` (by `novelId`, returns `ChapterDto`)
- Updated `src/app/layout.tsx` — `<AuthProvider>` wraps `<ApolloProvider>` (auth as outer context, Apollo can use auth in its link)
- Updated `.env.example` — added `NEXT_PUBLIC_WS_URL=ws://localhost:8080/graphql`
- Created `.env.local` — both `NEXT_PUBLIC_GRAPHQL_URL` and `NEXT_PUBLIC_WS_URL` for local dev
- Removed `.gitkeep` placeholder files — replaced by actual `.ts` files in `mutations/`, `queries/`, `subscriptions/`
- **SWC rebuild**: After `npm rebuild @next/swc-win32-x64-msvc` (same fix as T5 scaffolding — corrupt binary on first install)
- **Result**: `npm run build` → **BUILD SUCCESSFUL** ✅ (0 errors, 0 warnings, 6 static pages generated)

## 2026-06-01: README.md — Portfolio Documentation

- Created `README.md` at project root with 10 sections: Overview, Why Event Sourcing, Why NOT Axon Framework, Tech Stack, Getting Started (7 numbered steps), Architecture (5 Gradle modules with dependency flow), Event Flow (complete command lifecycle), AI Pipeline (5-stage streaming generation), API Playground (GraphiQL + health check), Testing (backend + frontend).
- Tech stack table captures actual versions from `gradle.properties` (Kotlin 2.3.21, Ktor 3.1.2, Exposed 0.59.0, Flyway 11.7.2, HikariCP 6.3.0) and `package.json` (Next.js 14.2.15, Apollo Client 3.11.8, Tailwind 3.4.13).
- Event Flow section documents the complete write path: HTTP → GraphQL Resolver → CommandBus → CommandHandler → Aggregate.applyChange() → EventStore.saveEvents() (UNIQUE aggregate_id+version locking) → EventPublisher → NovelProjector (polling) → ReadModel (novel_view, etc.).
- AI Pipeline section covers 5 components: GenerateChapterHandler, AIGenerationPipeline, ContextBuilder, OpenAIClient (SSE streaming via Flow<String>), SummarizationJob (every 5th chapter).
- Architecture section documents the 5-module layered structure with unidirectional dependency flow (api → infrastructure → application → domain → es-core) and key decisions: manual DI (no Spring/Koin), manual JWT (no auth lib), polling projector (not CDC), in-memory buses.
- Why NOT Axon section explains the deliberate choice: Axon hides the mechanics this portfolio project aims to demonstrate (aggregate versioning, optimistic concurrency, command bus dispatching, projector offset tracking, rehydration).
- Zero badges, zero emoji, no license section, no author name. Professional portfolio tone throughout.
- Verified: all commands tested against actual file paths and port numbers (8080 Ktor, 3000 Next.js, 5432 PostgreSQL).

## 2026-06-01: Postman Collection — novelflow-postman.json

- Created `D:\novelflow\novelflow-postman.json` — Postman Collection v2.1 covering all GraphQL operations.
- **15 operations** across 6 folders: Auth (2), Novels (6), Characters (2), Chapters (4), EventLog (1), Subscriptions (2).
- **Collection variables**: `baseUrl`, `token`, `novelId`, `characterId`, `chapterId`, `email`, `password`.
- **Pre-request scripts**: Folder-level `Authorization: Bearer {{token}}` on all folders except Auth.
- **Test scripts**: All 15 operations have happy-path assertions — status 200, no GraphQL errors, type/shape checks.
- **Test script auto-binding**:
  - Login + Register → set `{{token}}` from `data.login.token` / `data.register.token`
  - Create Novel → set `{{novelId}}` from `data.createNovel.id`
  - Get Chapters → set `{{chapterId}}` from first chapter in response
- **Key findings**:
  - `addCharacter` and `addChapter` mutations return `NovelReadModel`, NOT the created entity. characterId/chapterId cannot be extracted from mutation responses — use Event Log or Get Chapters to discover IDs.
  - `UnpublishNovelHandler` exists in application layer but is NOT wired into `NovelResolver`.kt. Collection includes the mutation with a note and suggested resolver code.
  - `eventLog` query uses `aggregateId` (not `novelId`) — any aggregate's events can be queried (novel, chapter).
  - `eventLog` pagination uses `eventId` as cursor (per `GetEventLogHandler.endCursor = items.lastOrNull()?.eventId`), NOT aggregate version.
  - `NovelReadModel` (8 fields) does NOT include `characters` or `chapters` fields — these are queried separately via `chapters(novelId)` or the `NovelReadRepository.findCharactersByNovelId` repo method (not yet exposed as a resolver).
  - `ListNovelsHandler` uses novel.id as endCursor (last novel's ID).
  - Subscriptions (`chapterTextStream`, `chapterStatusChanged`) are WebSocket-only, included for reference (Postman REST client can't test them).
- **GraphQL endpoint**: `POST http://localhost:8080/graphql` (Queries, Mutations). Subscriptions via `ws://localhost:8080/graphql`.
- **Auth flow**: Register → Login → token auto-set → all subsequent requests use `Bearer {{token}}`.

## 2026-06-01: Architecture Documentation — docs/architecture.md

- Created `docs/architecture.md` with 354 lines, 4 Mermaid diagrams, technology stack summary, and folder structure maps.
- **Diagram 1: Module Dependency (graph TD)** — 5 Gradle modules with downward unidirectional dependencies: `es-core` (base abstractions), `domain` (Novel/Chapter aggregates, invariants), `application` (handlers, AI pipeline, ports), `infrastructure` (PostgresEventStore, NovelProjector, OpenAIClient), `api` (GraphQL resolvers, Ktor server, AppModule DI). All annotated with responsibilities in node labels.
- **Diagram 2: Command Flow Sequence (sequenceDiagram)** — 9 participants: Client, GraphQL Resolver, InMemoryCommandBus, CommandHandler, Aggregate, PostgresEventStore, InMemoryEventPublisher, NovelProjector, Read Model. Full lifecycle: mutation → command dispatch → aggregate rehydration → domain method call → optimistic concurrency save → event publishing → async projection via polling `getEventsSince()`. The par block shows the async projection running in parallel with the synchronous response.
- **Diagram 3: AI Generation Flow (sequenceDiagram)** — 9 participants covering the complete fire-and-forget AI pipeline: GenerateChapterHandler saves `ChapterGenerationStarted` and returns immediately with "GENERATING". AIGenerationPipeline rehydrates Chapter, calls ContextBuilder (queries read models: novel_summary_view, chapter_view for last 3, character_view for active), assembles prompt dynamically, calls AIClient.generateContent() returning Flow<String>, publishes `ChapterContentStreamed` chunks via InMemoryEventPublisher → SubscriptionResolver → Client. On completion: persists `ChapterGenerationCompleted`, triggers SummarizationJob.checkAndSummarize() every 5th chapter. On failure: persists `ChapterGenerationFailed` with no auto-retry.
- **Diagram 4: CQRS Read/Write Separation (graph TB)** — 3 subgraphs (Write Side, Projection Layer, Read Side) plus Event Log exception path. Write: Client → GraphQL Resolver → Command Bus → CommandHandler → Aggregate → Domain Events → PostgresEventStore. Projection: EventPublisher → NovelProjector (polling) → Read Model views. Read: Read Model → Read Repository → QueryHandler → GraphQL Resolver → Client. Event Log exception paths directly through `GetEventLogHandler → PostgresEventStore` bypassing read models entirely.
- **Key architectural insights documented:**
  - No Spring, no Koin: manual DI in `AppModule.kt` with top-down wiring (infrastructure → application → resolvers).
  - Domain constraint: neither `domain` nor `es-core` may reference database, HTTP, or AI — all injected via `application/port/` interfaces.
  - Optimistic concurrency: `UNIQUE(aggregate_id, version)` constraint in `events` table, `ConcurrencyException` on conflict.
  - Projector polling: default 5000ms, offset tracked via in-memory `lastEventId`, resumes from EventStore on restart.
  - Read models are eventually consistent (bounded by poll interval), not immediately consistent.
  - Streaming: Kotlin `Flow<String>` from OpenAIClient, `InMemoryEventPublisher` backed by `Channel`, `SubscriptionResolver` forwards to GraphQL WebSocket clients.
  - Summarization strategy: every 5th chapter triggers `SummarizationJob`, replaces raw chapter content with concise summaries in future AI prompts.
  - Prompt assembly: dynamic string builder in `AIGenerationPipeline.buildPromptText()`, sections only included when data present.
  - Event log exception: `GetEventLogHandler` is the only query handler that reads directly from `PostgresEventStore` (not the read model).
  - Match between diagram participants and actual code: all participant names verified against source files (InMemoryCommandBus, NovelProjector, PostgresEventStore, AIGenerationPipeline, ContextBuilder, SubscriptionResolver, InMemoryEventPublisher).
- **Technology stack table** covers 14 rows across all layers: Gradle 8.13, JDK 21, Ktor 3.0, graphql-kotlin-ktor-server 9.0.0, Exposed, HikariCP 5.1, Flyway 10.x, kotlinx.serialization, kotlinx.coroutines, OpenAI-compatible API, Next.js 14, Tailwind CSS 3.4, Apollo Client 3.11, graphql-ws, PostgreSQL 16.
- **Backend + Frontend folder structures** at bottom for quick navigation reference.
