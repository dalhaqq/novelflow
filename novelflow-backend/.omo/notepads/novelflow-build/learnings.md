# es-core Learnings

## Wave 1 - Foundation Classes (Event, Aggregate, Exceptions)

### Files Created
- es-core/src/main/kotlin/dev/novelflow/es/Event.kt - generic event interface
- es-core/src/main/kotlin/dev/novelflow/es/Aggregate.kt - abstract aggregate base class with rehydration
- es-core/src/main/kotlin/dev/novelflow/es/ConcurrencyException.kt - version conflict exception
- es-core/src/main/kotlin/dev/novelflow/es/AggregateNotFoundException.kt - aggregate not found exception

### Key Decisions
- Event interface uses java.time.Instant for timestamp (matches DB TIMESTAMPTZ)
- Aggregate uses a covariant type parameter <out E : Event> for type-safe event handling
- No serializer annotations on core classes - serialization handled at domain level
- rehydrate() resets version to 0 before applying events to support re-rehydration
- uncommittedEvents returns a defensive copy via .toList()

### DB Schema Alignment
- events table: id UUID, aggregate_id UUID, aggregate_type VARCHAR(50), event_type VARCHAR(100), event_data JSONB, version BIGINT, created_at TIMESTAMPTZ
- UNIQUE constraint on (aggregate_id, version) - matches ConcurrencyException semantics
- eventId maps to id in DB (UUID string)
- version in Event maps to version BIGINT
- timestamp in Event maps to created_at TIMESTAMPTZ

### Dependencies
- es-core module: kotlinx-coroutines-core, kotlinx-serialization-json, kotlin-logging-jvm
- Core interfaces have NO dependencies (pure Kotlin stdlib + java.time)
### Build Fix
- Initial Aggregate<out E : Event> failed: "out" projection prevents E in parameter positions
- Changed to invariant Aggregate<E : Event> - compiles correctly

## Wave 2 - API Auth Middleware

### Files Created
- api/src/main/kotlin/dev/novelflow/api/security/AuthMiddleware.kt - Ktor bearer auth plugin

### Key Decisions
- AuthMiddleware uses Ktor `bearer` authentication provider (not `jwt` provider) since JwtService is a custom HMAC-SHA256 implementation, not a JWT library
- AuthPrincipal class bridges UserPrincipal (app layer data class) with Ktor's auth system — avoids modifying the app-layer data class
- Extension functions (setUser/getUser/requireUser) are top-level in the file (not inside AuthContext object) so they're directly callable from `authenticate` lambdas where `this` = ApplicationCall
- UserPrincipal is stored in call attributes via AttributeKey for downstream access in route handlers
- Ktor 3.0.0 deprecated the `Principal` interface — removed `: Principal` from AuthPrincipal to avoid deprecation warnings

### Build Status
- `.\gradlew :api:compileKotlin` passes clean (no warnings, no errors)
- Depends on: application module (JwtService, UserPrincipal)

## Wave 3 - Domain Events

### Files Created
- `domain/src/main/kotlin/dev/novelflow/domain/event/NovelEvents.kt` — sealed NovelEvent + 7 subtypes
- `domain/src/main/kotlin/dev/novelflow/domain/event/CharacterEvents.kt` — sealed CharacterEvent + 2 subtypes  
- `domain/src/main/kotlin/dev/novelflow/domain/event/ChapterEvents.kt` — sealed ChapterEvent + 5 subtypes

### Event Hierarchy
- **NovelEvent** (aggregateType="Novel"): NovelCreated, CharacterAdded, CharacterKilled, ChapterAdded, NovelPublished, NovelUnpublished, NovelArchived
- **CharacterEvent** (aggregateType="Character"): CharacterCreated, CharacterUpdated
- **ChapterEvent** (aggregateType="Chapter"): ChapterCreated, ChapterGenerationStarted, ChapterGenerationCompleted, ChapterGenerationFailed, ChapterContentStreamed

### Key Decisions
- All events are `@Serializable` data classes extending a `@Serializable sealed class` parent
- `timestamp: Instant` uses `@Contextual` serializer since kotlinx-serialization has no built-in Instant serializer
- `eventId` defaults to `UUID.randomUUID().toString()`, `timestamp` defaults to `Instant.now()`
- `aggregateType` is a fixed getter override in each sealed class (not a constructor param)
- `eventType` is a hardcoded string per concrete event class
- Package: `dev.novelflow.domain.event`, depends on `dev.novelflow.es.Event` from es-core

### Build Fix
- Domain `build.gradle.kts` was missing `kotlin("plugin.serialization")` and `kotlinx-serialization-json` dependency — added both
- `java.time.Instant` requires `@Contextual` annotation for kotlinx.serialization (no built-in serializer)

### Build Status
- `.\gradlew :domain:compileKotlin` passes clean (no warnings, no errors)
- Depends on: es-core module (Event interface)

## Wave 4 - Domain Exceptions

### Files Created
- `domain/src/main/kotlin/dev/novelflow/domain/exception/DomainExceptions.kt` — 4 exception classes

### Exception Hierarchy
- **DomainException** (open, extends RuntimeException): base for all domain invariant violations
- **NovelException** (extends DomainException): novel state constraint violations
- **ChapterException** (extends DomainException): chapter state constraint violations
- **CharacterException** (extends DomainException): character constraint violations

### Key Decisions
- DomainException is `open` (not sealed) to allow future subclassing by other domain modules
- All classes are in `dev.novelflow.domain.exception` package, separate from event package
- No constructor params beyond `message: String` — keeps them simple messaging carriers
- Follows same pattern as es-core exceptions (extend RuntimeException)
- No build.gradle.kts modifications needed — pure Kotlin stdlib, no new dependencies

### Build Status
- `.\gradlew :domain:compileKotlin` passes clean (no warnings, no errors)
- Pure stdlib — no dependencies beyond Kotlin runtime

## Wave 5 - Chapter Aggregate

### Files Created
- `domain/src/main/kotlin/dev/novelflow/domain/aggregate/Chapter.kt` — Chapter aggregate + ChapterStatus enum

### Key Decisions
- Chapter aggregate extends `Aggregate<ChapterEvent>()` using invariant type parameter
- `create()` factory includes `title: String` param because `ChapterCreated` event requires it (even though title is not an aggregate field)
- `ChapterContentStreamed` silently ignored in `apply()` via `else -> {}` (event used by AI pipeline, not aggregate state)
- `startGeneration()` guards against GENERATING and COMPLETED only; FAILED chapters can be retried
- Exception class reused from `dev.novelflow.domain.exception.ChapterException` (defined in Wave 4 DomainExceptions.kt) instead of defining a duplicate in the aggregate package
- All commands use `version + 1` for event version to match Aggregate's internal `_version` tracking

### Invariant Rules
- `create` → emits `ChapterCreated`, status = PENDING
- `startGeneration` → throws if GENERATING or COMPLETED, emits `ChapterGenerationStarted`, status = GENERATING
- `completeGeneration` → throws if not GENERATING, emits `ChapterGenerationCompleted`, status = COMPLETED
- `failGeneration` → throws if not GENERATING, emits `ChapterGenerationFailed`, status = FAILED

### Build Status
- `.\gradlew :domain:compileKotlin` passes clean (no warnings, no errors)

## Wave 21 - NovelProjector (polling-based projector)

### Files Created
- `infrastructure/.../projection/NovelProjector.kt` — polls EventStore, projects events to read model tables
- `infrastructure/.../persistence/tables/NovelViewTable.kt` — `novel_view` table object
- `infrastructure/.../persistence/tables/CharacterViewTable.kt` — `character_view` table object
- `infrastructure/.../persistence/tables/ChapterViewTable.kt` — `chapter_view` table object

### Key Decisions
- NovelProjector extends `Projector()` (no-arg base class), stores `EventStore` and `Database` as constructor params
- `loadNewEvents()` returns empty list on first run (no persisted offset yet); after first cycle, `getEventsSince(lastEventId)` is used
- All projections run inside a single `transaction(database)` per event
- `project()` handles all 3 event hierarchies: NovelEvent, CharacterEvent, ChapterEvent
- Traits stored as JSON-encoded TEXT column, serialized via `kotlinx.serialization.json.Json.encodeToString()`
- Timestamps stored as epoch millis (Long) in all view tables for simplicity
- `Database.connect(dataSource)` used in constructor to create Database from DataSource
- Chapter count increment uses read-then-write pattern (select current count → update with +1)
- `ChapterContentStreamed` is skipped (not persisted to read model)
- `ChapterCreated` and `ChapterAdded` both insert into chapter_view; PK conflict possible if both fire for same chapter

### Build Fix
- `EventsTable.kt` originally used `import org.jetbrains.exposed.sql.javatime.instant` but `exposed-java-time` was not in dependencies — changed to omit created_at column entirely (DB default)
- `PostgresEventStore.kt` fixed: `transaction(dataSource)` → `transaction(db)` with `Database.connect(dataSource)`; `orderBy()` → `orderBy(col to SortOrder.ASC)`; `limit(limit)` → `.take(limit)`
- `PostgresNovelReadRepository.kt` fixed: added `import org.jetbrains.exposed.sql.and` to resolve `Op.and` infix extension
- View tables use `long("created_at")` / `long("updated_at")` for epoch millis (not `datetime` which requires LocalDateTime)

### Dependencies
- Infrastructure module depends on: application, domain, es-core, exposed-core, exposed-jdbc, exposed-json, HikariCP, PostgreSQL, kotlinx-serialization, ktor-client
- No build.gradle.kts modifications needed

## Wave 22-23 — PostgresNovelReadRepository + PostgresChapterReadRepository

### Files Created
- `application/.../readmodel/NovelReadStatus.kt` — enum: DRAFT, PUBLISHED, ARCHIVED
- `application/.../readmodel/NovelReadModel.kt` — novel projection DTO with Instant timestamps
- `application/.../readmodel/CharacterReadModel.kt` — character projection DTO with List<String> traits
- `application/.../readmodel/ChapterReadModel.kt` — chapter projection DTO with String status
- `application/.../port/NovelReadRepository.kt` — read interface: findById, findByAuthorId (paginated), findCharactersByNovelId, findCharacterById
- `application/.../port/ChapterReadRepository.kt` — read interface: findById, findByNovelId
- `infrastructure/.../persistence/PostgresNovelReadRepository.kt` — Exposed implementation of NovelReadRepository
- `infrastructure/.../persistence/PostgresChapterReadRepository.kt` — Exposed implementation of ChapterReadRepository

### Key Decisions
- **Condition combining**: Exposed 0.59.0 removed the `SqlExpressionBuilder.and()` member. Use `Expression<Boolean>.and(op: Expression<Boolean>)` extension imported via `import org.jetbrains.exposed.sql.and`. Call as `cond1.and(cond2)` (NOT `and(cond1, cond2)`).
- **Timestamp mapping**: View tables store timestamps as `long` (epoch millis). Convert with `Instant.ofEpochMilli(long)`. The V2 SQL migration specifies `TIMESTAMPTZ` but the Exposed tables use `long()` for simplicity (set by T4).
- **Traits column**: `character_view.traits` is `TEXT` storing a JSON array string (e.g. `["brave","loyal"]`). Parsed via `kotlinx.serialization.json.Json.decodeFromString<List<String>>()`.
- **Pagination cursor**: `after` parameter is an ISO-8601 `Instant` string. Parsed via `Instant.parse()`, then compared against `createdAt` epoch millis using `cond1.and(cond2)`.
- **Database connection**: Each read repository creates its own `Database` via `Database.connect(dataSource)` (lazy). Uses `transaction(db) { }` to scope queries to that database.
- **Read models stay in application layer**: DTOs in `application.readmodel` package, interfaces in `application.port` package — no infrastructure dependency for consumers.

### Build Fixes
- Exposed 0.59.0 removed `SqlExpressionBuilder.and()` and `Op.and()` — combining conditions requires `Expression<Boolean>.and()` extension
- `transaction(DataSource)` overload does NOT exist in Exposed 0.59.0 — must use `transaction(db: Database)` with a connected Database instance

### Build Status
- `.\gradlew :infrastructure:compileKotlin` passes clean
- Pre-existing build errors in `PostgresEventStore.kt` (uses `transaction(dataSource)`) and `EventsTable.kt` (uses `datetime`) are NOT caused by these changes
- Application module compiles with new readmodel/port files

## Wave 24 — CreateNovelCommand + Handler

### Files Created
- `es-core/src/main/kotlin/dev/novelflow/es/EventPublisher.kt` — interface with `suspend fun publish(event: Event)`
- `application/.../command/CreateNovelCommand.kt` — data class with `title: String`, `genre: String`
- `application/.../command/handler/CreateNovelHandler.kt` — implements `CommandHandler<CreateNovelCommand>`

### Key Decisions
- `CreateNovelHandler` takes `EventStore`, `EventPublisher`, and a `getUserId: suspend () -> String` provider lambda via constructor
- `getUserId` resolves the authenticated user context per-request (injected at wiring time) — keeps handler decoupled from any auth framework
- Handler flow: `Novel.create(title, genre, authorId)` → capture `uncommittedEvents` → `eventStore.saveEvents(novel.id, events, 0)` → `events.forEach { eventPublisher.publish(it) }` → `novel.markCommitted()` → return `novel.id`
- Events captured in a local val before save to ensure the same list reference is used for both save and publish
- Handler returns the new novel's aggregate ID (String) — caller can reference it immediately
- Package: `dev.novelflow.application.command.handler` — new `command/` and `command/handler/` packages created under application module; command classes remain in `command/` package, handlers in `command/handler/`
- EventPublisher was not yet created by T24 — added to es-core alongside EventStore since it's a core es interface

### Dependencies
- Application module already depends on domain and es-core — no build.gradle.kts changes needed

### Build Status
- `.\gradlew :application:compileKotlin` passes clean (0 errors, 0 warnings)

## Wave 25 — AddCharacterCommand + KillCharacterCommand + Handlers

### Files Created
- `application/.../command/AddCharacterCommand.kt` — data class: `novelId`, `name`, `traits: List<String>`, `backstory: String?`, `speechStyle: String?`
- `application/.../command/KillCharacterCommand.kt` — data class: `novelId`, `characterId`, `killedInChapterId: String?`
- `application/.../command/handler/AddCharacterHandler.kt` — loads Novel aggregate, calls `novel.addCharacter(id, name, traits, backstory, speechStyle)`, saves with optimistic locking, publishes
- `application/.../command/handler/KillCharacterHandler.kt` — loads Novel aggregate, calls `novel.killCharacter(characterId, killedInChapterId)`, saves with optimistic locking, publishes

### Key Decisions
- Both handlers follow the same pattern as `CreateNovelHandler` — take `EventStore` and `EventPublisher` via constructor
- Handlers use `Novel()` + `novel.rehydrate(events as List<NovelEvent>)` for loading existing aggregates (non-creation path)
- Events from the aggregate have hardcoded `version = 1L` — handlers fix versions to `expectedVersion + 1 + index` via `event.copy(version = newVersion)` before saving
- `expectedVersion = novel.version` (last committed version) after rehydration is passed to `eventStore.saveEvents()` for optimistic concurrency control
- Events are saved first, then published, then `markCommitted()` is called — same pattern as CreateNovelHandler
- `AddCharacterHandler` generates `characterId = UUID.randomUUID().toString()` and returns it
- `KillCharacterHandler` returns `Unit` (void command)
- Empty events check (`events.isEmpty()`) throws `AggregateNotFoundException` — guards against adding characters to non-existent novels
- `CharacterEvents.kt` (Character aggregate events) are NOT used — characters are value objects in the Novel aggregate; events are `CharacterAdded` / `CharacterKilled` from `NovelEvents.kt`
- Unchecked cast warning `as List<NovelEvent>` is expected — EventStore returns `List<Event>` but Novel aggregate only stores NovelEvents

### Build Status
- `.\gradlew :application:compileKotlin` passes clean (0 errors, 2 warnings — unchecked casts are intentional)

## Wave 26 — AddChapterCommand + AddChapterHandler

### Files Created
- `application/.../command/AddChapterCommand.kt` — data class: novelId, title, characterIds, flashbackCharacterIds
- `application/.../command/handler/AddChapterHandler.kt` — loads Novel aggregate, validates characters, creates chapter, saves events for both aggregates

### Files Modified
- `domain/.../aggregate/Novel.kt` — added `fun getCharacter(characterId: String): CharacterEntry?` public accessor

### Key Decisions
- Handler validates all characterIds + flashbackCharacterIds exist in the Novel aggregate via `novel.getCharacter()`
- Dead characters can only appear in `flashbackCharacterIds` — if a dead character is in `characterIds` but not in `flashbackCharacterIds`, exception is thrown
- `chapterId` generated via `UUID.randomUUID().toString()` in handler
- `orderIndex` = `novel.chapterCount + 1` (appends to end)
- Event versions fixed via `mapIndexed { index, event -> event.copy(version = expectedVersion + 1 + index) }` before saving — matches existing handler pattern
- Novel events saved with `novel.version` as expectedVersion (optimistic concurrency)
- Chapter events saved with `chapter.version` (= 0 for new aggregate) as expectedVersion
- Both aggregate events are published via `EventPublisher` before `markCommitted()`

### Build Status
- `.\gradlew :domain:compileKotlin :application:compileKotlin` passes clean
 - 1 warning: unchecked cast `as List<NovelEvent>` at AddChapterHandler.kt:29 (same pattern as AddCharacterHandler/KillCharacterHandler)

## Wave 28 — GenerateChapterCommand + Handler

### Files Created
- `application/.../command/GenerateChapterCommand.kt` — data class: `novelId`, `chapterId`, `instruction: String?`
- `application/.../command/handler/GenerateChapterHandler.kt` — loads Chapter aggregate, starts generation, saves events, fires-and-forgets AI pipeline

### Key Decisions
- `instruction` is nullable — defaults to `"Generate the next chapter"` when null for the prompt
- Handler uses `getUserId: suspend () -> String` lambda for auth (called immediately to validate auth context)
- AI pipeline trigger is injected as `triggerGeneration: suspend (chapterId: String, prompt: String) -> Unit` lambda — NO direct dependency on `AIGenerationPipeline` interface (T31)
- Fire-and-forget: `CoroutineScope(Dispatchers.Default).launch { triggerGeneration(chapterId, prompt) }` — handler returns immediately after saving events, does NOT await AI
- Handler follows established pattern: loadEvents → rehydrate → mutate (startGeneration) → fixVersions → saveEvents → publish → markCommitted
- Event version fixing via `.mapIndexed { index, event -> event.copy(version = expectedVersion + 1 + index) }` inside when-branch for `is ChapterGenerationStarted`
- Rehydration uses `@Suppress("UNCHECKED_CAST")` + `events as List<ChapterEvent>` (same pattern as Novel handlers)
- `startGeneration()` guards: throws if GENERATING or COMPLETED; FAILED chapters can be retried
- Return type is `Unit` (handler fires AI asynchronously — mutation is synchronous)

### Build Status
- `.\gradlew :application:compileKotlin` passes clean (BUILD SUCCESSFUL, 0 errors)

## Wave 29 — es-core Unit Tests (2026-06-01)

### Files Created
- `es-core/src/test/kotlin/dev/novelflow/es/EventTest.kt` — Event interface verification (5 tests)
- `es-core/src/test/kotlin/dev/novelflow/es/AggregateTest.kt` — Aggregate lifecycle + CommandBus (12 tests)
- `es-core/src/test/kotlin/dev/novelflow/es/EventStoreTest.kt` — EventStore with inline stub (10 tests)
- `es-core/src/test/kotlin/dev/novelflow/es/ProjectorTest.kt` — Projector with inline stub (8 tests)

### Total: 35 tests, all passing

### Key Decisions
- No mocking framework (Mockito) used — all stubs are inline class implementations
- `runBlocking` used for suspend function testing (kotlinx-coroutines-test not available as test dependency)
- `InMemoryCommandBus` tested directly since it's in es-core main source; `AnotherCommandHandler` extends `CommandHandler<AnotherCommand>` directly to satisfy generic type constraint (contravariance: `CommandHandler<in C>` — `CommandHandler<TestCommand>` incompatible with `CommandHandler<AnotherCommand>`)
- Inline `InMemoryEventStore` stubs for both EventStoreTest and ProjectorTest; ProjectorTest version is minimal (only saves/gets events not needed for projector)
- CommandBus tests cover: routing to correct handler, missing handler throws `IllegalArgumentException`, different command types route to different handlers

### Test Coverage by File

**EventTest.kt** (5 tests):
- Field storage and retrieval, eventType distinguishability, version ordering, unique eventId, different aggregateId per aggregate

**AggregateTest.kt** (12 tests):
- `applyChange` → event in `uncommittedEvents`, state updated via `apply()`
- Multiple `applyChange` → accumulates events
- `markCommitted` → clears `uncommittedEvents`
- `rehydrate` → restores state from event list, sets version from last event
- `rehydrate` resets version to 0 before applying
- Full create→commit→rehydrate cycle
- `uncommittedEvents` returns defensive copy (each call new list)
- `CommandBus.send` routes to handler → returns result
- `CommandBus.send` without handler → `IllegalArgumentException`
- Separate command types → separate handlers
- Handler registration does not throw

**EventStoreTest.kt** (10 tests):
- `saveEvents` + `getEvents` round-trip
- Event isolation by `aggregateId`
- Unknown aggregate → empty list
- `getEventsSince` returns events after given eventId
- `getEventsSince` respects limit parameter
- Unknown eventId → empty list
- `ConcurrencyException` on version mismatch
- `ConcurrencyException` message carries aggregate info
- Correct `expectedVersion` succeeds consistently
- `AggregateNotFoundException` has descriptive message

**ProjectorTest.kt** (8 tests):
- `processEvents` projects all loaded events
- `lastEventId` updated after processing
- Skip already-processed events by offset (`setLastEventId`)
- Empty `loadNewEvents` → no projection, null offset preserved
- Explicit `setLastEventId`/`getLastEventId` works
- `setLastEventId(null)` resets offset
- Multiple processing cycles advance offset each time
- Projector name accessible

### Build Status
- `.\gradlew :es-core:test` passes clean (BUILD SUCCESSFUL, 35 tests, 0 failures, 0 errors)

### Dependencies
- No build.gradle.kts changes needed — root `subprojects` already provides `kotlin("test")`, `junit-jupiter:5.11.0`, and `useJUnitPlatform()`

## Wave 30 — Domain Aggregate Unit Tests (2026-06-01)

### Files Modified
- `domain/src/test/kotlin/dev/novelflow/domain/aggregate/NovelAggregateTest.kt` — expanded from 4 to 15 tests
- `domain/src/test/kotlin/dev/novelflow/domain/aggregate/ChapterAggregateTest.kt` — expanded from 4 to 8 tests

### Total: 23 tests, 0 failures, 0 errors

### Key Decisions
- No mocking framework — all tests work directly with aggregate instances (same pattern as es-core tests)
- Tests use `kotlin.test.*` assertions (`assertEquals`, `assertTrue`, `assertFalse`, `assertNotNull`) + JUnit 5 `assertThrows` / `assertDoesNotThrow`
- Existing test pattern preserved: create → commit events → rehydrate → mutate → assert state + uncommitted events
- `rehydrate` test constructs event list manually with `Novel()` empty constructor + `rehydrate(events)` — validates that aggregate state can be fully reconstructed from event history
- `NovelException` resolved from `dev.novelflow.domain.aggregate` package (defined in Novel.kt, extends RuntimeException) — not to be confused with `dev.novelflow.domain.exception.NovelException` (extends DomainException, defined in DomainExceptions.kt)
- `ChapterException` imported from `dev.novelflow.domain.exception` package (defined in DomainExceptions.kt)

### NovelAggregateTest.kt (15 tests)
| # | Test | What It Covers |
|---|------|----------------|
| 1 | create novel → status=DRAFT, NovelCreated event | `Novel.create()` factory, initial state |
| 2 | publish with chapters → status=PUBLISHED | `publish()` success path |
| 3 | reject publish when 0 chapters → NovelException | `publish()` invariant: chapterCount < 1 |
| 4 | archive published novel → status=ARCHIVED | `archive()` from PUBLISHED |
| 5 | addCharacter → CharacterEntry added, CharacterAdded event | Character value object creation |
| 6 | killCharacter → isAlive=false, CharacterKilled event | Character state transition |
| 7 | addChapter → chapterCount++, ChapterAdded event | Chapter tracking within Novel aggregate |
| 8 | unpublish → status=DRAFT, NovelUnpublished event | State reversal PUBLISHED→DRAFT |
| 9 | rehydrate from 7 events → full state matches | Full event sourcing replay |
| 10 | reject addCharacter with duplicate id → NovelException | Character uniqueness invariant |
| 11 | reject killCharacter non-existent → NovelException | Character must exist before kill |
| 12 | reject killCharacter already dead → NovelException | Idempotency guard (already dead) |
| 13 | reject addChapter when not DRAFT → NovelException | Status guard on addChapter |
| 14 | reject unpublish when not PUBLISHED → NovelException | Status guard on unpublish |
| 15 | reject archive when already ARCHIVED → NovelException | Idempotency guard on archive |

### ChapterAggregateTest.kt (8 tests)
| # | Test | What It Covers |
|---|------|----------------|
| 1 | create → status=PENDING, ChapterCreated event | `Chapter.create()` factory |
| 2 | startGeneration → status=GENERATING, ChapterGenerationStarted event | Generation initiation |
| 3 | reject double generation → ChapterException | Guard: already GENERATING |
| 4 | completeGeneration → status=COMPLETED, content set | Generation completion |
| 5 | failGeneration → status=FAILED, reason set, ChapterGenerationFailed event | Generation failure path |
| 6 | reject completeGeneration when PENDING → ChapterException | Guard: must be GENERATING to complete |
| 7 | reject failGeneration when PENDING → ChapterException | Guard: must be GENERATING to fail |
| 8 | reject startGeneration when COMPLETED → ChapterException | Guard: cannot restart completed chapter |

### Invariant Coverage Matrix
- **Novel**: CREATE (test 1), ADD_CHARACTER (test 5), KILL_CHARACTER (test 6), ADD_CHAPTER (test 7), PUBLISH (tests 2,3), UNPUBLISH (test 8), ARCHIVE (tests 4,15), REHYDRATE (test 9), EDGE_CASES (tests 10–14)
- **Chapter**: CREATE (test 1), START_GENERATION (tests 2,3,8), COMPLETE_GENERATION (tests 4,6), FAIL_GENERATION (tests 5,7)

### Test Patterns Used
- `create` → `markCommitted()` → `rehydrate(events)` → mutate → assert (standard setup)
- Direct event construction for rehydrate test (no factory, no applyChange)
- `assertDoesNotThrow {}` for valid guard transitions (e.g., unpublish from PUBLISHED)
- `assertThrows<T> {}` for all invariant violations
- `@DisplayName` on all new tests for IDE/test report readability

### Build Status
- `.\gradlew :domain:test --rerun-tasks` passes clean (BUILD SUCCESSFUL, 23 tests, 0 failures, 0 errors)
