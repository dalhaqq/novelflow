# NovelFlow — Full Build Plan

## TL;DR

> **Quick Summary**: Build an AI-assisted novel writing platform with custom Event Sourcing/CQRS (no Axon) in Kotlin/Ktor + PostgreSQL + GraphQL + Next.js as a portfolio project demonstrating deep ES understanding.
> 
> **Deliverables**:
> - Backend: 5 Gradle modules (es-core, domain, application, infrastructure, api) — 50+ Kotlin files
> - Database: 3 Flyway migrations + 8 Exposed table definitions
> - Frontend: Next.js App Router with Apollo Client, auth pages, novel/character/chapter management, streaming generation viewer, event log timeline
> - GraphQL API: 7 mutations, 6 queries, 2 subscriptions
> - JWT auth system: register/login with middleware
> - AI integration: OpenAI-compatible streaming chapter generation + auto-summarization
> - Tests: JUnit 5 for es-core + domain modules
> - Documentation: README, architecture diagram, Postman collection
> 
> **Estimated Effort**: XL (50+ tasks across 10 waves)
> **Parallel Execution**: YES — 10 waves, max 8 concurrent tasks per wave
> **Critical Path**: Gradle scaffold → es-core → domain → PostgresEventStore → command handlers → API resolvers → frontend pages → polish

---

## Context

### Original Request
User provided a 782-line detailed blueprint (`novelflow-blueprint.md`) specifying the complete architecture for a NovelFlow portfolio project: Kotlin + Ktor + PostgreSQL + GraphQL + Event Sourcing/CQRS + Next.js. The blueprint includes database schemas, domain events, invariants, feature flows, class contracts, folder structures, and build order.

### Interview Summary
**Key Discussions**:
- **AI Provider**: OpenAI-compatible API from custom provider, configurable via env vars (`AI_API_KEY`, `AI_API_BASE_URL`, `AI_MODEL_NAME`)
- **Authentication**: Simple JWT auth — register/login GraphQL mutations + frontend auth pages
- **PostgreSQL**: Docker Compose included for reference; user uses preinstalled PostgreSQL, configurable via env vars
- **Test Strategy**: Tests after implementation — JUnit 5 for es-core + domain modules
- **Frontend**: Functional with Tailwind CSS (Next.js App Router)
- **GraphQL Library**: ktor-graphql (simpler setup, manual WebSocket for subscriptions)
- **Code Language**: English for all code, comments, and README

**Research Findings**:
- Blueprint Section 10 (folder structure) has known inconsistencies with Section 9 (class contracts) — plan uses Section 9 as authoritative
- `ContextBuilder`, `AIGenerationPipeline`, `SummarizationJob` placed in `application/ai/` per class contracts, not `infrastructure/ai/`
- Snapshots table exists in blueprint schema but NO snapshot code — explicitly excluded from es-core scope

### Metis Review
**Identified Gaps** (addressed):
- **Auth missing from blueprint**: Added JWT auth as Wave 0 foundation — users table, register/login mutations, auth middleware, frontend auth pages
- **Module placement conflict**: Resolved ContextBuilder/AIGenerationPipeline/SummarizationJob → `application/ai/`
- **es-core scope inflation risk**: Locked to exactly 8 classes, snapshot support OUT
- **Cross-aggregate validation**: Novel+Chapter invariants implemented via explicit aggregate loading (not eventual consistency for portfolio demo)
- **Missing pagination**: Added cursor-based pagination to `eventLog` and `novels` queries
- **AI streaming disconnect**: Added coroutine cancellation propagation from subscription to pipeline
- **No publish semantics specified**: PUBLISHED = read-only (no new chapters); unpublish → DRAFT allowed

---

## Work Objectives

### Core Objective
Build a fully functional AI-assisted novel writing platform with custom Event Sourcing/CQRS architecture that demonstrates deep ES understanding without Axon Framework.

### Concrete Deliverables
- `novelflow-backend/` — Multi-module Gradle project with es-core, domain, application, infrastructure, api
- `novelflow-frontend/` — Next.js app with Tailwind CSS + Apollo Client
- `novelflow-backend/db/migration/` — 3 Flyway SQL migrations
- `novelflow-backend/docker-compose.yml` — PostgreSQL reference setup
- `README.md` — Architecture explanation + Axon decision rationale + summarization diagram
- `postman/novelflow.postman_collection.json` — API collection

### Definition of Done
- [ ] `gradle build` passes for all backend modules
- [ ] `gradle test` passes for es-core and domain modules
- [ ] `curl /graphql` returns all queries and mutations per the GraphQL schema
- [ ] `curl /graphql` with `Authorization: Bearer <token>` correctly scopes results to authenticated user
- [ ] `chapterTextStream` subscription delivers incremental chunks for active generation
- [ ] Auto-summarization triggers on every 5th chapter completion
- [ ] `npm run dev` serves Next.js frontend; all pages functional
- [ ] Event log timeline displays correct chronological history for any aggregate
- [ ] `docker compose up` starts PostgreSQL successfully

### Must Have
- ES/CQRS architecture with custom es-core (NO Axon Framework)
- `es-core` module: Event, Aggregate<S>, EventStore, CommandBus, CommandHandler<C>, Projector, ConcurrencyException, AggregateNotFoundException
- PostgreSQL Event Store with optimistic locking (UNIQUE aggregate_id, version)
- Novel aggregate with 4 invariants (title non-empty, no addChapter when ARCHIVED, no publish with 0 chapters, no publish with GENERATING chapters)
- Chapter aggregate with 4 invariants (sequential orderIndex, activeCharacterIds validation, no double-trigger generation, no overwrite completed content)
- Character invariants (unique name per novel, dead characters only in flashbacks, can't kill already dead)
- AI chapter generation with streaming (GraphQL Subscription)
- Auto-summarization every 5 chapters
- JWT authentication (register/login mutations, auth middleware, scoped queries)
- GraphQL API: 7 mutations, 6 queries, 2 subscriptions
- Cursor-based pagination on `novels` and `eventLog` queries
- Next.js frontend: novels CRUD, character management, chapter management, streaming generation viewer, event log timeline, auth pages
- README with: Axon decision explanation, summarization strategy diagram, agentic development log
- Postman collection for all API endpoints

### Must NOT Have (Guardrails)
- **NO Axon Framework** — all ES mechanics are hand-built in es-core
- **NO snapshot support** — snapshots table kept in schema only, zero snapshot code in es-core or any Projector
- **NO collaboration/multi-author** — single authorId per novel
- **NO PDF/EPUB export** — reading is via web UI only
- **NO rich text editing** — plain text chapter content
- **NO analytics dashboard** — no metrics, no usage tracking
- **NO admin panel** — no user management beyond self-registration
- **NO OAuth/social login** — email+password only
- **NO email verification** — register and use immediately
- **NO password reset** — not in MVP scope
- **NO token refresh** — single JWT, expire and re-login
- **NO CI/CD pipeline, Kubernetes, or deployment configs**
- **NO undo/delete/soft-delete on aggregates**
- **NO event upcasting, saga patterns, or process managers in es-core**
- **NO rate limiting on AI generation**
- **NO AI auto-retry on failure** — fail permanently, allow manual retrigger
- **NO Exposed DAO pattern** — use Exposed DSL only for table definitions and queries
- **Placement rule**: `ContextBuilder`, `AIGenerationPipeline`, `SummarizationJob` MUST be in `application/src/main/kotlin/dev/novelflow/application/ai/` (NOT `infrastructure/ai/`)
- **Domain purity**: `domain` module MUST NOT import anything from `infrastructure` or `application`
- **es-core purity**: `es-core` module MUST NOT import anything from any other module

---

## Verification Strategy (MANDATORY)

> **ZERO HUMAN INTERVENTION** - ALL verification is agent-executed. No exceptions.

### Test Decision
- **Infrastructure exists**: NO (new project — will be set up)
- **Automated tests**: Tests after (JUnit 5 for es-core + domain modules in Wave 9)
- **Framework**: JUnit 5 + kotlin.test + kotlinx.coroutines.test
- **Test setup included in plan**: Gradle test dependencies, test directory structure

### QA Policy
Every task MUST include agent-executed QA scenarios.
Evidence saved to `.omo/evidence/task-{N}-{scenario-slug}.{ext}`.

- **Backend/Kotlin**: Use Bash (gradle test, gradle build, curl for GraphQL)
- **Database**: Use Bash (psql to verify tables, migrations)
- **Frontend/UI**: Use Playwright (navigate, interact, assert DOM, screenshot)
- **API/GraphQL**: Use Bash (curl) — send requests, assert status + response fields

---

## Execution Strategy

### Parallel Execution Waves

```
Wave 0 (Start Immediately — scaffold + config, 8 tasks):
├── 1. Gradle multi-module build setup
├── 2. Docker Compose + .env configuration
├── 3. All 3 Flyway migrations (V1, V2, V3)
├── 4. All 8 Exposed table definitions
├── 5. Next.js scaffold + Tailwind + Apollo setup
├── 6. JWT user migration + Users Exposed table
├── 7. DatabaseConfig + MigrationRunner infrastructure
└── 8. Environment configuration loader

Wave 1 (After Wave 0 — es-core + auth foundation, 6 tasks):
├── 9. es-core: Event.kt + Aggregate.kt + Exceptions
├── 10. es-core: EventStore + CommandBus + CommandHandler + Projector
├── 11. JwtService (token generation + validation)
├── 12. AuthMiddleware (Ktor plugin)
├── 13. Auth GraphQL mutations (register/login resolver)
└── 14. Frontend auth page scaffold (static shells, no Apollo)

Wave 2 (After Wave 1 — domain layer, 5 tasks):
├── 15. Novel aggregate + NovelStatus + CharacterEntry
├── 16. Chapter aggregate + ChapterStatus
├── 17. All domain events (NovelEvents, CharacterEvents, ChapterEvents)
├── 18. Domain exceptions + Kotlin enums
└── 19. Domain unit tests (invariant testing)

Wave 3 (After Wave 2 — persistence + projector, 4 tasks):
├── 20. PostgresEventStore implementation
├── 21. NovelProjector (all event handlers)
├── 22. PostgresNovelReadRepository
└── 23. PostgresChapterReadRepository

Wave 4 (After Wave 3 — application layer, 10 tasks):
├── 24. Read model classes + Port interfaces
├── 25. CreateNovelCommand + Handler
├── 26. AddCharacterCommand + Handler + KillCharacterHandler
├── 27. AddChapterCommand + Handler
├── 28. GenerateChapterCommand + Handler
├── 29. PublishNovelCommand + Handler + ArchiveNovelHandler
├── 30. ContextBuilder (prompt assembly from read models)
├── 31. AIGenerationPipeline (async coroutine + streaming)
├── 32. SummarizationJob (every 5 chapters)
└── 33. All query handlers (GetNovel, ListNovels, GetChapter, GetEventLog)

Wave 5 (After Wave 4 — infrastructure AI + pubsub, 2 tasks):
├── 34. OpenAIClient (streaming + error handling)
└── 35. InMemoryEventPublisher (Kotlin Channel broadcast)

Wave 6 (After Wave 5 — API layer, 7 tasks):
├── 36. Application.kt + Ktor plugins (Routing, Serialization, StatusPages)
├── 37. GraphQLConfig + schema wiring
├── 38. NovelResolver (mutations + queries)
├── 39. ChapterResolver (mutations + queries)
├── 40. SubscriptionResolver (chapterTextStream, chapterStatusChanged)
├── 41. GraphQL types (Novel, Character, Chapter, EventLog, enums)
└── 42. AppModule.kt (DI wiring — manual or Koin)

Wave 7 (After Wave 6 — frontend pages, 6 tasks):
├── 43. Apollo Client + AuthContext + GraphQL hooks (shared infra)
├── 44. Auth pages (login + register with Apollo integration)
├── 45. Novels list page + NovelCard + CreateNovel form
├── 46. Novel detail page with tabs (Characters, Chapters, EventLog)
├── 47. Chapter generation streaming viewer (real-time subscriptions)
└── 48. EventLog timeline viewer (paginated, expandable JSON)

Wave 8 (After Wave 2 — backfill tests, 2 tasks):
├── 49. es-core unit tests (Aggregate, EventStore, CommandBus, Projector)
└── 50. Domain tests: Novel + Chapter invariant validation

Wave 9 (After Wave 8 — polish, 3 tasks):
├── 51. README.md (architecture, Axon decision, summarization diagram, agentic log)
├── 52. Postman collection (all GraphQL endpoints)
└── 53. Architecture dependency diagram (Mermaid)

Wave FINAL (After ALL tasks — 4 parallel reviews):
├── F1. Plan Compliance Audit (oracle)
├── F2. Code Quality Review (unspecified-high)
├── F3. Real Manual QA (unspecified-high + playwright)
└── F4. Scope Fidelity Check (deep)
→ Present results → Get explicit user okay
```

### Dependency Matrix

| Task | Depends On | Blocks | Wave |
|------|-----------|--------|------|
| 1-8 | — | 9-14, 2-8 | 0 |
| 9-10 | 1 | 15-19, 20 | 1 |
| 11-13 | 6, 7 | 15, 36-42 | 1 |
| 14 | 5 | 43-48 | 1 |
| 15-16 | 9-10 | 20-33 | 2 |
| 17-18 | 9-10, 15-16 | 20-33 | 2 |
| 19 | 15-18 | — | 2 |
| 20 | 9-10, 15-18, 4 | 24-33 | 3 |
| 21-23 | 9-10, 15-18, 4 | 24-33 | 3 |
| 24-29 | 15-18, 20-23 | 30-33 | 4 |
| 30-33 | 24-29, 21-23 | 34-35, 36-42 | 4 |
| 34-35 | 24, 30-33 | 36-42 | 5 |
| 36-42 | 11-13, 24-35 | 43-48 | 6 |
| 43-48 | 5, 36-42 | — | 7 |
| 49-50 | 15-19 | — | 8 |
| 51-53 | All | FINAL | 9 |

### Agent Dispatch Summary

- **Wave 0**: 8 tasks — T1-T8 → `quick`
- **Wave 1**: 6 tasks — T9-T10 → `deep`, T11-T13 → `quick`, T14 → `visual-engineering`
- **Wave 2**: 5 tasks — T15-T16 → `deep`, T17-T19 → `quick`
- **Wave 3**: 4 tasks — T20-T21 → `deep`, T22-T23 → `quick`
- **Wave 4**: 10 tasks — T24-T29 → `deep`, T30-T33 → `deep`
- **Wave 5**: 2 tasks — T34 → `deep`, T35 → `quick`
- **Wave 6**: 7 tasks — T36 → `quick`, T37-T40 → `deep`, T41-T42 → `quick`
- **Wave 7**: 6 tasks — T43-T48 → `visual-engineering`
- **Wave 8**: 2 tasks — T49-T50 → `deep`
- **Wave 9**: 3 tasks — T51-T53 → `writing`
- **FINAL**: 4 tasks — F1 → `oracle`, F2 → `unspecified-high`, F3 → `unspecified-high` + `playwright`, F4 → `deep`

---

## TODOs

- [x] 1. Gradle multi-module build setup

  **What to do**:
  - Create `novelflow-backend/` directory with `settings.gradle.kts`, root `build.gradle.kts`, `gradle.properties`
  - Define 5 submodules: `include("es-core", "domain", "application", "infrastructure", "api")`
  - Create per-module `build.gradle.kts` with correct dependencies:
    - `es-core`: kotlin-stdlib, kotlinx-coroutines-core, kotlinx-serialization-json (for JSONB), kotlin-logging
    - `domain`: depends on `es-core`
    - `application`: depends on `domain`, `es-core`, kotlinx-coroutines-core
    - `infrastructure`: depends on `application`, `domain`, `es-core`, exposed-core, exposed-jdbc, exposed-json, postgresql driver, flyway-core, ktor-client-core, ktor-client-cio
    - `api`: depends on `application`, `domain`, `infrastructure`, ktor-server-core, ktor-server-netty, ktor-server-websockets, graphql-kotlin-ktor-server (NOT ktor-graphql — that artifact does not exist), ktor-server-auth, ktor-server-auth-jwt, ktor-server-content-negotiation, ktor-serialization-kotlinx-json
  - Set Kotlin version 2.1.x, Ktor version 3.x, Exposed version 0.57.x, Flyway version 10.x
  - Create source directories per module: `src/main/kotlin/dev/novelflow/{module}/`, `src/test/kotlin/`

  **Must NOT do**:
  - Do NOT add Spring Boot, Axon, or any DI framework beyond Koin (optional, define later)
  - Do NOT add unused dependencies — only what each module actually needs

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Straightforward Gradle configuration, no business logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 2-8)
  - **Blocks**: All tasks (9-53)
  - **Blocked By**: None (can start immediately)

  **References**:
  - `novelflow-blueprint.md:52-60` — Dependency rules between modules
  - `novelflow-blueprint.md:543-554` — Root build structure (build.gradle.kts, settings, gradle.properties)
  - `novelflow-blueprint.md:549-663` — Per-module build.gradle.kts location
  - `novelflow-blueprint.md:766-770` — settings.gradle.kts content (include all 5 modules)
  - `novelflow-blueprint.md:760-764` — Module name vs package name convention

  **Acceptance Criteria**:
  - [ ] `gradle build` runs without dependency resolution errors
  - [ ] All 5 modules appear in `gradle projects` output
  - [ ] Source directories exist for all 5 modules under `src/main/kotlin/dev/novelflow/`

  **QA Scenarios**:
  ```
  Scenario: Gradle build succeeds on empty modules
    Tool: Bash
    Preconditions: All module directories created with build.gradle.kts
    Steps:
      1. cd novelflow-backend && gradle build
      2. Assert exit code = 0
      3. Assert output contains "BUILD SUCCESSFUL"
    Expected Result: All 5 modules compile (even though empty) with correct dependency resolution
    Failure Indicators: "Could not resolve", "Unresolved reference", build failure
    Evidence: .omo/evidence/task-1-build-success.txt

  Scenario: Module dependency chain is correct
    Tool: Bash
    Preconditions: Build successful
    Steps:
      1. cd novelflow-backend && gradle :domain:dependencies --configuration compileClasspath | grep "es-core"
      2. gradle :application:dependencies --configuration compileClasspath | grep "domain"
      3. Assert: domain depends on es-core, application depends on domain, api depends on application
    Expected Result: Dependency graph matches blueprint: api→application→domain→es-core, infrastructure→all
    Evidence: .omo/evidence/task-1-deps.txt
  ```

  **Commit**: YES (groups with 2-8)
  - Message: `build: setup Gradle multi-module project with 5 modules`
  - Files: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `*/build.gradle.kts`

- [x] 2. Docker Compose + .env configuration

  **What to do**:
  - Create `docker-compose.yml` in project root with PostgreSQL 16 service:
    - Port 5432, database `novelflow`, user `novelflow`, password configurable
    - Volume mapping for data persistence
  - Create `.env.example` with all configuration keys:
    - `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`
    - `JWT_SECRET`, `JWT_EXPIRATION_MS`
    - `AI_API_KEY`, `AI_API_BASE_URL`, `AI_MODEL_NAME`
    - `AI_MAX_TOKENS`, `AI_TEMPERATURE`
    - `PROJECTOR_POLL_INTERVAL_MS`
  - Create `.env` from `.env.example` (gitignored) with working default values
  - Create `.gitignore` for `novelflow-backend/`: `.env`, `build/`, `.gradle/`, `*.class`

  **Must NOT do**:
  - Do NOT hardcode secrets — everything from env vars
  - Do NOT commit `.env` to git

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Configuration files only, no code
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1, 3-8)
  - **Blocks**: T7 (DatabaseConfig needs env keys), T34 (OpenAIClient needs AI config)
  - **Blocked By**: None

  **References**:
  - `novelflow-blueprint.md:3-4` — Stack definition
  - `novelflow-blueprint.md:543-548` — Project root location

  **Acceptance Criteria**:
  - [ ] `docker compose up -d` starts PostgreSQL successfully
  - [ ] `docker compose ps` shows postgres service as "healthy"
  - [ ] `.env.example` contains all 12+ config keys
  - [ ] `.gitignore` excludes `.env`, `build/`, `.gradle/`

  **QA Scenarios**:
  ```
  Scenario: PostgreSQL starts via docker compose
    Tool: Bash
    Steps:
      1. docker compose up -d
      2. docker compose ps
      3. Assert: postgres service status is "running" or "healthy"
    Expected Result: PostgreSQL container running on port 5432
    Failure Indicators: Container exits, port conflict, "connection refused"
    Evidence: .omo/evidence/task-2-docker-up.txt

  Scenario: .env.example is complete
    Tool: Bash
    Steps:
      1. grep -c "=" .env.example
      2. Assert: count >= 12 (all required keys present)
      3. grep "JWT_SECRET" .env.example — assert key exists
      4. grep "AI_API_KEY" .env.example — assert key exists
    Expected Result: All required environment variables documented
    Evidence: .omo/evidence/task-2-env-keys.txt
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `config: add Docker Compose, .env.example, and .gitignore`
  - Files: `docker-compose.yml`, `.env.example`, `.gitignore`

- [x] 3. All 3 Flyway database migrations

  **What to do**:
  - Create `db/migration/` directory
  - **V1__create_event_store.sql**: `events` table — `id UUID PK`, `aggregate_id UUID NOT NULL`, `aggregate_type VARCHAR(50)`, `event_type VARCHAR(100)`, `event_data JSONB`, `version BIGINT`, `created_at TIMESTAMPTZ`, `UNIQUE(aggregate_id, version)`
  - **V2__create_read_model.sql**: All read model tables:
    - `novel_view` — id, title, genre, status, author_id, chapter_count, timestamps
    - `character_view` — id, novel_id FK, name, traits TEXT[], backstory, speech_style, is_alive, created_at
    - `chapter_view` — id, novel_id FK, order_index, title, content, status, summary, is_summarized, timestamps
    - `scene_character_view` — chapter_id FK, character_id FK, is_flashback, PK(chapter_id, character_id)
    - `novel_summary_view` — id, novel_id FK, from_chapter, to_chapter, summary_text, created_at
  - **V3__create_projector_offsets.sql**: `projector_offsets` table + `snapshots` table (snapshots kept for future, no code uses it)

  **Must NOT do**:
  - Do NOT write Kotlin code that uses snapshots table — it's explicitly OUT
  - Do NOT create additional tables beyond what's in the blueprint

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Pure SQL, no Kotlin code
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1-2, 4-8)
  - **Blocks**: T7 (MigrationRunner), T20 (PostgresEventStore), T21 (NovelProjector)
  - **Blocked By**: None

  **References**:
  - `novelflow-blueprint.md:68-148` — Complete SQL schema for all tables
  - `novelflow-blueprint.md:666-669` — Migration file naming convention

  **Acceptance Criteria**:
  - [ ] 3 SQL files exist in `db/migration/`
  - [ ] V1 creates events table with UNIQUE(aggregate_id, version)
  - [ ] V2 creates 5 read model tables + 1 junction table
  - [ ] V3 creates projector_offsets and snapshots tables

  **QA Scenarios**:
  ```
  Scenario: Migrations execute successfully
    Tool: Bash
    Preconditions: PostgreSQL running (Task 2)
    Steps:
      1. psql -U novelflow -d novelflow -f db/migration/V1__create_event_store.sql
      2. psql -U novelflow -d novelflow -f db/migration/V2__create_read_model.sql
      3. psql -U novelflow -d novelflow -f db/migration/V3__create_projector_offsets.sql
      4. psql -U novelflow -d novelflow -c "\dt" | wc -l
    Expected Result: All 3 migrations execute without error, 7+ tables created
    Evidence: .omo/evidence/task-3-migrations.txt

  Scenario: Optimistic locking constraint exists
    Tool: Bash
    Steps:
      1. psql -U novelflow -d novelflow -c "\d events"
      2. Assert: output contains "unique_aggregate_version" or UNIQUE(aggregate_id, version)
    Expected Result: UNIQUE constraint on (aggregate_id, version) prevents duplicate versions
    Evidence: .omo/evidence/task-3-constraint.txt
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `db: add Flyway migrations for event store and read model`
  - Files: `db/migration/V1__*.sql`, `V2__*.sql`, `V3__*.sql`

- [x] 4. All 8 Exposed table definitions

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/persistence/tables/` directory
  - Define 8 Exposed table objects (using `Table` class, NOT DAO):
    - `EventsTable` — columns match V1 schema: `id` (uuid), `aggregateId` (uuid), `aggregateType` (varchar), `eventType` (varchar), `eventData` (text/jsonb), `version` (long), `createdAt` (datetime)
    - `ProjectorOffsetsTable` — `projectorName` (varchar PK), `lastEventId` (uuid), `updatedAt` (datetime)
    - `NovelViewTable`, `CharacterViewTable`, `ChapterViewTable`, `SceneCharacterViewTable`, `NovelSummaryViewTable` — each matching V2 schema columns
    - `UsersTable` — `id` (uuid PK), `email` (varchar UNIQUE), `passwordHash` (varchar), `createdAt` (datetime)

  **Must NOT do**:
  - Do NOT use Exposed DAO (`org.jetbrains.exposed.dao.*`) — use DSL only
  - Do NOT define snapshots table (kept in schema only, no code)

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Data class definitions mapping SQL schema, no business logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1-3, 5-8)
  - **Blocks**: T7 (DatabaseConfig), T20 (PostgresEventStore), T21 (NovelProjector), T22-T23 (repositories)
  - **Blocked By**: T3 (migrations define the schema to match)

  **References**:
  - `novelflow-blueprint.md:68-148` — Schema to transcribe into Exposed DSL
  - `novelflow-blueprint.md:622-629` — Table definitions location in folder structure

  **Acceptance Criteria**:
  - [ ] 8 table definition files exist
  - [ ] Each table has correct column types matching the SQL schema
  - [ ] `UsersTable` has UNIQUE constraint on email

  **QA Scenarios**:
  ```
  Scenario: Table definitions match migration schema
    Tool: Bash
    Steps:
      1. Compare EventsTable columns to V1 SQL: id, aggregateId, aggregateType, eventType, eventData, version, createdAt
      2. Compare NovelViewTable columns to V2 SQL: id, title, genre, status, authorId, chapterCount, createdAt, updatedAt
      3. Assert: all columns match (name casing may differ — camelCase in Kotlin is fine)
    Expected Result: All table column counts and types align with SQL schema
    Evidence: .omo/evidence/task-4-tables.txt

  Scenario: UsersTable has email uniqueness
    Tool: Bash
    Steps:
      1. grep "unique" or grep "uniqueIndex" in UsersTable.kt
      2. Assert: email column has uniqueness constraint
    Expected Result: Cannot register duplicate emails
    Evidence: .omo/evidence/task-4-users-unique.txt
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `feat(infra): define all 8 Exposed table definitions`
  - Files: `infrastructure/.../persistence/tables/*.kt`

- [x] 5. Next.js scaffold + Tailwind + Apollo Client setup

  **What to do**:
  - Create `novelflow-frontend/` with `package.json` (next, react, react-dom, tailwindcss, @apollo/client, graphql)
  - Create `next.config.ts`, `tailwind.config.ts`, `postcss.config.mjs`
  - Set up `src/app/layout.tsx` with Tailwind globals, ApolloProvider wrapper
  - Create `src/lib/apolloProvider.tsx` with Apollo Client instance:
    - HTTP link to `http://localhost:8080/graphql`
    - Auth link attaching `Authorization: Bearer <token>` from localStorage
    - Use `authLink.concat(httpLink)` pattern
  - Create `src/app/page.tsx` — redirect to `/novels`
  - Create `src/graphql/` directory structure (client.ts, mutations/, queries/, subscriptions/)

  **Must NOT do**:
  - Do NOT add UI libraries (shadcn, MUI, Chakra) — Tailwind only
  - Do NOT add state management beyond Apollo Client cache

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: Frontend scaffold with Apollo + Tailwind setup
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1-4, 6-8)
  - **Blocks**: T14 (frontend auth pages), T43-T48 (all frontend pages)
  - **Blocked By**: None

  **References**:
  - `novelflow-blueprint.md:676-702` — Frontend folder structure
  - `novelflow-blueprint.md:696` — GraphQL client location

  **Acceptance Criteria**:
  - [ ] `npm run dev` starts Next.js dev server on port 3000
  - [ ] `http://localhost:3000` loads without errors
  - [ ] Apollo Client configured with correct GraphQL endpoint
  - [ ] Tailwind CSS classes render correctly on test page
  - [ ] Auth link reads token from localStorage

  **QA Scenarios**:
  ```
  Scenario: Next.js dev server starts
    Tool: Bash
    Steps:
      1. cd novelflow-frontend && npm install && npm run dev &
      2. sleep 5 && curl -s http://localhost:3000 | head -20
      3. Assert: response contains html, head, body tags
    Expected Result: Next.js serves the app on port 3000
    Evidence: .omo/evidence/task-5-next-dev.txt

  Scenario: Apollo Client connects to GraphQL
    Tool: Playwright
    Steps:
      1. Navigate to http://localhost:3000
      2. Open browser console
      3. Check no Apollo Client initialization errors
    Expected Result: Apollo client initializes without errors
    Evidence: .omo/evidence/task-5-apollo-init.png
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `feat(frontend): scaffold Next.js with Tailwind and Apollo Client`
  - Files: `novelflow-frontend/` directory

- [x] 6. JWT user migration + Users Exposed table + Auth config

  **What to do**:
  - Create `V0__create_users.sql` migration: `CREATE TABLE users (id UUID PK DEFAULT gen_random_uuid(), email VARCHAR(255) UNIQUE NOT NULL, password_hash VARCHAR(255) NOT NULL, created_at TIMESTAMPTZ DEFAULT now())`
  - Ensure `UsersTable.kt` (created in T4) matches this schema
  - Create `application/src/main/kotlin/dev/novelflow/application/port/AuthConfig.kt` data class with `jwtSecret`, `jwtExpirationMs`, `jwtIssuer`
  - Add JWT dependencies to api module build.gradle.kts: `ktor-server-auth-jwt`

  **Must NOT do**:
  - Do NOT implement JWT service yet (that's T11)
  - Do NOT add OAuth or social login dependencies

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Schema + config only, no business logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1-5, 7-8)
  - **Blocks**: T11 (JwtService), T12 (AuthMiddleware), T13 (Auth mutations)
  - **Blocked By**: T4 (UsersTable definition)

  **References**:
  - `novelflow-blueprint.md:666-669` — Migration naming convention
  - New schema (users table not in original blueprint — added per interview)

  **Acceptance Criteria**:
  - [ ] `V0__create_users.sql` exists with correct columns
  - [ ] `AuthConfig.kt` data class with 3 fields
  - [ ] JWT dependency added to api `build.gradle.kts`

  **QA Scenarios**:
  ```
  Scenario: Users migration runs
    Tool: Bash
    Steps:
      1. psql -U novelflow -d novelflow -f db/migration/V0__create_users.sql
      2. psql -U novelflow -d novelflow -c "\d users"
      3. Assert: table has id (uuid PK), email (varchar UNIQUE), password_hash (varchar), created_at (timestamptz)
    Expected Result: Users table created with email uniqueness
    Evidence: .omo/evidence/task-6-users-table.txt
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `feat(auth): add users migration and auth config`
  - Files: `V0__create_users.sql`, `AuthConfig.kt`, `api/build.gradle.kts`

- [x] 7. DatabaseConfig + MigrationRunner infrastructure

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/config/DatabaseConfig.kt`:
    - Load DB connection from env vars: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`
    - Return `javax.sql.DataSource` (HikariCP connection pool)
    - Provide `Database.connect(datasource)` for Exposed
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/config/MigrationRunner.kt`:
    - Use Flyway to run all migrations from `db/migration/` on startup
    - Configure Flyway with the same datasource
  - Add HikariCP, Flyway dependencies to infrastructure `build.gradle.kts`

  **Must NOT do**:
  - Do NOT hardcode DB credentials

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Configuration wiring, no business logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1-6, 8)
  - **Blocks**: T20 (PostgresEventStore), T21 (NovelProjector), T22-T23 (repositories)
  - **Blocked By**: T1 (Gradle deps), T2 (env vars), T3 (migrations exist)

  **References**:
  - `novelflow-blueprint.md:516-518` — DatabaseConfig and MigrationRunner specs
  - `novelflow-blueprint.md:638-641` — Config folder location

  **Acceptance Criteria**:
  - [ ] `DatabaseConfig.kt` reads from env vars, creates HikariCP pool
  - [ ] `MigrationRunner.kt` runs Flyway on startup
  - [ ] `gradle :infrastructure:build` succeeds

  **QA Scenarios**:
  ```
  Scenario: Database connection establishes
    Tool: Bash
    Preconditions: PostgreSQL running, .env configured
    Steps:
      1. Write a small test main() that calls DatabaseConfig.create() and checks connection.isValid(5)
      2. gradle :infrastructure:run (or test)
      3. Assert: connection.isValid returns true
    Expected Result: HikariCP pool connects to PostgreSQL
    Evidence: .omo/evidence/task-7-db-connect.txt

  Scenario: Migrations run on startup
    Tool: Bash
    Steps:
      1. Write test that calls MigrationRunner.migrate()
      2. Assert: Flyway reports "Successfully applied N migrations"
      3. psql -c "\dt" — assert users, events, novel_view, etc. exist
    Expected Result: All V0-V3 migrations applied to database
    Evidence: .omo/evidence/task-7-migrations-run.txt
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `feat(infra): add DatabaseConfig and Flyway MigrationRunner`
  - Files: `DatabaseConfig.kt`, `MigrationRunner.kt`, `infrastructure/build.gradle.kts`

  - [x] 8. Environment configuration loader

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/config/EnvConfig.kt`:
    - Load `.env` file using `java.util.Properties` or dotenv library
    - Provide typed accessor functions: `getString(key)`, `getInt(key)`, `getLong(key)`
    - Fallback to `System.getenv()` if `.env` file not found
  - Create `application/src/main/kotlin/dev/novelflow/application/port/AppConfig.kt`:
    - Data class bundling all config: `DatabaseConfig`, `AuthConfig`, `AIConfig`, `ProjectorConfig`
    - `AIConfig`: `apiKey`, `baseUrl`, `modelName`, `maxTokens`, `temperature`
    - `ProjectorConfig`: `pollIntervalMs`

  **Must NOT do**:
  - Do NOT load config from multiple sources — env vars only

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Configuration POJOs, no business logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 0 (with Tasks 1-7)
  - **Blocks**: T11 (JwtService needs AuthConfig), T34 (OpenAIClient needs AIConfig), T36 (Application needs all config)
  - **Blocked By**: T2 (env var keys defined)

  **References**:
  - `novelflow-blueprint.md:516-518` — Config approach
  - New types (AIConfig, ProjectorConfig — not in blueprint, added per interview)

  **Acceptance Criteria**:
  - [ ] `EnvConfig.getString("DB_HOST")` returns value from `.env`
  - [ ] `AppConfig` bundles all sub-configs
  - [ ] Missing required keys throw clear error message

  **QA Scenarios**:
  ```
  Scenario: Env vars load from .env file
    Tool: Bash
    Preconditions: .env file exists with known values
    Steps:
      1. Write test: EnvConfig.getString("DB_NAME") == "novelflow"
      2. Assert: value matches .env content
    Expected Result: Config loaded from .env file
    Evidence: .omo/evidence/task-8-env-load.txt

  Scenario: Missing required key throws
    Tool: Bash
    Steps:
      1. Write test: EnvConfig.getString("NONEXISTENT_KEY") throws ConfigException
      2. Assert: exception message contains key name
    Expected Result: Clear error on missing required config
    Evidence: .omo/evidence/task-8-env-missing.txt
  ```

  **Commit**: YES (groups with Wave 0)
  - Message: `feat(config): add environment config loader and AppConfig bundle`
  - Files: `EnvConfig.kt`, `AppConfig.kt`

- [x] 9. es-core: Event interface + Aggregate abstract class + Exceptions

  **What to do**:
  - Create `es-core/src/main/kotlin/dev/novelflow/escore/Event.kt`:
    - `interface Event` with `val aggregateId: UUID`, `val createdAt: Instant`
  - Create `es-core/src/main/kotlin/dev/novelflow/escore/Aggregate.kt`:
    - `abstract class Aggregate<S>` where `S` is the aggregate state type
    - `protected abstract var state: S`
    - `private val uncommittedEvents = mutableListOf<Event>()`
    - `fun apply(event: Event)` — calls private `handleEvent(event)` method (subclass defines via `when`), adds to `uncommittedEvents`
    - `fun getUncommittedEvents(): List<Event>` — returns and clears the list
    - `fun loadFromHistory(events: List<Event>)` — replays all events, reconstructs state
    - `abstract fun handleEvent(event: Event)` — subclass implementation, mutates `state`
  - Create `es-core/src/main/kotlin/dev/novelflow/escore/exceptions/ConcurrencyException.kt`
  - Create `es-core/src/main/kotlin/dev/novelflow/escore/exceptions/AggregateNotFoundException.kt`

  **Must NOT do**:
  - Do NOT add snapshot support to Aggregate
  - Do NOT add version tracking to Aggregate (version is in EventStore, not aggregate)
  - Do NOT import any domain-specific types

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Core ES abstraction — correctness critical, must handle rehydration edge cases
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T10)
  - **Parallel Group**: Wave 1 (with Tasks 10-14)
  - **Blocks**: T15-T16 (domain aggregates extend this), T20 (EventStore uses Event)
  - **Blocked By**: T1 (Gradle build setup)

  **References**:
  - `novelflow-blueprint.md:405-421` — es-core class contracts (Event, Aggregate, exceptions)
  - `novelflow-blueprint.md:549-560` — es-core file paths

  **Acceptance Criteria**:
  - [ ] `Event` interface with `aggregateId` and `createdAt` properties
  - [ ] `Aggregate<S>` has `apply()`, `getUncommittedEvents()`, `loadFromHistory()`
  - [ ] `loadFromHistory(List<Event>)` correctly reconstructs state by replaying
  - [ ] `ConcurrencyException` and `AggregateNotFoundException` extend RuntimeException
  - [ ] `gradle :es-core:build` succeeds

  **QA Scenarios**:
  ```
  Scenario: Aggregate replays events correctly
    Tool: Bash (gradle test)
    Preconditions: Create a test aggregate extending Aggregate<TestState>
    Steps:
      1. Define TestAggregate with state: mutableListOf<String>
      2. Apply events: TestEvent("a"), TestEvent("b"), TestEvent("c")
      3. Assert: state == ["a", "b", "c"]
      4. Create new TestAggregate, call loadFromHistory with same 3 events
      5. Assert: state == ["a", "b", "c"] (rehydration identical)
    Expected Result: State reconstruction produces identical result from events alone
    Evidence: .omo/evidence/task-9-rehydrate.txt

  Scenario: Uncommitted events are collected and cleared
    Tool: Bash (gradle test)
    Steps:
      1. Apply 3 events to TestAggregate
      2. val batch1 = getUncommittedEvents() → assert size == 3
      3. Apply 2 more events
      4. val batch2 = getUncommittedEvents() → assert size == 2 (batch1 was cleared)
    Expected Result: getUncommittedEvents() drains the buffer each call
    Evidence: .omo/evidence/task-9-uncommitted.txt
  ```

  **Commit**: YES (groups with Wave 1)
  - Message: `feat(es-core): add Event interface, Aggregate base class, and exceptions`
  - Files: `Event.kt`, `Aggregate.kt`, `ConcurrencyException.kt`, `AggregateNotFoundException.kt`

  - [x] 10. es-core: EventStore + CommandBus + CommandHandler + Projector

  **What to do**:
  - Create `es-core/.../EventStore.kt` interface:
    - `suspend fun saveEvents(aggregateId: UUID, events: List<Event>, expectedVersion: Long): Unit` — throws `ConcurrencyException` on version mismatch
    - `suspend fun getEventsForAggregate(aggregateId: UUID, fromVersion: Long = 1): List<Event>`
    - `suspend fun getEventsAfter(lastEventId: UUID): List<Event>` — for projectors
  - Create `es-core/.../CommandBus.kt` interface:
    - `suspend fun <C> dispatch(command: C): Any` — finds handler for command type, executes, returns result
  - Create `es-core/.../CommandHandler.kt` interface:
    - `interface CommandHandler<C>` with `suspend fun handle(command: C): Any`
  - Create `es-core/.../Projector.kt` abstract class:
    - `protected abstract val projectorName: String`
    - `abstract suspend fun handleEvent(event: Event)`
    - `suspend fun start(eventStore: EventStore, pollIntervalMs: Long)` — infinite loop: getEventsAfter(lastOffset), process each, update offset
    - `private var lastEventId: UUID` — offset tracking

  **Must NOT do**:
  - Do NOT add CommandBus auto-discovery (annotation scanning) — manual registration is fine
  - Do NOT add event upcasting or event versioning to EventStore

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Core ES interfaces — Projector polling loop needs careful coroutine handling
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T9)
  - **Parallel Group**: Wave 1 (with Tasks 9, 11-14)
  - **Blocks**: T20 (PostgresEventStore implements this), T25-T33 (handlers use CommandBus)
  - **Blocked By**: T1 (Gradle), T9 (Event type used by EventStore)

  **References**:
  - `novelflow-blueprint.md:409-419` — EventStore, CommandBus, CommandHandler, Projector contracts
  - `novelflow-blueprint.md:549-560` — es-core file paths

  **Acceptance Criteria**:
  - [ ] `EventStore` interface with 3 suspend methods
  - [ ] `CommandBus.dispatch()` routes to correct handler by command type
  - [ ] `CommandHandler<C>` generic interface
  - [ ] `Projector.start()` polls in a loop with configurable interval
  - [ ] `gradle :es-core:build` succeeds

  **QA Scenarios**:
  ```
  Scenario: CommandBus routes command to correct handler
    Tool: Bash (gradle test)
    Steps:
      1. Register TestCommandHandler for TestCommand in CommandBus
      2. Dispatch TestCommand("hello")
      3. Assert: handler.handle() was called with correct command
      4. Assert: result returned to caller
    Expected Result: Type-safe command routing
    Evidence: .omo/evidence/task-10-commandbus.txt

  Scenario: Projector polling loop processes new events
    Tool: Bash (gradle test)
    Steps:
      1. Create test projector with pollIntervalMs = 100
      2. Mock EventStore.getEventsAfter() to return 3 events first call, empty on second
      3. Call projector.start() inside coroutine, cancel after 500ms
      4. Assert: handleEvent() called exactly 3 times
      5. Assert: lastEventId updated after processing
    Expected Result: Projector polls, processes events, tracks offset, and sleeps between polls
    Evidence: .omo/evidence/task-10-projector.txt
  ```

  **Commit**: YES (groups with Wave 1)
  - Message: `feat(es-core): add EventStore, CommandBus, CommandHandler, and Projector interfaces`
  - Files: `EventStore.kt`, `CommandBus.kt`, `CommandHandler.kt`, `Projector.kt`

  - [x] 11. JwtService (token generation + validation)

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/auth/JwtService.kt`:
    - `fun generateToken(userId: UUID, email: String): String` — creates JWT with `sub=userId`, `email=email`, `iat`, `exp` claims, signs with HMAC-SHA256 using secret from `AuthConfig`
    - `fun validateToken(token: String): JWTPrincipal?` — parses token, verifies signature and expiration, returns principal or null
  - Use `io.ktor:ktor-server-auth-jwt` library (already added as dependency in T6)
  - Add `com.auth0:java-jwt` or use Ktor's built-in JWT support

  **Must NOT do**:
  - Do NOT store tokens — stateless JWT only
  - Do NOT implement refresh tokens

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Standard JWT implementation using library, well-defined input/output
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T12-T13)
  - **Parallel Group**: Wave 1 (with Tasks 9-10, 12-14)
  - **Blocks**: T12 (AuthMiddleware uses validator), T13 (Auth mutations use generator)
  - **Blocked By**: T6 (AuthConfig), T8 (EnvConfig)

  **References**:
  - `novelflow-blueprint.md:523-538` — API module structure (where auth plugs in)
  - Ktor JWT docs — `https://ktor.io/docs/jwt.html`

  **Acceptance Criteria**:
  - [ ] `generateToken()` returns a valid JWT string
  - [ ] `validateToken()` returns principal for valid token
  - [ ] `validateToken()` returns null for expired token
  - [ ] `validateToken()` returns null for tampered token

  **QA Scenarios**:
  ```
  Scenario: Token round-trip (generate → validate)
    Tool: Bash (gradle test)
    Steps:
      1. val token = jwtService.generateToken(UUID.randomUUID(), "test@test.com")
      2. Assert: token is non-null, non-empty, contains 2 dots (header.payload.signature)
      3. val principal = jwtService.validateToken(token)
      4. Assert: principal is not null
      5. Assert: principal.payload.getClaim("email").asString() == "test@test.com"
    Expected Result: Valid token survives round-trip
    Evidence: .omo/evidence/task-11-token-roundtrip.txt

  Scenario: Expired token rejected
    Tool: Bash (gradle test)
    Steps:
      1. Set JWT_EXPIRATION_MS = 1 (1ms)
      2. val token = jwtService.generateToken(...)
      3. Thread.sleep(10)
      4. val principal = jwtService.validateToken(token) → assert null
    Expected Result: Expired token returns null
    Evidence: .omo/evidence/task-11-token-expired.txt
  ```

  **Commit**: YES (groups with Wave 1)
  - Message: `feat(auth): implement JwtService for token generation and validation`
  - Files: `JwtService.kt`

- [x] 12. AuthMiddleware (Ktor plugin)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/plugin/AuthPlugin.kt`:
    - Install Ktor `Authentication` plugin with `jwt` provider
    - Configure `jwt` to read token from `Authorization: Bearer <token>` header
    - Validate token using `JwtService.validateToken()`
    - Extract `userId` and `email` from JWT claims into a `Principal` (or custom `UserPrincipal` data class)
    - Call `challenge` on invalid/missing token → return 401 Unauthorized
  - Create `api/src/main/kotlin/dev/novelflow/api/auth/UserPrincipal.kt`:
    - `data class UserPrincipal(val userId: UUID, val email: String) : Principal`

  **Must NOT do**:
  - Do NOT create a session store — stateless JWT only
  - Do NOT add role-based access (no admin/user roles)

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Standard Ktor JWT auth plugin configuration
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T11, T13)
  - **Parallel Group**: Wave 1 (with Tasks 9-11, 13-14)
  - **Blocks**: T36 (Application.kt installs auth), T38-T40 (resolvers get authenticated user)
  - **Blocked By**: T11 (JwtService)

  **References**:
  - `novelflow-blueprint.md:523-524` — Application.kt entry point (where plugins are installed)
  - `novelflow-blueprint.md:658-661` — Plugin directory location
  - Ktor auth docs — `https://ktor.io/docs/authentication.html`

  **Acceptance Criteria**:
  - [ ] Auth plugin installed and configured
  - [ ] Valid JWT → request proceeds, principal available via `call.principal<UserPrincipal>()`
  - [ ] Invalid/missing JWT → 401 Unauthorized response
  - [ ] Expired JWT → 401 Unauthorized response

  **QA Scenarios**:
  ```
  Scenario: Authenticated request passes
    Tool: Bash (curl)
    Preconditions: Valid token from JwtService
    Steps:
      1. curl -X POST http://localhost:8080/graphql \
           -H "Authorization: Bearer <valid-token>" \
           -H "Content-Type: application/json" \
           -d '{"query":"{ novels { id title } }"}'
      2. Assert: HTTP 200
    Expected Result: Authenticated requests proceed normally
    Evidence: .omo/evidence/task-12-auth-pass.txt

  Scenario: Missing token returns 401
    Tool: Bash (curl)
    Steps:
      1. curl -X POST http://localhost:8080/graphql \
           -H "Content-Type: application/json" \
           -d '{"query":"{ novels { id title } }"}'
      2. Assert: HTTP 401
      3. Assert: response body contains "Unauthorized" or similar
    Expected Result: Unauthenticated requests rejected
    Evidence: .omo/evidence/task-12-auth-fail.txt
  ```

  **Commit**: YES (groups with Wave 1)
  - Message: `feat(auth): add Ktor JWT authentication plugin`
  - Files: `AuthPlugin.kt`, `UserPrincipal.kt`

- [x] 13. Auth GraphQL mutations (register + login resolver)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/resolver/AuthResolver.kt`:
    - `register(email: String, password: String): AuthPayload` — hash password (bcrypt), insert into `users` table, generate JWT, return token + user
    - `login(email: String, password: String): AuthPayload` — query user by email, verify bcrypt hash, generate JWT, return token + user
    - Validate email format, password length (min 8 chars)
    - Return GraphQL errors for: duplicate email, invalid credentials, validation failures
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/type/AuthTypes.kt`:
    - `data class AuthPayload(val token: String, val user: UserDto)`
    - `data class UserDto(val id: UUID, val email: String)`
    - `data class RegisterInput(val email: String, val password: String)`
    - `data class LoginInput(val email: String, val password: String)`
  - Add bcrypt dependency to infrastructure `build.gradle.kts` (or use `org.mindrot:jbcrypt`)

  **Must NOT do**:
  - Do NOT add email verification flow
  - Do NOT add password reset flow
  - Do NOT add session management — JWT only

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Standard auth mutations with bcrypt — well-defined inputs/outputs
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T11-T12)
  - **Parallel Group**: Wave 1 (with Tasks 9-12, 14)
  - **Blocks**: T36-T42 (API wiring registers these resolvers)
  - **Blocked By**: T4 (UsersTable), T6 (AuthConfig), T11 (JwtService)

  **References**:
  - `novelflow-blueprint.md:529-531` — Resolver pattern (NovelResolver as reference)
  - `novelflow-blueprint.md:339-347` — GraphQL mutation style
  - `novelflow-blueprint.md:364-367` — Input type pattern

  **Acceptance Criteria**:
  - [ ] `register` mutation creates user, returns JWT token
  - [ ] `login` mutation with correct credentials returns JWT token
  - [ ] Duplicate email returns GraphQL error "Email already registered"
  - [ ] Wrong password returns GraphQL error "Invalid credentials"
  - [ ] Password hash is bcrypt (not plaintext) in database

  **QA Scenarios**:
  ```
  Scenario: Register new user successfully
    Tool: Bash (curl)
    Steps:
      1. curl -X POST http://localhost:8080/graphql \
           -H "Content-Type: application/json" \
           -d '{"query":"mutation { register(input: {email: \"alice@test.com\", password: \"SecurePass1!\"}) { token user { id email } } }"}'
      2. Assert: HTTP 200, data.register.token is non-null JWT string
      3. Assert: data.register.user.email == "alice@test.com"
    Expected Result: User created, JWT returned
    Evidence: .omo/evidence/task-13-register-success.json

  Scenario: Register duplicate email rejected
    Tool: Bash (curl)
    Steps:
      1. Repeat register with same email "alice@test.com"
      2. Assert: response contains errors array
      3. Assert: errors[0].message contains "already registered" or "duplicate"
    Expected Result: Duplicate prevented with clear error
    Evidence: .omo/evidence/task-13-register-duplicate.json

  Scenario: Login with wrong password rejected
    Tool: Bash (curl)
    Steps:
      1. curl ... -d '{"query":"mutation { login(input: {email: \"alice@test.com\", password: \"WrongPass\"}) { token } }"}'
      2. Assert: errors array present
      3. Assert: errors[0].message contains "Invalid credentials"
    Expected Result: Wrong password produces error, no token leaked
    Evidence: .omo/evidence/task-13-login-fail.json
  ```

  **Commit**: YES (groups with Wave 1)
  - Message: `feat(auth): add register/login GraphQL mutations with bcrypt`
  - Files: `AuthResolver.kt`, `AuthTypes.kt`

- [x] 14. Frontend auth page scaffold (HTML/CSS only, no Apollo integration yet)

  **What to do**:
  - Create `src/app/login/page.tsx` — static form with email + password inputs, submit button (no-op), Tailwind styled card layout
  - Create `src/app/register/page.tsx` — static form with email + password + confirm inputs, submit button (no-op), Tailwind styled card layout
  - Add placeholder comments: `// Apollo mutation will be wired in T44`
  - These are visual shells — form submit handlers will be replaced by T44 after Apollo Client is set up
  - Create empty `src/graphql/mutations/` directory for future mutation files

  **Must NOT do**:
  - Do NOT import Apollo or call GraphQL mutations — Apollo Client doesn't exist yet
  - Do NOT add "forgot password", social login, or remember-me

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: Static Tailwind form layouts, no backend integration needed yet
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES
  - **Parallel Group**: Wave 1 (with Tasks 9-13)
  - **Blocks**: T44 (wires Apollo to these pages)
  - **Blocked By**: T5 (Next.js scaffold)

  **References**:
  - `novelflow-blueprint.md:676-702` — Frontend folder structure

  **Acceptance Criteria**:
  - [ ] Login page renders at `/login` with styled form (no backend call)
  - [ ] Register page renders at `/register` with styled form
  - [ ] Both pages link to each other

  **QA Scenarios**:
  ```
  Scenario: Auth pages render with static forms
    Tool: Playwright
    Steps:
      1. Navigate to http://localhost:3000/login
      2. Assert: email input visible (selector: input[type="email"])
      3. Assert: password input visible (selector: input[type="password"])
      4. Assert: submit button exists (selector: button[type="submit"])
      5. Click "Register here" link → assert navigated to /register
    Expected Result: Auth page shells rendered, ready for Apollo wiring in T44
    Evidence: .omo/evidence/task-14-auth-scaffold.png
  ```

  **Commit**: YES (groups with Wave 1)
  - Message: `feat(frontend): scaffold auth page shells (HTML/CSS only)`
  - Files: `login/page.tsx`, `register/page.tsx`

- [x] 15. Novel aggregate + NovelStatus enum + CharacterEntry value object

  **What to do**:
  - Create `domain/src/main/kotlin/dev/novelflow/domain/novel/NovelStatus.kt`:
    - `enum class NovelStatus { DRAFT, PUBLISHED, ARCHIVED }`
  - Create `domain/src/main/kotlin/dev/novelflow/domain/novel/CharacterEntry.kt`:
    - `data class CharacterEntry(val characterId: UUID, val name: String, val traits: List<String>, val isAlive: Boolean)`
  - Create `domain/src/main/kotlin/dev/novelflow/domain/novel/Novel.kt`:
    - Extends `Aggregate<NovelState>`
    - State: `data class NovelState(val id: UUID? = null, val title: String = "", val genre: String = "", val status: NovelStatus = DRAFT, val authorId: UUID? = null, val characters: List<CharacterEntry> = emptyList(), val chapterIds: List<UUID> = emptyList())`
    - `create(id, title, genre, authorId)` → validate title not empty → apply `NovelCreated`
    - `addCharacter(characterId, name, traits, backstory, speechStyle)` → validate not ARCHIVED, validate name unique → apply `CharacterCreated`
    - `killCharacter(characterId, killedInChapterId)` → validate character exists and isAlive=true → apply `CharacterKilled`
    - `addChapter(chapterId, title, activeCharacterIds, flashbackIds)` → validate status==DRAFT, validate each characterId (exists in novel, isAlive OR in flashbackIds), calculate `nextOrderIndex = chapterIds.size + 1` → apply `ChapterAdded`
    - `publish()` → validate chapterIds.isNotEmpty(), validate no chapter is GENERATING → apply `NovelPublished`
    - `archive()` → apply `NovelArchived`
    - `handleEvent()` implementation: `when(event)` for each event type updating `state`

  **Must NOT do**:
  - Do NOT perform database queries in the aggregate
  - Do NOT cross-aggregate validation beyond what's in CharacterEntry list
  - Do NOT import Exposed, Ktor, or any infrastructure modules

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Core domain aggregate with 6 invariants — correctness critical, edge cases in validation
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T16)
  - **Parallel Group**: Wave 2 (with Tasks 16-19)
  - **Blocks**: T20-T33 (all command handlers depend on Novel aggregate)
  - **Blocked By**: T9 (Aggregate base class)

  **References**:
  - `novelflow-blueprint.md:189-194` — Novel invariants (4 rules)
  - `novelflow-blueprint.md:426-432` — Novel aggregate class contract
  - `novelflow-blueprint.md:439` — CharacterEntry value object
  - `novelflow-blueprint.md:564-568` — Novel file paths

  **Acceptance Criteria**:
  - [ ] 6 command methods: create, addCharacter, killCharacter, addChapter, publish, archive
  - [ ] `create()` throws if title is blank
  - [ ] `addCharacter()` throws if status is ARCHIVED
  - [ ] `addCharacter()` throws if name already exists in CharacterEntry list
  - [ ] `killCharacter()` throws if character not found or already dead
  - [ ] `addChapter()` auto-calculates orderIndex from chapterIds.size + 1
  - [ ] `publish()` throws if chapterIds is empty
  - [ ] `handleEvent()` correctly updates state for all 6 event types

  **QA Scenarios**:
  ```
  Scenario: Novel full lifecycle via event replay
    Tool: Bash (gradle test)
    Steps:
      1. novel.create(id, "Test Novel", "Fantasy", authorId)
      2. novel.addCharacter(charId1, "Hero", ["brave"], null, null)
      3. novel.addChapter(chapId1, "Chapter 1", [charId1], [])
      4. novel.publish()
      5. Get uncommitted events → assert 4 events
      6. Reconstruct: new Novel().loadFromHistory(events)
      7. Assert: state.title == "Test Novel", state.status == PUBLISHED, state.characters.size == 1, state.chapterIds.size == 1
    Expected Result: Full novel lifecycle survives rehydration
    Evidence: .omo/evidence/task-15-lifecycle.txt

  Scenario: Invariant: cannot add chapter to ARCHIVED novel
    Tool: Bash (gradle test)
    Steps:
      1. Reconstruct novel from history with ARCHIVED status
      2. Call novel.addChapter(...)
      3. Assert: exception thrown with message containing "archived"
    Expected Result: Business rule enforced
    Evidence: .omo/evidence/task-15-archived-invariant.txt

  Scenario: Invariant: duplicate character name rejected
    Tool: Bash (gradle test)
    Steps:
      1. novel.addCharacter(charId1, "Alice", [], null, null)
      2. novel.addCharacter(charId2, "Alice", [], null, null)
      3. Assert: second call throws with message containing "duplicate" or "already exists"
    Expected Result: Name uniqueness enforced within novel
    Evidence: .omo/evidence/task-15-duplicate-name.txt
  ```

  **Commit**: YES (groups with Wave 2)
  - Message: `feat(domain): add Novel aggregate with all invariants and CharacterEntry`
  - Files: `Novel.kt`, `NovelStatus.kt`, `CharacterEntry.kt`

- [x] 16. Chapter aggregate + ChapterStatus enum

  **What to do**:
  - Create `domain/src/main/kotlin/dev/novelflow/domain/chapter/ChapterStatus.kt`:
    - `enum class ChapterStatus { PENDING, GENERATING, COMPLETED, FAILED }`
  - Create `domain/src/main/kotlin/dev/novelflow/domain/chapter/Chapter.kt`:
    - Extends `Aggregate<ChapterState>`
    - State: `data class ChapterState(val id: UUID? = null, val novelId: UUID? = null, val orderIndex: Int = 0, val title: String = "", val status: ChapterStatus = PENDING, val activeCharacterIds: List<UUID> = emptyList(), val flashbackCharacterIds: List<UUID> = emptyList(), val content: String? = null)`
    - `startGeneration(instruction)` → validate status != GENERATING → apply `ChapterGenerationStarted`
    - `completeGeneration(content, tokenCount)` → validate status == GENERATING → apply `ChapterGenerationCompleted`
    - `failGeneration(reason)` → apply `ChapterGenerationFailed`
    - `handleEvent()` implementation for ChapterAdded, ChapterGenerationStarted, ChapterGenerationCompleted, ChapterGenerationFailed

  **Must NOT do**:
  - Do NOT embed Novel validation logic in Chapter aggregate (cross-aggregate checks happen in application layer)
  - Do NOT store generation prompt in state (that's in the event data)

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Chapter aggregate with generation state machine transitions
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T15)
  - **Parallel Group**: Wave 2 (with Tasks 15, 17-19)
  - **Blocks**: T27-T28 (chapter command handlers)
  - **Blocked By**: T9 (Aggregate base class)

  **References**:
  - `novelflow-blueprint.md:200-205` — Chapter invariants (4 rules)
  - `novelflow-blueprint.md:434-437` — Chapter aggregate class contract
  - `novelflow-blueprint.md:569-571` — Chapter file paths

  **Acceptance Criteria**:
  - [ ] 3 command methods: startGeneration, completeGeneration, failGeneration
  - [ ] `startGeneration()` throws if status is GENERATING (prevent double-trigger)
  - [ ] `completeGeneration()` throws if status is not GENERATING
  - [ ] Content cannot be overwritten when status is COMPLETED (completeGeneration called on COMPLETED → throws)
  - [ ] `handleEvent()` correctly updates state for all chapter events

  **QA Scenarios**:
  ```
  Scenario: Chapter generation state machine
    Tool: Bash (gradle test)
    Steps:
      1. Reconstruct chapter from ChapterAdded event (status = PENDING)
      2. chapter.startGeneration("Write about the hero's journey")
      3. Assert: state.status == GENERATING
      4. chapter.completeGeneration("Once upon a time...", 150)
      5. Assert: state.status == COMPLETED, state.content == "Once upon a time..."
      6. Attempt chapter.completeGeneration("Overwrite!", 10) → assert throws (already COMPLETED)
    Expected Result: Valid state transitions enforced, COMPLETED is terminal for content writes
    Evidence: .omo/evidence/task-16-state-machine.txt

  Scenario: Double-trigger generation prevented
    Tool: Bash (gradle test)
    Steps:
      1. Reconstruct chapter with status = GENERATING
      2. Call chapter.startGeneration("Another instruction")
      3. Assert: exception thrown with message containing "already generating" or "GENERATING"
    Expected Result: Cannot trigger generation while already in progress
    Evidence: .omo/evidence/task-16-double-trigger.txt
  ```

  **Commit**: YES (groups with Wave 2)
  - Message: `feat(domain): add Chapter aggregate with generation state machine`
  - Files: `Chapter.kt`, `ChapterStatus.kt`

- [x] 17. All domain events (NovelEvents, CharacterEvents, ChapterEvents)

  **What to do**:
  - Create `domain/src/main/kotlin/dev/novelflow/domain/novel/NovelEvents.kt`:
    - `data class NovelCreated(val aggregateId: UUID, val title: String, val genre: String, val authorId: UUID, override val createdAt: Instant = Instant.now()) : Event`
    - `data class NovelPublished(val aggregateId: UUID, override val createdAt: Instant = Instant.now()) : Event`
    - `data class NovelArchived(val aggregateId: UUID, override val createdAt: Instant = Instant.now()) : Event`
  - Create `domain/src/main/kotlin/dev/novelflow/domain/character/CharacterEvents.kt`:
    - `data class CharacterCreated(val aggregateId: UUID, val characterId: UUID, val name: String, val traits: List<String>, val backstory: String?, val speechStyle: String?, override val createdAt: Instant = Instant.now()) : Event`
    - `data class CharacterKilled(val aggregateId: UUID, val characterId: UUID, val killedInChapterId: UUID, override val createdAt: Instant = Instant.now()) : Event`
  - Create `domain/src/main/kotlin/dev/novelflow/domain/chapter/ChapterEvents.kt`:
    - `data class ChapterAdded(val aggregateId: UUID, val chapterId: UUID, val novelId: UUID, val orderIndex: Int, val title: String, val activeCharacterIds: List<UUID>, val flashbackCharacterIds: List<UUID>, override val createdAt: Instant = Instant.now()) : Event`
    - `data class ChapterGenerationStarted(val aggregateId: UUID, val instruction: String, override val createdAt: Instant = Instant.now()) : Event`
    - `data class ChapterGenerationCompleted(val aggregateId: UUID, val content: String, val tokenCount: Int, override val createdAt: Instant = Instant.now()) : Event`
    - `data class ChapterGenerationFailed(val aggregateId: UUID, val reason: String, override val createdAt: Instant = Instant.now()) : Event`

  **Must NOT do**:
  - Do NOT add events beyond the 9 defined above
  - Do NOT add metadata fields (correlationId, causationId) — MVP simplicity

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Pure data classes implementing Event interface, no logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T18)
  - **Parallel Group**: Wave 2 (with Tasks 15-16, 18-19)
  - **Blocks**: T15-T16 (aggregates use these events), T20 (EventStore deserializes), T21 (projector handles)
  - **Blocked By**: T9 (Event interface)

  **Acceptance Criteria**:
  - [ ] 9 data classes across 3 files, all implement Event
  - [ ] Each event has `aggregateId`, `createdAt` (from Event interface)
  - [ ] Events carry all data needed to reconstruct aggregate state
  - [ ] `ChapterAdded` has `novelId` cross-reference

  **QA Scenarios**:
  ```
  Scenario: Events are serializable
    Tool: Bash (gradle test)
    Steps:
      1. Create NovelCreated event, serialize to JSON
      2. Deserialize back
      3. Assert: aggregateId, title, genre, authorId match original
    Expected Result: Events survive JSON round-trip (needed for EventStore JSONB)
    Evidence: .omo/evidence/task-17-event-serialization.txt

  Scenario: All events implement Event interface
    Tool: Bash (gradle test)
    Steps:
      1. Compile-time check: val e: Event = NovelCreated(...)
      2. Assert: all 9 event types are assignable to Event
    Expected Result: Type system enforces Event contract
    Evidence: .omo/evidence/task-17-event-interface.txt
  ```

  **Commit**: YES (groups with Wave 2)
  - Message: `feat(domain): define all 9 domain events (novel, character, chapter)`
  - Files: `NovelEvents.kt`, `CharacterEvents.kt`, `ChapterEvents.kt`

- [x] 18. Domain exceptions + Kotlin enums

  **What to do**:
  - Create `domain/src/main/kotlin/dev/novelflow/domain/common/DomainException.kt`:
    - `open class DomainException(message: String) : RuntimeException(message)`
    - `class InvalidNovelStatusException(status: NovelStatus, operation: String) : DomainException("Cannot $operation when novel is $status")`
    - `class InvalidChapterStatusException(status: ChapterStatus, operation: String) : DomainException("Cannot $operation when chapter is $status")`
    - `class CharacterAlreadyDeadException(characterId: UUID) : DomainException("Character $characterId is already dead")`
    - `class DuplicateCharacterNameException(name: String) : DomainException("Character '$name' already exists in this novel")`
    - `class EmptyChapterListException : DomainException("Novel must have at least one chapter to publish")`
  - Ensure `NovelStatus` and `ChapterStatus` enums (created in T15/T16) are in correct package paths with proper visibility

  **Must NOT do**:
  - Do NOT create technical exceptions (handled by es-core)
  - Do NOT import infrastructure or application modules

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Simple exception hierarchy and enum definitions
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T17)
  - **Parallel Group**: Wave 2 (with Tasks 15-17, 19)
  - **Blocks**: T24-T29 (command handlers throw these)
  - **Blocked By**: T15 (NovelStatus), T16 (ChapterStatus)

  **Acceptance Criteria**:
  - [ ] 5+ specific domain exception classes, all extending DomainException
  - [ ] Each exception carries meaningful message with contextual data
  - [ ] `NovelStatus` has 3 values: DRAFT, PUBLISHED, ARCHIVED
  - [ ] `ChapterStatus` has 4 values: PENDING, GENERATING, COMPLETED, FAILED

  **QA Scenarios**:
  ```
  Scenario: Exceptions carry descriptive messages
    Tool: Bash (gradle test)
    Steps:
      1. throw InvalidNovelStatusException(NovelStatus.ARCHIVED, "addChapter")
      2. Assert: message == "Cannot addChapter when novel is ARCHIVED"
      3. throw DuplicateCharacterNameException("Alice")
      4. Assert: message == "Character 'Alice' already exists in this novel"
    Expected Result: Exceptions provide clear failure context
    Evidence: .omo/evidence/task-18-exceptions.txt
  ```

  **Commit**: YES (groups with Wave 2)
  - Message: `feat(domain): add domain exceptions and status enums`
  - Files: `DomainException.kt`, enums in T15/T16 files

- [x] 19. Domain smoke tests (early validation — 5 lightweight checks, full suite in T50)

  **What to do**:
  - Create `domain/src/test/kotlin/dev/novelflow/domain/SmokeTest.kt`:
    - Test: Novel created → `NovelCreated` event emitted with correct title
    - Test: Blank title → exception thrown
    - Test: Chapter lifecycle: PENDING → GENERATING → COMPLETED transitions
    - Test: Cannot publish with 0 chapters
    - Test: Event replay restores Novel to expected state
  - These are lightweight early-validation tests (not the full invariant suite in T50)
  - Use in-memory fixtures only (no database)

  **Must NOT do**:
  - Do NOT write comprehensive invariant tests — those are in T50 (Wave 8)
  - Do NOT test infrastructure — aggregate behaviors only

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: 5 lightweight smoke tests — verify aggregates work before building handlers
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO
  - **Parallel Group**: Wave 2 (sequential after T15-T18)
  - **Blocks**: Nothing downstream
  - **Blocked By**: T15-T18

  **Acceptance Criteria**:
  - [ ] `gradle :domain:test --tests '*SmokeTest*'` passes with exactly 5 tests
  - [ ] Novel create + blank title rejection both pass
  - [ ] Chapter state machine transitions correct

  **QA Scenarios**:
  ```
  Scenario: Smoke tests pass as early validation
    Tool: Bash (gradle test)
    Steps:
      1. gradle :domain:test --tests '*SmokeTest*'
      2. Assert: BUILD SUCCESSFUL, 5 tests passed
    Expected Result: Aggregates behave correctly before command handlers are built
    Evidence: .omo/evidence/task-19-smoke-tests.txt
  ```

  **Commit**: YES (groups with Wave 2)
  - Message: `test(domain): add 5 smoke tests for early aggregate validation`
  - Files: `SmokeTest.kt`

- [x] 20. PostgresEventStore implementation

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/persistence/PostgresEventStore.kt`:
    - Implements `EventStore` interface
    - `saveEvents(aggregateId, events, expectedVersion)`:
      - Begin transaction
      - Check current version: `SELECT MAX(version) FROM events WHERE aggregate_id = ?`
      - If current version != expectedVersion → throw `ConcurrencyException`
      - Insert each event with sequential version (expectedVersion + 1, +2, ...)
      - Commit transaction
    - `getEventsForAggregate(aggregateId, fromVersion)`:
      - `SELECT * FROM events WHERE aggregate_id = ? AND version >= ? ORDER BY version ASC`
      - Deserialize `event_data` JSONB into correct Event subclass
      - Return `List<Event>`
    - `getEventsAfter(lastEventId)`:
      - `SELECT * FROM events WHERE created_at > (SELECT created_at FROM events WHERE id = ?) ORDER BY created_at ASC`
    - Implement event serialization/deserialization using kotlinx.serialization:
      - Store `event_type` discriminator + `event_data` as JSON
      - Deserialize by reading `event_type`, mapping to event class, parsing JSON

  **Must NOT do**:
  - Do NOT implement snapshot logic (no snapshot table interactions)
  - Do NOT bypass optimistic locking (always check version)

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Critical infrastructure — optimistic locking correctness, transaction boundaries, JSON serialization polymorphic dispatch
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO (depends on T21 completion? Actually independent)
  - **Parallel Group**: Wave 3 (with Tasks 21-23 — these can all run in parallel since they consume the same interfaces)
  - **Blocks**: T24-T33 (command handlers use EventStore)
  - **Blocked By**: T4 (EventsTable), T9-T10 (EventStore interface), T15-T17 (domain events for deserialization)

  **Acceptance Criteria**:
  - [ ] `saveEvents()` with correct expectedVersion → inserts all events atomically
  - [ ] `saveEvents()` with wrong expectedVersion → throws ConcurrencyException
  - [ ] `getEventsForAggregate()` returns events in version order
  - [ ] `getEventsAfter()` returns only events newer than lastEventId
  - [ ] Event deserialization correctly reconstructs all 9 event types

  **QA Scenarios**:
  ```
  Scenario: Save and load events round-trip
    Tool: Bash (gradle test, integration test)
    Preconditions: PostgreSQL running, migrations applied
    Steps:
      1. val events = listOf(NovelCreated(id, "Test", "Fantasy", authorId), NovelPublished(id))
      2. eventStore.saveEvents(id, events, expectedVersion = 0)
      3. val loaded = eventStore.getEventsForAggregate(id)
      4. Assert: loaded.size == 2, loaded[0] is NovelCreated, loaded[1] is NovelPublished
      5. Assert: loaded[0].title == "Test"
    Expected Result: Events survive save/load cycle with correct types and data
    Evidence: .omo/evidence/task-20-roundtrip.txt

  Scenario: ConcurrencyException on version conflict
    Tool: Bash (gradle test)
    Steps:
      1. Thread A: saveEvents(aggId, eventsA, expectedVersion=0) → success (versions 1,2)
      2. Thread B: saveEvents(aggId, eventsB, expectedVersion=0) → throws ConcurrencyException
      3. Assert: Thread B's events NOT persisted
    Expected Result: Optimistic locking prevents concurrent modification
    Evidence: .omo/evidence/task-20-concurrency.txt
  ```

  **Commit**: YES (groups with Wave 3)
  - Message: `feat(infra): implement PostgresEventStore with optimistic locking`
  - Files: `PostgresEventStore.kt`

- [x] 21. NovelProjector (all event handlers)

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/persistence/projector/NovelProjector.kt`:
    - Extends `Projector` with `projectorName = "novel-projector"`
    - `handleEvent(event: Event)`:
      - `NovelCreated` → INSERT into `novel_view` (id, title, genre, status=DRAFT, authorId, chapterCount=0)
      - `CharacterCreated` → INSERT into `character_view`; UPDATE `novel_view` (increment is irrelevant)
      - `CharacterKilled` → UPDATE `character_view` SET is_alive=false; note killed_in_chapter_id
      - `ChapterAdded` → INSERT into `chapter_view`; UPDATE `novel_view` SET chapter_count = chapter_count + 1
      - `ChapterGenerationStarted` → UPDATE `chapter_view` SET status='GENERATING'
      - `ChapterGenerationCompleted` → UPDATE `chapter_view` SET status='COMPLETED', content=event.content
      - `ChapterGenerationFailed` → UPDATE `chapter_view` SET status='FAILED'
      - `NovelPublished` → UPDATE `novel_view` SET status='PUBLISHED'
      - `NovelArchived` → UPDATE `novel_view` SET status='ARCHIVED'
    - Use Exposed DSL for all queries
    - Track offset via `ProjectorOffsetsTable` (INSERT/UPDATE projector_name with lastEventId)
    - Handle idempotency: if event already processed (check by event id), skip

  **Must NOT do**:
  - Do NOT put business logic in projector — only read model updates
  - Do NOT call other projectors or event stores

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Core read model projection — handles all 9 event types, idempotency, offset tracking
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T22-T23)
  - **Parallel Group**: Wave 3 (with Tasks 20, 22-23)
  - **Blocks**: T24-T33 (read models used by query handlers and ContextBuilder)
  - **Blocked By**: T4 (table definitions), T10 (Projector base), T17 (events), T20 (EventStore)

  **Acceptance Criteria**:
  - [ ] Handles all 9 event types in the `when` expression
  - [ ] `NovelCreated` → novel_view has row with correct data
  - [ ] `ChapterAdded` → chapter_view has row, novel_view chapter_count incremented
  - [ ] `ChapterGenerationCompleted` → chapter status + content updated
  - [ ] Offset updated after each batch of events processed

  **QA Scenarios**:
  ```
  Scenario: Full projection from events
    Tool: Bash (gradle test, integration test)
    Preconditions: PostgreSQL running with empty read model tables
    Steps:
      1. Save events: NovelCreated, CharacterCreated, ChapterAdded, ChapterGenerationStarted, ChapterGenerationCompleted
      2. Run NovelProjector.start() for one polling cycle
      3. Query novel_view: assert title, genre, status, chapterCount=1
      4. Query character_view: assert 1 row, name matches, isAlive=true
      5. Query chapter_view: assert status=COMPLETED, content matches
    Expected Result: Read models reflect all applied events
    Evidence: .omo/evidence/task-21-projection.txt

  Scenario: Projector idempotency
    Tool: Bash (gradle test)
    Steps:
      1. Save 3 events, run projector (processes all 3)
      2. Run projector again (no new events) — no duplicate inserts
      3. Query novel_view: assert still exactly 1 row
    Expected Result: Reprocessing same events does not duplicate read model data
    Evidence: .omo/evidence/task-21-idempotent.txt
  ```

  **Commit**: YES (groups with Wave 3)
  - Message: `feat(infra): implement NovelProjector for all 9 event types`
  - Files: `NovelProjector.kt`

- [x] 22. PostgresNovelReadRepository

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/persistence/repository/PostgresNovelReadRepository.kt`:
    - Implements `NovelReadRepository` port interface (defined in T24)
    - `findById(id: UUID): NovelReadModel?` — SELECT from novel_view WHERE id = ?
    - `findByAuthorId(authorId: UUID, first: Int, after: String?): NovelReadModelPage` — cursor pagination: `SELECT * FROM novel_view WHERE author_id = ? AND created_at < ? ORDER BY created_at DESC LIMIT ?`
    - `findCharacterById(characterId: UUID): CharacterReadModel?`
    - `findCharactersByNovelId(novelId: UUID): List<CharacterReadModel>`
    - Map Exposed result rows to `NovelReadModel`, `CharacterReadModel` data classes
  - Define read model data classes (create alongside or in application if not done yet):
    - `data class NovelReadModel(val id: UUID, val title: String, val genre: String, val status: String, val authorId: UUID, val chapterCount: Int, val createdAt: Instant, val updatedAt: Instant)`
    - `data class NovelReadModelPage(val items: List<NovelReadModel>, val hasMore: Boolean, val endCursor: String?)`
    - `data class CharacterReadModel(val id: UUID, val novelId: UUID, val name: String, val traits: List<String>, val backstory: String?, val speechStyle: String?, val isAlive: Boolean)`

  **Must NOT do**:
  - Do NOT query EventStore directly — read from read model tables only
  - Do NOT use Exposed DAO — raw DSL queries

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Simple SQL queries mapped to data classes
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T21, T23)
  - **Parallel Group**: Wave 3 (with Tasks 20-21, 23)
  - **Blocks**: T24 (port interface is referenced by application)
  - **Blocked By**: T4 (tables defined), T24 (port interface defined first — architectural dependency; but implementation can be written knowing the contract)

  **Acceptance Criteria**:
  - [ ] `findById()` returns novel or null
  - [ ] `findByAuthorId()` with pagination returns correct page with cursor
  - [ ] `findCharactersByNovelId()` returns all characters for a novel
  - [ ] Cursor pagination: next page starts after the last item's cursor

  **QA Scenarios**:
  ```
  Scenario: Query novels for author with pagination
    Tool: Bash (gradle test, integration test)
    Preconditions: 5 novels in novel_view for authorId=UUID1
    Steps:
      1. val page1 = repo.findByAuthorId(UUID1, first=3, after=null)
      2. Assert: page1.items.size == 3, page1.hasMore == true
      3. val page2 = repo.findByAuthorId(UUID1, first=3, after=page1.endCursor)
      4. Assert: page2.items.size == 2, page2.hasMore == false
      5. Assert: no overlap between page1 and page2 item IDs
    Expected Result: Cursor pagination correctly pages through results
    Evidence: .omo/evidence/task-22-pagination.txt

  Scenario: Query non-existent novel returns null
    Tool: Bash (gradle test)
    Steps:
      1. val result = repo.findById(UUID.randomUUID())
      2. Assert: result == null
    Expected Result: Graceful null for missing entities
    Evidence: .omo/evidence/task-22-null.txt
  ```

  **Commit**: YES (groups with Wave 3)
  - Message: `feat(infra): implement PostgresNovelReadRepository with cursor pagination`
  - Files: `PostgresNovelReadRepository.kt`, read model classes

- [x] 23. PostgresChapterReadRepository

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/persistence/repository/PostgresChapterReadRepository.kt`:
    - Implements `ChapterReadRepository` port interface (defined in T24)
    - `findById(chapterId: UUID): ChapterReadModel?` — SELECT from chapter_view
    - `findByNovelId(novelId: UUID): List<ChapterReadModel>` — SELECT ORDER BY order_index ASC
    - `findSummariesByNovelId(novelId: UUID): List<NovelSummaryReadModel>` — SELECT from novel_summary_view
    - Map rows to read model data classes
  - Define:
    - `data class ChapterReadModel(val id: UUID, val novelId: UUID, val orderIndex: Int, val title: String, val content: String?, val status: String, val summary: String?, val isSummarized: Boolean)`
    - `data class NovelSummaryReadModel(val id: UUID, val novelId: UUID, val fromChapter: Int, val toChapter: Int, val summaryText: String, val createdAt: Instant)`

  **Must NOT do**:
  - Do NOT query EventStore — read model only

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Simple read queries against chapter_view and novel_summary_view
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T21-T22)
  - **Parallel Group**: Wave 3 (with Tasks 20-22)
  - **Blocks**: T30 (ContextBuilder), T33 (query handlers)
  - **Blocked By**: T4 (tables), T24 (port interface contract)

  **Acceptance Criteria**:
  - [ ] `findByNovelId()` returns chapters ordered by orderIndex ASC
  - [ ] `findSummariesByNovelId()` returns all summary records

  **QA Scenarios**:
  ```
  Scenario: Chapters ordered by orderIndex
    Tool: Bash (gradle test, integration test)
    Preconditions: 3 chapters in chapter_view with orderIndex 1, 2, 3
    Steps:
      1. val chapters = repo.findByNovelId(novelId)
      2. Assert: chapters.size == 3
      3. Assert: chapters[0].orderIndex == 1, chapters[1].orderIndex == 2, chapters[2].orderIndex == 3
    Expected Result: Chapters returned in correct reading order
    Evidence: .omo/evidence/task-23-order.txt
  ```

  **Commit**: YES (groups with Wave 3)
  - Message: `feat(infra): implement PostgresChapterReadRepository`
  - Files: `PostgresChapterReadRepository.kt`, `ChapterReadModel.kt`, `NovelSummaryReadModel.kt`

- [x] 24. Read model classes + Port interfaces (application layer foundation)

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/readmodel/` directory with all read model classes:
    - `NovelReadModel`, `NovelReadModelPage`, `CharacterReadModel`, `ChapterReadModel`, `NovelSummaryReadModel` (move from T22/T23 if already created there — or define centrally here)
  - Create `application/src/main/kotlin/dev/novelflow/application/port/` with all port interfaces:
    - `interface NovelReadRepository` with `findById`, `findByAuthorId`, `findCharacterById`, `findCharactersByNovelId`
    - `interface ChapterReadRepository` with `findById`, `findByNovelId`, `findSummariesByNovelId`
    - `interface AIClient` with `suspend fun generateChapter(request: ChapterGenerationRequest): Flow<String>` (streaming)
    - `interface EventPublisher` with `suspend fun publish(event: Event)`
  - Define request/response types:
    - `data class ChapterGenerationRequest(val chapterId: UUID, val novelTitle: String, val genre: String, val characters: List<CharacterContext>, val previousChapterSummaries: List<String>, val instruction: String, val wordCount: Int)`
    - `data class CharacterContext(val name: String, val traits: String, val backstory: String?, val speechStyle: String?)`

  **Must NOT do**:
  - Do NOT implement any interfaces here — interfaces only
  - Do NOT import infrastructure modules

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Interface definitions and data classes — no implementation
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T25-T29)
  - **Parallel Group**: Wave 4 (with Tasks 25-33 — T24 must be partially done first for T25-T29 to reference port interfaces, but effectively parallel if contracts are agreed upon)
  - **Blocks**: T22-T23 (implement these interfaces), T30-T33 (consume these interfaces)
  - **Blocked By**: T17 (domain events referenced in port types)

  **Acceptance Criteria**:
  - [ ] 4 port interfaces defined (NovelReadRepository, ChapterReadRepository, AIClient, EventPublisher)
  - [ ] Read model data classes match the column structure of their respective tables
  - [ ] `ChapterGenerationRequest` contains all fields needed for AI prompt construction
  - [ ] `AIClient.generateChapter()` returns `Flow<String>` for streaming

  **QA Scenarios**:
  ```
  Scenario: Interfaces compile without implementation
    Tool: Bash (gradle build)
    Steps:
      1. cd novelflow-backend && gradle :application:build
      2. Assert: compilation succeeds (no missing references)
    Expected Result: Port interfaces are self-contained, no circular deps
    Evidence: .omo/evidence/task-24-interfaces.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): define read models, port interfaces, and request types`
  - Files: `readmodel/*.kt`, `port/*.kt`

- [x] 25. CreateNovelCommand + Handler

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/command/novel/CreateNovelCommand.kt`:
    - `data class CreateNovelCommand(val novelId: UUID, val title: String, val genre: String, val authorId: UUID)`
  - Create `application/src/main/kotlin/dev/novelflow/application/command/novel/CreateNovelHandler.kt`:
    - Implements `CommandHandler<CreateNovelCommand>`
    - `handle(command)`: create new `Novel` aggregate, call `novel.create(command.novelId, command.title, command.genre, command.authorId)`, get uncommitted events, call `eventStore.saveEvents(novelId, events, expectedVersion=0)`, publish events via `eventPublisher`
    - Return `command.novelId`
    - Wrap in try/catch: ConcurrencyException → retry once (reload and re-apply), DomainException → rethrow as is

  **Must NOT do**:
  - Do NOT manually insert into read models — projector handles that

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Straightforward command handler pattern — load aggregate, call method, save events
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T26-T29)
  - **Parallel Group**: Wave 4 (with Tasks 24, 26-33)
  - **Blocks**: T38 (NovelResolver uses this handler)
  - **Blocked By**: T15 (Novel aggregate), T20 (EventStore), T35 (EventPublisher)

  **Acceptance Criteria**:
  - [ ] Handler creates novel aggregate, saves 1 NovelCreated event
  - [ ] Returns novelId on success
  - [ ] Throws on blank title (from aggregate invariant)
  - [ ] Registers with CommandBus under CreateNovelCommand type

  **QA Scenarios**:
  ```
  Scenario: Create novel successfully
    Tool: Bash (gradle test, integration test)
    Steps:
      1. Dispatch CreateNovelCommand(novelId, "The Crystal Veil", "Fantasy", authorId)
      2. Assert: returns novelId
      3. Query eventStore.getEventsForAggregate(novelId) → assert 1 NovelCreated event
      4. Assert: event.title == "The Crystal Veil"
    Expected Result: Novel aggregate created, event persisted
    Evidence: .omo/evidence/task-25-create-novel.txt

  Scenario: Blank title rejected
    Tool: Bash (gradle test)
    Steps:
      1. Dispatch CreateNovelCommand(id, "", "Fantasy", authorId)
      2. Assert: exception thrown
    Expected Result: Domain invariant enforced through handler
    Evidence: .omo/evidence/task-25-blank-title.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add CreateNovelCommand and handler`
  - Files: `CreateNovelCommand.kt`, `CreateNovelHandler.kt`

- [x] 26. AddCharacterCommand + Handler + KillCharacterHandler

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/command/character/AddCharacterCommand.kt`:
    - `data class AddCharacterCommand(val novelId: UUID, val characterId: UUID, val name: String, val traits: List<String>, val backstory: String?, val speechStyle: String?)`
  - Create `AddCharacterHandler.kt`:
    - Load Novel aggregate from EventStore, call `novel.addCharacter(...)`, get uncommitted events, saveEvents with expectedVersion from loaded events' max version, publish events
    - Handle ConcurrencyException: reload aggregate, retry once
  - Create `KillCharacterCommand.kt`:
    - `data class KillCharacterCommand(val novelId: UUID, val characterId: UUID, val killedInChapterId: UUID)`
  - Create `KillCharacterHandler.kt`:
    - Load Novel aggregate, validate character exists and is alive, call `novel.killCharacter(...)`, saveEvents, publish
    - Return success indicator

  **Must NOT do**:
  - Do NOT query read models for aggregate state — always load from events

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Two related handlers with cross-aggregate validation concerns
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T25, T27-T29)
  - **Parallel Group**: Wave 4 (with Tasks 24-25, 27-33)
  - **Blocks**: T38 (resolver)
  - **Blocked By**: T15 (Novel aggregate), T20 (EventStore), T35 (EventPublisher)

  **Acceptance Criteria**:
  - [ ] AddCharacter creates CharacterCreated event with all data
  - [ ] KillCharacter creates CharacterKilled event
  - [ ] Duplicate name → domain exception propagated
  - [ ] Kill already dead character → domain exception propagated
  - [ ] ConcurrencyException → retry once

  **QA Scenarios**:
  ```
  Scenario: Add character to novel
    Tool: Bash (gradle test)
    Steps:
      1. Create novel first (T25)
      2. Dispatch AddCharacterCommand(novelId, charId, "Elena", ["brave", "curious"], "Orphan from the East", "Speaks in riddles")
      3. Load events for novel → assert CharacterCreated event present
      4. Assert: CharacterCreated.name == "Elena", traits == ["brave", "curious"]
    Expected Result: Character added to novel aggregate, event stored
    Evidence: .omo/evidence/task-26-add-character.txt

  Scenario: Kill character succeeds
    Tool: Bash (gradle test)
    Preconditions: Character "Elena" exists and is alive
    Steps:
      1. Dispatch KillCharacterCommand(novelId, elenaId, chapterId)
      2. Load events → assert CharacterKilled event with correct characterId
    Expected Result: Character killed event persisted
    Evidence: .omo/evidence/task-26-kill-character.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add AddCharacter and KillCharacter command handlers`
  - Files: `AddCharacterCommand.kt`, `AddCharacterHandler.kt`, `KillCharacterCommand.kt`, `KillCharacterHandler.kt`

- [x] 27. AddChapterCommand + Handler

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/command/chapter/AddChapterCommand.kt`:
    - `data class AddChapterCommand(val chapterId: UUID, val novelId: UUID, val title: String, val activeCharacterIds: List<UUID>, val flashbackCharacterIds: List<UUID>)`
  - Create `AddChapterHandler.kt`:
    - Load Novel aggregate from EventStore
    - Validate activeCharacterIds: each character must exist in novel AND (isAlive=true OR in flashbackIds)
    - Call `novel.addChapter(chapterId, title, activeCharacterIds, flashbackIds)`
    - Save events, publish
    - Load (or create new) Chapter aggregate, apply `ChapterAdded` event (from novel's uncommitted events), save to EventStore
  - Register handlers in CommandBus

  **Must NOT do**:
  - Do NOT skip character validation — all activeCharacterIds and flashbackIds must be verified against novel's CharacterEntry list

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Cross-aggregate validation (character alive check), creates events on TWO aggregates (Novel and Chapter)
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T25-T26, T28-T29)
  - **Parallel Group**: Wave 4 (with Tasks 24-26, 28-33)
  - **Blocks**: T39 (ChapterResolver)
  - **Blocked By**: T15 (Novel), T16 (Chapter), T20 (EventStore), T35 (EventPublisher)

  **Acceptance Criteria**:
  - [ ] Handler creates ChapterAdded event on Novel aggregate AND ChapterAdded event on Chapter aggregate
  - [ ] Invalid characterId (not in novel) → exception
  - [ ] Dead character not in flashbackIds → exception
  - [ ] Chapter orderIndex auto-calculated correctly

  **QA Scenarios**:
  ```
  Scenario: Add chapter with valid characters
    Tool: Bash (gradle test)
    Preconditions: Novel with character "Elena" (alive) and "Ghost" (dead)
    Steps:
      1. Dispatch AddChapterCommand(chapId, novelId, "The Beginning", activeCharIds=[elenaId], flashbackIds=[ghostId])
      2. Assert: Novel events contain ChapterAdded with orderIndex=1
      3. Assert: Chapter aggregate events contain ChapterAdded (independent aggregate)
      4. Assert: flashbackIds includes ghostId (dead character in flashback is OK)
    Expected Result: Chapter created across both aggregates
    Evidence: .omo/evidence/task-27-add-chapter.txt

  Scenario: Dead character in activeCharacterIds rejected
    Tool: Bash (gradle test)
    Steps:
      1. Dispatch AddChapterCommand with activeCharIds containing ghostId (dead), NOT in flashbackIds
      2. Assert: exception thrown, message mentions dead character
    Expected Result: Dead characters cannot be active unless in flashbacks
    Evidence: .omo/evidence/task-27-dead-active.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add AddChapterCommand handler with cross-aggregate validation`
  - Files: `AddChapterCommand.kt`, `AddChapterHandler.kt`

- [x] 28. GenerateChapterCommand + Handler

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/command/chapter/GenerateChapterCommand.kt`:
    - `data class GenerateChapterCommand(val chapterId: UUID, val novelId: UUID, val instruction: String, val requestedBy: UUID)`
  - Create `GenerateChapterHandler.kt`:
    - Load Chapter aggregate → call `chapter.startGeneration(instruction)` → save events
    - Return immediately with "Generation started" (do NOT wait for AI)
    - Call `chapterGenerationPipeline.generate(command)` as async coroutine (launch in CoroutineScope)
    - Pipeline uses: ContextBuilder to build prompt, AIClient to stream, saves completion/failure events on Chapter aggregate
    - On failure: save `ChapterGenerationFailed` event with error reason
    - Publish events via EventPublisher for subscription to pick up

  **Must NOT do**:
  - Do NOT block the HTTP response waiting for AI — launch async
  - Do NOT auto-retry on AI failure

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Async orchestration between handler and AI pipeline, careful coroutine scope management
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T25-T27, T29)
  - **Parallel Group**: Wave 4 (with Tasks 24-27, 29-33)
  - **Blocks**: T40 (subscription delivers generation updates)
  - **Blocked By**: T16 (Chapter), T20 (EventStore), T30 (ContextBuilder), T31 (AIGenerationPipeline)

  **Acceptance Criteria**:
  - [ ] Handler starts generation and returns immediately (non-blocking)
  - [ ] Chapter status changed to GENERATING (event persisted)
  - [ ] If chapter already GENERATING → throws from aggregate
  - [ ] Async pipeline saves completion/failure events

  **QA Scenarios**:
  ```
  Scenario: Generate chapter starts async
    Tool: Bash (gradle test)
    Steps:
      1. Dispatch GenerateChapterCommand(chapId, novelId, "Write about the discovery", authorId)
      2. Assert: returns immediately with "Generation started"
      3. Query chapter events → assert ChapterGenerationStarted present
      4. Wait (with timeout) for ChapterGenerationCompleted or ChapterGenerationFailed
      5. Assert: eventually either completed or failed event exists
    Expected Result: Async generation pipeline runs to completion
    Evidence: .omo/evidence/task-28-generate-async.txt

  Scenario: Double-trigger prevented
    Tool: Bash (gradle test)
    Preconditions: Chapter is GENERATING
    Steps:
      1. Dispatch second GenerateChapterCommand
      2. Assert: exception thrown (cannot start generation while GENERATING)
    Expected Result: Aggregate invariant prevents concurrent generation
    Evidence: .omo/evidence/task-28-double-trigger.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add GenerateChapterCommand with async AI pipeline`
  - Files: `GenerateChapterCommand.kt`, `GenerateChapterHandler.kt`

- [x] 29. PublishNovelCommand + Handler + ArchiveNovelHandler

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/command/novel/PublishNovelCommand.kt`:
    - `data class PublishNovelCommand(val novelId: UUID, val requestedBy: UUID)`
  - Create `PublishNovelHandler.kt`:
    - Load Novel aggregate, call `novel.publish()`, save events, publish
    - Validate: authorId matches requestedBy (auth check)
  - Create `application/src/main/kotlin/dev/novelflow/application/command/novel/ArchiveNovelCommand.kt`:
    - `data class ArchiveNovelCommand(val novelId: UUID, val requestedBy: UUID)`
  - Create `ArchiveNovelHandler.kt`:
    - Load Novel, call `novel.archive()`, save events, publish

  **Must NOT do**:
  - Do NOT add unpublish logic (that's a separate flow if needed)

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Simple command handlers with auth check, straightforward aggregate calls
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T25-T28)
  - **Parallel Group**: Wave 4 (with Tasks 24-28, 30-33)
  - **Blocks**: T38 (resolver)
  - **Blocked By**: T15 (Novel), T20 (EventStore), T35 (EventPublisher)

  **Acceptance Criteria**:
  - [ ] Publish handler: novel status → PUBLISHED, event saved
  - [ ] Publish with 0 chapters → exception (from aggregate invariant)
  - [ ] Archive handler: novel status → ARCHIVED, event saved
  - [ ] Auth check: wrong authorId → throws

  **QA Scenarios**:
  ```
  Scenario: Publish novel successfully
    Tool: Bash (gradle test)
    Preconditions: Novel with 1+ chapters
    Steps:
      1. Dispatch PublishNovelCommand(novelId, authorId)
      2. Load events → assert NovelPublished event exists
    Expected Result: Novel transitions to PUBLISHED
    Evidence: .omo/evidence/task-29-publish.txt

  Scenario: Publish with 0 chapters rejected
    Tool: Bash (gradle test)
    Preconditions: Novel with 0 chapters
    Steps:
      1. Dispatch PublishNovelCommand(novelId, authorId)
      2. Assert: EmptyChapterListException thrown
    Expected Result: Business rule enforced
    Evidence: .omo/evidence/task-29-publish-no-chapters.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add Publish and Archive novel command handlers`
  - Files: `PublishNovelCommand.kt`, `PublishNovelHandler.kt`, `ArchiveNovelCommand.kt`, `ArchiveNovelHandler.kt`

- [x] 30. ContextBuilder (prompt assembly from read models)

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/ai/ContextBuilder.kt`:
    - `suspend fun buildRequest(command: GenerateChapterCommand, novelReadRepo: NovelReadRepository, chapterReadRepo: ChapterReadRepository): ChapterGenerationRequest`
    - Load `NovelReadModel` via `novelReadRepo.findById(command.novelId)` — get title, genre
    - Load all characters for novel → build `List<CharacterContext>` with name, traits, backstory, speechStyle
    - Load previous chapter summaries (summarized chapters only, via `chapterReadRepo.findSummariesByNovelId()`)
    - Load novel-level summaries (from `novel_summary_view`)
    - Assemble into `ChapterGenerationRequest`: chapterId, novelTitle, genre, characters list, previousChapterSummaries, instruction, wordCount (default 2000)
    - Return populated request

  **Must NOT do**:
  - Do NOT call AI directly — this only builds the request
  - Do NOT query EventStore (use read model repos)

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Orchestrates multiple read model queries to assemble complex AI prompt context
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T31-T32)
  - **Parallel Group**: Wave 4 (with Tasks 24-29, 31-33)
  - **Blocks**: T28 (GenerateChapterHandler), T31 (AIGenerationPipeline)
  - **Blocked By**: T22-T23 (read repositories), T24 (ChapterGenerationRequest type)

  **Acceptance Criteria**:
  - [ ] `buildRequest()` returns populated `ChapterGenerationRequest`
  - [ ] Character list includes all characters for the novel
  - [ ] Previous summaries include only summarized chapters
  - [ ] Novel title and genre included in request

  **QA Scenarios**:
  ```
  Scenario: Context built with all required data
    Tool: Bash (gradle test)
    Preconditions: Novel with 2 characters, 5 chapters (3 summarized)
    Steps:
      1. val request = contextBuilder.buildRequest(command, novelRepo, chapterRepo)
      2. Assert: request.novelTitle is non-null
      3. Assert: request.characters.size == 2
      4. Assert: request.previousChapterSummaries.size == 3
    Expected Result: Full context assembled from read models
    Evidence: .omo/evidence/task-30-context.txt

  Scenario: Empty novel (no chapters, no summaries) handled gracefully
    Tool: Bash (gradle test)
    Preconditions: Novel with 0 chapters
    Steps:
      1. val request = contextBuilder.buildRequest(command, novelRepo, chapterRepo)
      2. Assert: request.previousChapterSummaries is empty
      3. Assert: request.characters.size >= 0
    Expected Result: No crash on empty state
    Evidence: .omo/evidence/task-30-empty-novel.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add ContextBuilder for AI prompt assembly`
  - Files: `ContextBuilder.kt`

- [x] 31. AIGenerationPipeline (async coroutine + streaming)

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/ai/AIGenerationPipeline.kt`:
    - `suspend fun generate(command: GenerateChapterCommand, eventStore: EventStore, aiClient: AIClient, contextBuilder: ContextBuilder, novelRepo: NovelReadRepository, chapterRepo: ChapterReadRepository, eventPublisher: EventPublisher, scope: CoroutineScope)`
    - Steps:
      1. Build request via `contextBuilder.buildRequest()`
      2. Call `aiClient.generateChapter(request)` → returns `Flow<String>` (streaming chunks)
      3. Collect chunks into `StringBuilder`, publish each chunk via `eventPublisher` (for subscription)
      4. On flow completion: load Chapter aggregate, call `chapter.completeGeneration(fullContent, tokenCount)`, save events
      5. Check if summarization needed: if `chapterRepo.findByNovelId().count { it.isSummarized } % 5 == 0` → trigger SummarizationJob
      6. Catch exceptions → load Chapter aggregate, call `chapter.failGeneration(reason)`, save events
      7. Publish completion/failure events via eventPublisher for subscription broadcast
    - Use `coroutineScope { launch { } }` for async execution
    - Propagate cancellation: if coroutine is cancelled, stop collecting AI stream

  **Must NOT do**:
  - Do NOT auto-retry on AI failure
  - Do NOT block the calling thread — always asynchronous

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Complex async orchestration — streaming collection, event publishing, summarization trigger, cancellation propagation, error recovery
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO (depends on T30, T32 for composition)
  - **Parallel Group**: Wave 4 (sequential after T30 — ContextBuilder must exist)
  - **Blocks**: T28 (GenerateChapterHandler calls this)
  - **Blocked By**: T24 (AIClient port), T30 (ContextBuilder), T32 (SummarizationJob)

  **Acceptance Criteria**:
  - [ ] Pipeline runs asynchronously, returns immediately to caller
  - [ ] Streaming chunks collected and published as events
  - [ ] On completion: Chapter status → COMPLETED with content
  - [ ] On failure: Chapter status → FAILED with reason
  - [ ] Every 5th chapter triggers summarization
  - [ ] Cancellation propagates to AI stream

  **QA Scenarios**:
  ```
  Scenario: Pipeline completes chapter successfully
    Tool: Bash (gradle test, mock AIClient)
    Preconditions: Mock AIClient returns 3-chunk flow: ["Once", " upon", " a time"]
    Steps:
      1. Launch pipeline.generate(command, ...)
      2. Wait for chapter events → assert ChapterGenerationCompleted
      3. Assert: full content == "Once upon a time"
    Expected Result: AI stream fully collected and persisted as chapter content
    Evidence: .omo/evidence/task-31-pipeline-complete.txt

  Scenario: Pipeline handles AI failure gracefully
    Tool: Bash (gradle test)
    Preconditions: Mock AIClient throws after 1 chunk
    Steps:
      1. Launch pipeline.generate()
      2. Wait → assert ChapterGenerationFailed event
      3. Assert: event.reason is non-empty
      4. Assert: chapter status is FAILED (not stuck on GENERATING)
    Expected Result: Failure captured, chapter not left in inconsistent state
    Evidence: .omo/evidence/task-31-pipeline-fail.txt

  Scenario: 5th chapter triggers summarization
    Tool: Bash (gradle test)
    Preconditions: 4 completed chapters, this is the 5th
    Steps:
      1. Generate chapter 5 via pipeline
      2. Assert: SummarizationJob was invoked (check for summary event or log)
    Expected Result: Auto-summarization triggered on chapter milestone
    Evidence: .omo/evidence/task-31-summarize-trigger.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add AIGenerationPipeline with async streaming and summarization trigger`
  - Files: `AIGenerationPipeline.kt`

- [x] 32. SummarizationJob (every 5 chapters)

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/ai/SummarizationJob.kt`:
    - `suspend fun summarize(novelId: UUID, chapterReadRepo: ChapterReadRepository, aiClient: AIClient, eventStore: EventStore)` — triggered when `completedChapterCount % 5 == 0`
    - Query all completed chapters for the novel (ordered by orderIndex)
    - Build summarization prompt: "Summarize the following chapters of the novel [title]. Here are the chapter summaries so far: [existing summaries]. New chapters to include: [last 5 chapter contents]"
    - Call `aiClient.generateChapter()` (non-streaming mode, or collect flow to completion) with summarization prompt
    - Store summary in a `NovelSummaryView` record (need to define tablet and insert logic)
    - Update `chapter_view`: mark the 5 chapters as `is_summarized = true`

  **Must NOT do**:
  - Do NOT block the main generation pipeline — launch as separate async task

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Multi-step orchestration — query chapters, prompt assembly, AI call, summary persistence
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO (depends on T30 for prompt patterns)
  - **Parallel Group**: Wave 4 (sequential after T30)
  - **Blocks**: T31 (called by pipeline)
  - **Blocked By**: T23 (chapter read repo), T24 (AIClient port)

  **Acceptance Criteria**:
  - [ ] Summarizes last 5 chapters (or first 5, then next 5, etc.)
  - [ ] Summary stored in novel_summary_view table
  - [ ] Chapters marked is_summarized = true after summary
  - [ ] Handles less than 5 chapters (do nothing)

  **QA Scenarios**:
  ```
  Scenario: Summarization creates summary record
    Tool: Bash (gradle test, mock AIClient)
    Preconditions: 5 completed chapters for a novel, mock AI returns "Summary of chapters 1-5"
    Steps:
      1. Call summarizationJob.summarize(novelId, ...)
      2. Query novel_summary_view → assert 1 row
      3. Assert: summary_text contains "Summary of chapters 1-5"
      4. Query chapter_view → assert all 5 chapters have is_summarized=true
    Expected Result: Summary created, chapters marked as summarized
    Evidence: .omo/evidence/task-32-summarize.txt

  Scenario: Less than 5 chapters → no action
    Tool: Bash (gradle test)
    Preconditions: 3 completed chapters (not a multiple of 5)
    Steps:
      1. Call summarizationJob.summarize(novelId, ...)
      2. Assert: no summary record created
    Expected Result: Summarization only triggers on chapter multiples of 5
    Evidence: .omo/evidence/task-32-no-trigger.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add SummarizationJob for every-5-chapter auto-summary`
  - Files: `SummarizationJob.kt`

- [x] 33. All query handlers (GetNovel, ListNovels, GetChapter, GetEventLog)

  **What to do**:
  - Create `application/src/main/kotlin/dev/novelflow/application/query/` directory
  - `GetNovelQuery.kt` + `GetNovelHandler.kt`:
    - `data class GetNovelQuery(val novelId: UUID, val requestedBy: UUID)`
    - Handler: load from `NovelReadRepository.findById()`, verify `authorId == requestedBy` (scope isolation), return `NovelReadModel`
  - `ListNovelsQuery.kt` + `ListNovelsHandler.kt`:
    - `data class ListNovelsQuery(val requestedBy: UUID, val first: Int = 10, val cursor: String?)`
    - Handler: `novelReadRepo.findByAuthorId(requestedBy, first, cursor)` → return `NovelReadModelPage` (automatically scoped to author)
  - `GetChapterQuery.kt` + `GetChapterHandler.kt`:
    - Handler: load from `ChapterReadRepository`, verify novel's authorId matches requestedBy
  - `GetEventLogQuery.kt` + `GetEventLogHandler.kt`:
    - `data class GetEventLogQuery(val aggregateId: UUID, val requestedBy: UUID, val first: Int = 20, val cursor: String?)`
    - Handler: `eventStore.getEventsForAggregate(aggregateId)` with cursor pagination, verify aggregate ownership via first event's authorId

  **Must NOT do**:
  - Do NOT query EventStore for read model queries (except eventLog)
  - Do NOT return data from other authors

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Simple delegation to repositories with auth scoping
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (all 4 query handler groups are independent of each other)
  - **Parallel Group**: Wave 4 (with Tasks 24-32)
  - **Blocks**: T38 (NovelResolver), T39 (ChapterResolver)
  - **Blocked By**: T22 (NovelReadRepo), T23 (ChapterReadRepo), T20 (EventStore)

  **Acceptance Criteria**:
  - [ ] `GetNovelHandler` returns novel only if requestedBy matches authorId
  - [ ] `ListNovelsHandler` automatically scoped to author (no manual filter needed)
  - [ ] `GetEventLogHandler` returns events with cursor pagination
  - [ ] All handlers register with CommandBus

  **QA Scenarios**:
  ```
  Scenario: List novels scoped to author
    Tool: Bash (gradle test)
    Preconditions: 3 novels for authorA, 2 novels for authorB
    Steps:
      1. Dispatch ListNovelsQuery(requestedBy=authorA.id, first=10)
      2. Assert: returned items.size == 3
      3. Assert: all items.authorId == authorA.id
    Expected Result: Queries automatically scoped to requesting user
    Evidence: .omo/evidence/task-33-list-scoped.txt

  Scenario: Get novel from different author returns null/error
    Tool: Bash (gradle test)
    Steps:
      1. Dispatch GetNovelQuery(novelId=authorB's novel, requestedBy=authorA.id)
      2. Assert: returns null or throws (not authorA's novel)
    Expected Result: Cross-author access prevented
    Evidence: .omo/evidence/task-33-cross-author.txt
  ```

  **Commit**: YES (groups with Wave 4)
  - Message: `feat(application): add all query handlers with author scoping`
  - Files: `query/*.kt`

- [x] 34. OpenAIClient (streaming AI client implementation)

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/ai/OpenAIClient.kt`:
    - Implements `AIClient` port from application
    - Constructor takes `AIConfig` (apiKey, baseUrl, modelName, maxTokens, temperature)
    - `generateChapter(request: ChapterGenerationRequest): Flow<String>`:
      - Build OpenAI-compatible chat completion request with `stream: true`
      - POST to `{baseUrl}/chat/completions` with Bearer token
      - Parse SSE (Server-Sent Events) stream: `data: {"choices":[{"delta":{"content":"..."}}]}`
      - Extract `delta.content` from each chunk, emit via Flow
      - On `data: [DONE]` — close flow
    - Use Ktor HttpClient (CIO engine) for HTTP and streaming
    - Handle HTTP errors (401, 429, 5xx) → throw with meaningful message
    - Timeout: 120 seconds for complete generation

  **Must NOT do**:
  - Do NOT buffer entire response — emit chunks as they arrive
  - Do NOT auto-retry on failure

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: SSE streaming parsing, Flow integration, error handling for external API
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T35)
  - **Parallel Group**: Wave 5 (with Task 35)
  - **Blocks**: T31 (AIGenerationPipeline calls this)
  - **Blocked By**: T8 (AIConfig), T24 (AIClient port)

  **Acceptance Criteria**:
  - [ ] `generateChapter()` returns `Flow<String>` that emits chunks
  - [ ] SSE parsing correctly extracts content from `delta.content`
  - [ ] Flow closes on `[DONE]` signal
  - [ ] HTTP 401 → throws with "Invalid API key"
  - [ ] Request format matches OpenAI chat completions API

  **QA Scenarios**:
  ```
  Scenario: Streaming produces chunks from mock server
    Tool: Bash (gradle test, mock HTTP server)
    Preconditions: Mock SSE server returning 3 chunks then [DONE]
    Steps:
      1. val flow = openAIClient.generateChapter(request)
      2. Collect flow to list
      3. Assert: list == ["Hello", " world", "!"]
    Expected Result: All chunks captured in order
    Evidence: .omo/evidence/task-34-streaming.txt

  Scenario: API error propagated
    Tool: Bash (gradle test)
    Preconditions: Mock server returns HTTP 401
    Steps:
      1. val flow = openAIClient.generateChapter(request)
      2. Try to collect → assert exception thrown
      3. Assert: exception message contains "Invalid API key" or "401"
    Expected Result: API errors produce clear exceptions
    Evidence: .omo/evidence/task-34-api-error.txt
  ```

  **Commit**: YES (groups with Wave 5)
  - Message: `feat(infra): implement OpenAIClient with SSE streaming`
  - Files: `OpenAIClient.kt`

- [x] 35. InMemoryEventPublisher (Kotlin Channel broadcast)

  **What to do**:
  - Create `infrastructure/src/main/kotlin/dev/novelflow/infrastructure/pubsub/InMemoryEventPublisher.kt`:
    - Implements `EventPublisher` port from application
    - `publish(event: Event)` → sends event to a `BroadcastChannel<Event>` (deprecated) or `SharedFlow<Event>`
    - Provide `fun subscribe(aggregateId: UUID): Flow<Event>` → filter shared flow for events matching aggregateId
    - Use `MutableSharedFlow<Event>(replay = 0, extraBufferCapacity = 64)` for broadcast
  - This enables GraphQL subscriptions to receive real-time events

  **Must NOT do**:
  - Do NOT use external message broker (RabbitMQ, Kafka)
  - Do NOT persist events — EventStore handles that

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Simple in-memory pub/sub with Kotlin coroutines channels
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T34)
  - **Parallel Group**: Wave 5 (with Task 34)
  - **Blocks**: T40 (SubscriptionResolver subscribes)
  - **Blocked By**: T24 (EventPublisher port), T9 (Event type from es-core)

  **Acceptance Criteria**:
  - [ ] `publish(event)` broadcasts to all subscribers
  - [ ] `subscribe(aggregateId)` returns flow filtered by aggregate
  - [ ] Subscribers only receive events matching their filter

  **QA Scenarios**:
  ```
  Scenario: Subscriber receives filtered events
    Tool: Bash (gradle test)
    Steps:
      1. val sub = eventPublisher.subscribe(aggregateId = novelId)
      2. Launch collector: sub.collect { events.add(it) }
      3. eventPublisher.publish(NovelCreated(novelId, ...))
      4. eventPublisher.publish(NovelCreated(otherNovel, ...)) — different aggregate
      5. Assert: events.size == 1 (only the matching aggregate)
    Expected Result: Subscribers only receive events for their subscribed aggregate
    Evidence: .omo/evidence/task-35-pubsub.txt

  Scenario: Multiple subscribers all receive events
    Tool: Bash (gradle test)
    Steps:
      1. sub1 = subscribe(novelId), sub2 = subscribe(novelId)
      2. publish ChapterAdded(novelId)
      3. Assert: both sub1 and sub2 received the event
    Expected Result: Broadcast channel delivers to all subscribers
    Evidence: .omo/evidence/task-35-broadcast.txt
  ```

  **Commit**: YES (groups with Wave 5)
  - Message: `feat(infra): implement InMemoryEventPublisher with SharedFlow`
  - Files: `InMemoryEventPublisher.kt`

- [x] 36. Application.kt + Ktor plugins

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/Application.kt`:
    - `fun Application.module()` — main entry point
    - Install plugins:
      - `ContentNegotiation` (kotlinx.serialization JSON)
      - `Authentication` (using AuthPlugin from T12)
      - `Routing` (GraphQL endpoint)
      - `WebSockets` (for GraphQL subscriptions)
      - `StatusPages` (exception handling → proper HTTP error codes)
      - `CallLogging` (request logging)
    - Load `AppConfig` via `EnvConfig` on startup
    - Initialize `DatabaseConfig`, run `MigrationRunner`
    - Wire DI: create all dependencies manually or via simple factory
  - Create `api/src/main/kotlin/dev/novelflow/api/Main.kt`:
    - `fun main()` — embeddedServer(Netty, port=8080, module = Application::module).start(wait=true)

  **Must NOT do**:
  - Do NOT use DI framework unless needed — manual wiring is acceptable for portfolio
  - Do NOT deploy to external server — embedded Netty only

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Ktor application configuration with standard plugins
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO (orchestrates all previous modules)
  - **Parallel Group**: Wave 6 (sequential, but T37-T42 can parallel after this)
  - **Blocks**: T37-T42 (all API layer tasks)
  - **Blocked By**: T7 (DatabaseConfig), T8 (EnvConfig), T12 (AuthMiddleware)

  **Acceptance Criteria**:
  - [ ] Server starts on port 8080 with all plugins installed
  - [ ] `curl http://localhost:8080/graphql` returns 200 (even if empty body)
  - [ ] Authentication plugin intercepts unauthenticated requests
  - [ ] Content negotiation uses JSON

  **QA Scenarios**:
  ```
  Scenario: Server starts and responds
    Tool: Bash
    Steps:
      1. gradle :api:run (or start Main.kt)
      2. sleep 3 && curl -s http://localhost:8080/graphql
      3. Assert: HTTP response received (may be 400/200 depending on body)
    Expected Result: Ktor server running and listening
    Evidence: .omo/evidence/task-36-server-start.txt

  Scenario: 404 on undefined route
    Tool: Bash (curl)
    Steps:
      1. curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/undefined
      2. Assert: 404
    Expected Result: Server handles unknown routes gracefully
    Evidence: .omo/evidence/task-36-404.txt
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): configure Ktor Application with all plugins`
  - Files: `Application.kt`, `Main.kt`

- [x] 37. GraphQLConfig + schema wiring

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/GraphQLConfig.kt`:
    - Build `SchemaGenerator` with all types, queries, mutations, subscriptions
    - Create `GraphQL` instance with the schema
    - Install in Ktor routing: `post("/graphql") { executeGraphQL(call) }`
    - Configure WebSocket for subscriptions: `webSocket("/graphql") { executeSubscription(call) }`
  - Wire all resolvers into the schema:
    - `NovelResolver` for Novel queries + mutations
    - `ChapterResolver` for Chapter queries + mutations
    - `AuthResolver` for register/login mutations
    - `SubscriptionResolver` for real-time subscriptions
  - Handle GraphQL context: extract `UserPrincipal` from `call.principal()`, inject into resolver context

  **Must NOT do**:
  - Do NOT use graphql-kotlin-spring-server — use graphql-kotlin-ktor-server (com.expediagroup:graphql-kotlin-ktor-server)
  - Do NOT hardcode resolver lists — register via schema builder

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: GraphQL schema assembly with graphql-kotlin-ktor-server — involves careful type registration and context injection
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO (orchestrates T38-T40)
  - **Parallel Group**: Wave 6 (with T38-T42)
  - **Blocks**: Backend complete (endpoint functional)
  - **Blocked By**: T36 (Application.kt), T38-T42 (resolvers and types must exist)

  **Acceptance Criteria**:
  - [ ] `POST /graphql` accepts valid GraphQL queries
  - [ ] WebSocket upgrade on `/graphql` for subscriptions
  - [ ] GraphQL context contains authenticated user principal
  - [ ] Schema introspection works: `{ __schema { types { name } } }`

  **QA Scenarios**:
  ```
  Scenario: Schema introspection
    Tool: Bash (curl)
    Steps:
      1. curl -X POST http://localhost:8080/graphql \
           -H "Content-Type: application/json" \
           -d '{"query":"{ __schema { queryType { name } mutationType { name } subscriptionType { name } } }"}'
      2. Assert: HTTP 200
      3. Assert: response contains Query, Mutation, Subscription type names
    Expected Result: GraphQL schema is properly configured and introspectable
    Evidence: .omo/evidence/task-37-introspection.json

  Scenario: GraphQL endpoint rejects non-POST
    Tool: Bash (curl)
    Steps:
      1. curl -X GET http://localhost:8080/graphql
      2. Assert: 405 Method Not Allowed (or similar)
    Expected Result: Only POST accepted for GraphQL
    Evidence: .omo/evidence/task-37-method-check.txt
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): configure graphql-kotlin-ktor-server schema with all resolvers`
  - Files: `GraphQLConfig.kt`

- [x] 38. NovelResolver (mutations + queries)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/resolver/NovelResolver.kt`:
    - Mutations:
      - `createNovel(input: CreateNovelInput): NovelDto` — maps to CreateNovelCommand, dispatches to CommandBus, returns created novel from read model
      - `addCharacter(input: AddCharacterInput): NovelDto`
      - `killCharacter(input: KillCharacterInput): NovelDto`
      - `addChapter(input: AddChapterInput): NovelDto`
      - `publishNovel(novelId: ID!): NovelDto`
      - `archiveNovel(novelId: ID!): NovelDto`
    - Queries:
      - `novel(id: ID!): NovelDto` — maps to GetNovelQuery
      - `novels(first: Int, after: String): NovelConnection!` — maps to ListNovelsQuery, returns paginated connection
      - `eventLog(aggregateId: ID!, first: Int, after: String): EventLogConnection!` — maps to GetEventLogQuery
    - Extract `requestedBy` from GraphQL context (UserPrincipal.userId)
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/type/NovelTypes.kt`:
    - `NovelDto`, `CharacterDto`, `NovelConnection`, `EventLogEntry`
    - Input types: `CreateNovelInput`, `AddCharacterInput`, etc.
  - Register in GraphQLConfig schema

  **Must NOT do**:
  - Do NOT implement business logic in resolver — delegate to command/query handlers
  - Do NOT bypass auth — always extract user from context

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: Complex GraphQL resolver with 6 mutations + 3 queries, auth integration, pagination
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T39-T41)
  - **Parallel Group**: Wave 6 (with Tasks 36-37, 39-42)
  - **Blocks**: Backend API complete
  - **Blocked By**: T25-T29 (command handlers), T33 (query handlers), T12 (UserPrincipal type)

  **Acceptance Criteria**:
  - [ ] `createNovel` mutation returns novel DTO
  - [ ] `novels` query returns paginated results scoped to author
  - [ ] `eventLog` query returns paginated event history
  - [ ] All mutations check authorization

  **QA Scenarios**:
  ```
  Scenario: Create novel via GraphQL
    Tool: Bash (curl)
    Preconditions: Valid JWT token for registered user
    Steps:
      1. curl -X POST http://localhost:8080/graphql \
           -H "Authorization: Bearer <token>" \
           -H "Content-Type: application/json" \
           -d '{"query":"mutation { createNovel(input: {title: \"Test Novel\", genre: \"Fantasy\"}) { id title genre status } }"}'
      2. Assert: HTTP 200, data.createNovel.title == "Test Novel"
      3. Assert: data.createNovel.status == "DRAFT"
    Expected Result: Novel created through full GraphQL stack
    Evidence: .omo/evidence/task-38-create-novel-graphql.json

  Scenario: List novels with pagination
    Tool: Bash (curl)
    Steps:
      1. Query: { novels(first: 2) { items { id title } hasMore endCursor } }
      2. Assert: items.length <= 2
      3. Assert: hasMore is boolean
    Expected Result: Paginated novel list returned
    Evidence: .omo/evidence/task-38-novels-paginated.json
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): add NovelResolver with 6 mutations and 3 queries`
  - Files: `NovelResolver.kt`, `NovelTypes.kt`

- [x] 39. ChapterResolver (mutations + queries)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/resolver/ChapterResolver.kt`:
    - Mutations:
      - `generateChapter(input: GenerateChapterInput): ChapterDto` — dispatches GenerateChapterCommand, returns immediately (not blocking)
    - Queries:
      - `chapter(id: ID!): ChapterDto` — maps to GetChapterQuery
      - `chapters(novelId: ID!): [ChapterDto!]!` — maps to ChapterReadRepository.findByNovelId
  - Create input/output DTOs: `GenerateChapterInput`, `ChapterDto`
  - Scope check: verify novel belongs to requesting user

  **Must NOT do**:
  - Do NOT block on generation completion — mutation returns immediately with status GENERATING

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: 1 mutation + 2 queries, straightforward delegation
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T38, T40-T41)
  - **Parallel Group**: Wave 6 (with Tasks 36-38, 40-42)
  - **Blocked By**: T27 (AddChapterHandler), T28 (GenerateChapterHandler), T23 (ChapterReadRepo)

  **Acceptance Criteria**:
  - [ ] `generateChapter` returns immediately with status GENERATING
  - [ ] `chapters` query returns all chapters for a novel ordered by orderIndex
  - [ ] `chapter` query scoped to author's novels

  **QA Scenarios**:
  ```
  Scenario: Generate chapter triggers async generation
    Tool: Bash (curl)
    Preconditions: Novel with 1 chapter (not generating)
    Steps:
      1. curl ... mutation { generateChapter(input: {chapterId: "...", instruction: "Write about..."}) { id status } }
      2. Assert: response has status "GENERATING"
      3. Wait 5 seconds, query chapters → assert status becomes "COMPLETED" or "FAILED"
    Expected Result: Async generation starts and completes via AI
    Evidence: .omo/evidence/task-39-generate-chapter.json
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): add ChapterResolver with generation mutation`
  - Files: `ChapterResolver.kt`, `ChapterTypes.kt`

- [x] 40. SubscriptionResolver (chapterTextStream, chapterStatusChanged)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/resolver/SubscriptionResolver.kt`:
    - `chapterTextStream(chapterId: ID!): Flow<String>` — subscribes to EventPublisher for ChapterGenerationCompleted events with partial content chunks, emits each chunk as GraphQL subscription payload
    - `chapterStatusChanged(chapterId: ID!): Flow<ChapterStatus>` — subscribes to EventPublisher for ChapterGenerationStarted/Completed/Failed events, emits status changes
    - Each subscription: gets `Flow<Event>` from `InMemoryEventPublisher.subscribe(chapterId)`, filters relevant events, maps to GraphQL type, cancels on client disconnect
  - Handle client disconnect: cancel subscription flow, stop consuming events
  - Use Ktor WebSocket for transport (graphql-kotlin-ktor-server subscription handling)

  **Must NOT do**:
  - Do NOT block or buffer — stream in real-time

  **Recommended Agent Profile**:
  - **Category**: `deep`
    - Reason: GraphQL subscriptions with Flow integration, WebSocket lifecycle, cancellation on disconnect
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T38-T39, T41)
  - **Parallel Group**: Wave 6 (with Tasks 36-39, 41-42)
  - **Blocked By**: T35 (InMemoryEventPublisher), T28 (GenerateChapterHandler publishes events)

  **Acceptance Criteria**:
  - [ ] `chapterTextStream` delivers chunks as they are generated by AI
  - [ ] `chapterStatusChanged` emits GENERATING → COMPLETED (or FAILED) transitions
  - [ ] Client disconnect stops event flow
  - [ ] Subscription authenticates user (only subscribe to own chapters)

  **QA Scenarios**:
  ```
  Scenario: Subscription receives generation status changes
    Tool: Bash (websocat or custom WS client)
    Preconditions: Chapter in PENDING status
    Steps:
      1. Open WS to ws://localhost:8080/graphql with subscription query
      2. Via another request, trigger generateChapter mutation
      3. Assert: WS receives status: GENERATING
      4. Assert: WS receives status: COMPLETED (when AI finishes)
    Expected Result: Real-time status updates delivered via subscription
    Evidence: .omo/evidence/task-40-subscription.txt

  Scenario: Subscription only delivers to authenticated user
    Tool: Bash (curl/WS)
    Steps:
      1. Subscribe with token for user A, chapter owned by user B
      2. Assert: no events received (or error)
    Expected Result: Cross-user subscription prevented
    Evidence: .omo/evidence/task-40-auth-scope.txt
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): add SubscriptionResolver for real-time chapter updates`
  - Files: `SubscriptionResolver.kt`

- [x] 41. GraphQL types (Novel, Character, Chapter, EventLog, enums)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/graphql/type/SharedTypes.kt`:
    - Enums: `NovelStatusEnum` (DRAFT, PUBLISHED, ARCHIVED), `ChapterStatusEnum` (PENDING, GENERATING, COMPLETED, FAILED)
    - Pagination types: `PageInfo` (hasNextPage, endCursor), `Connection<T>` generic
    - Scalar types: `UUID`, `DateTime` (if needed)
  - Define remaining DTOs:
    - `EventLogEntry` (eventType, data: JSON, createdAt, version)
    - `EventLogConnection` (items: [EventLogEntry], pageInfo: PageInfo)
  - Ensure all GraphQL types use proper nullability annotations

  **Must NOT do**:
  - Do NOT expose internal event data as-is — sanitize for GraphQL

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: DTO definitions and GraphQL type mappings
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T38-T40, T42)
  - **Parallel Group**: Wave 6 (with Tasks 36-40, 42)
  - **Blocked By**: T15 (NovelStatus), T16 (ChapterStatus)

  **Acceptance Criteria**:
  - [ ] All DTOs have correct field types and nullability
  - [ ] Enums map correctly to GraphQL enum types
  - [ ] Connection type used for paginated responses

  **QA Scenarios**:
  ```
  Scenario: Enum values resolve correctly
    Tool: Bash (curl)
    Steps:
      1. Query: { __type(name: "NovelStatus") { enumValues { name } } }
      2. Assert: contains DRAFT, PUBLISHED, ARCHIVED
    Expected Result: GraphQL enums match domain enums
    Evidence: .omo/evidence/task-41-enums.json
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): define all GraphQL types, enums, and DTOs`
  - Files: `SharedTypes.kt`

- [x] 42. AppModule.kt (DI wiring)

  **What to do**:
  - Create `api/src/main/kotlin/dev/novelflow/api/AppModule.kt` (or `DependencyGraph.kt`):
    - Create singleton instances of all services in correct order:
      1. `AppConfig` from EnvConfig
      2. `DatabaseConfig` → `javax.sql.DataSource`
      3. `MigrationRunner` → run migrations
      4. `PostgresEventStore(datasource)`
      5. `InMemoryEventPublisher`
      6. `CommandBus` — register all command handlers
      7. `PostgresNovelReadRepository(datasource)`
      8. `PostgresChapterReadRepository(datasource)`
      9. `JwtService(authConfig)`
      10. `OpenAIClient(aiConfig)`
      11. `ContextBuilder`
      12. `SummarizationJob`
      13. `AIGenerationPipeline`
      14. `NovelProjector` — start polling
    - Wire resolvers with all dependencies
    - Provide a function `getSchema()` returning the fully-wired GraphQL schema

  **Must NOT do**:
  - Do NOT use Spring DI — keep it simple (manual, or optionally Koin)

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Manual dependency wiring in correct order
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: NO (requires T36-T41 to exist)
  - **Parallel Group**: Wave 6 (sequential after T36-T41)
  - **Blocks**: Server functional
  - **Blocked By**: T36-T41 (all API components)

  **Acceptance Criteria**:
  - [ ] All services instantiated and wired correctly
  - [ ] Server starts without NullPointerException
  - [ ] First GraphQL query responds correctly

  **QA Scenarios**:
  ```
  Scenario: Full server startup with all services wired
    Tool: Bash
    Steps:
      1. gradle :api:run
      2. sleep 5 && curl -X POST http://localhost:8080/graphql \
           -H "Content-Type: application/json" \
           -d '{"query":"mutation { register(input: {email: \"di@test.com\", password: \"Test123!\"}) { token } }"}'
      3. Assert: HTTP 200 with valid token
    Expected Result: All dependencies wired, server responds to mutations
    Evidence: .omo/evidence/task-42-di-wiring.txt
  ```

  **Commit**: YES (groups with Wave 6)
  - Message: `feat(api): wire all dependencies in AppModule`
  - Files: `AppModule.kt`

- [x] 43. GraphQL client hooks + mutations (shared frontend infrastructure)

  **What to do**:
  - Create `frontend/src/lib/graphql/client.ts` — Apollo Client setup with:
    - `HttpLink` to `http://localhost:8080/graphql`
    - `authLink` — attaches JWT token from `localStorage` to `Authorization` header
    - `WebSocketLink` — for subscriptions (ws://localhost:8080/graphql)
    - SplitLink: queries/mutations → HTTP, subscriptions → WS
    - InMemoryCache with type policies
  - Create `frontend/src/lib/graphql/hooks/`:
    - `useNovels.ts` — `useNovelsQuery`, `useCreateNovelMutation`
    - `useCharacters.ts` — `useAddCharacterMutation`, `useKillCharacterMutation`
    - `useChapters.ts` — `useAddChapterMutation`, `useGenerateChapterMutation`
    - `useChapterStream.ts` — `useSubscription` for `chapterTextStream` and `chapterStatusChanged`
    - `useEventLog.ts` — `useEventLogQuery`
  - Create `frontend/src/lib/graphql/operations/` — all `.graphql` or `.gql` files with queries/mutations/subscriptions
  - Create `frontend/src/lib/auth.tsx` — AuthContext provider:
    - `login(email, password)` → calls register/login mutation, stores JWT in localStorage
    - `logout()` → clears localStorage
    - `getToken()` → reads from localStorage
    - `isAuthenticated()` → checks token existence

  **Must NOT do**:
  - Do NOT hardcode tokens — always read from AuthContext

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: Frontend infrastructure — Apollo Client setup, auth context, GraphQL hooks
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T44-T48)
  - **Parallel Group**: Wave 7 (with Tasks 44-48)
  - **Blocks**: T44-T48 (all page components use these hooks)
  - **Blocked By**: T5 (Next.js scaffold), backend running (T42)

  **Acceptance Criteria**:
  - [ ] Apollo Client connects to backend with JWT auth
  - [ ] `useCreateNovelMutation` sends correct GraphQL mutation
  - [ ] `useChapterStream` subscription receives real-time chunks
  - [ ] AuthContext preserves token across page refreshes

  **QA Scenarios**:
  ```
  Scenario: Auth flow stores and retrieves token
    Tool: Playwright (browser)
    Preconditions: Registered user in backend
    Steps:
      1. Navigate to /login
      2. Fill email: playwright-test@example.com, password: Test123!
      3. Click Login button (selector: button[type="submit"])
      4. Assert: redirected to /novels
      5. Assert: localStorage has "token" key
    Expected Result: Auth flow complete, token stored for subsequent requests
    Evidence: .omo/evidence/task-43-auth-flow.png (screenshot)
  ```

  **Commit**: YES (groups with Wave 7)
  - Message: `feat(frontend): add Apollo Client, auth context, and GraphQL hooks`
  - Files: `client.ts`, `auth.tsx`, `hooks/*.ts`, `operations/*.graphql`

- [x] 44. Auth pages with Apollo integration (wire T14 shells to real auth)

  **What to do**:
  - Update `frontend/src/app/login/page.tsx` (created as shell in T14):
    - Email + password form with Tailwind styling
    - On submit: call `AuthContext.login()`, redirect to `/novels`
    - Show error message on invalid credentials
    - Link to register page
  - Create `frontend/src/app/register/page.tsx`:
    - Email + password + confirm password form
    - On submit: call register mutation, auto-login, redirect to `/novels`
    - Show error on duplicate email
    - Link to login page
  - Create `frontend/src/app/layout.tsx`:
    - Wrap with `ApolloProvider` + `AuthProvider`
    - Nav bar: logo (NovelFlow), links (My Novels), login/logout button
    - Protected routes: redirect to /login if not authenticated

  **Must NOT do**:
  - Do NOT use external auth UI library — simple Tailwind forms

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: UI pages with auth integration, form validation, Tailwind styling
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T43, T45-T48)
  - **Parallel Group**: Wave 7 (with Tasks 43, 45-48)
  - **Blocked By**: T43 (AuthContext + Apollo client)

  **Acceptance Criteria**:
  - [ ] Login page renders email/password form
  - [ ] Successful login redirects to /novels
  - [ ] Failed login shows error message on page
  - [ ] Register page validates email format and password match
  - [ ] Protected routes redirect unauthenticated users to /login

  **QA Scenarios**:
  ```
  Scenario: Register → login → access protected page
    Tool: Playwright
    Steps:
      1. Navigate to /register
      2. Fill form: email=qa@test.com, password=Str0ng!Pass, confirm=Str0ng!Pass
      3. Click Register (selector: button[type="submit"])
      4. Assert: redirected to /novels (timeout: 5s)
      5. Navigate to /novels → assert page loads (not redirected to login)
    Expected Result: Full registration and auth flow through UI
    Evidence: .omo/evidence/task-44-register-flow.png
  ```

  **Commit**: YES (groups with Wave 7)
  - Message: `feat(frontend): add login and register pages with Tailwind`
  - Files: `login/page.tsx`, `register/page.tsx`, `layout.tsx`

- [x] 45. Novels list page + NovelCard + CreateNovel form

  **What to do**:
  - Create `frontend/src/app/novels/page.tsx`:
    - Query `useNovelsQuery` — list of user's novels
    - Grid/table layout with `NovelCard` components
    - "Create Novel" button → modal or drawer with form
    - Each card: title, genre, status badge, chapter count — links to `/novels/[id]`
    - Empty state: "No novels yet. Create your first novel!"
    - "Load More" button for pagination (cursor-based)
  - Create `frontend/src/components/NovelCard.tsx`:
    - Tailwind card with hover effect, status badge color-coded (DRAFT=yellow, PUBLISHED=green, ARCHIVED=gray)
  - Create `frontend/src/components/NovelForm.tsx`:
    - Modal with title + genre inputs + submit
    - On submit: `useCreateNovelMutation`, refetch list, close modal

  **Must NOT do**:
  - Do NOT use external UI library (Material UI, Ant Design) — only Tailwind

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: List page layout, cards, modals, pagination — UI-heavy task
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T43-T44, T46-T48)
  - **Parallel Group**: Wave 7 (with Tasks 43-44, 46-48)
  - **Blocked By**: T43 (GraphQL hooks)

  **Acceptance Criteria**:
  - [ ] Novels list loads with pagination
  - [ ] Create form opens modal, submits mutation, closes on success
  - [ ] Empty state shows helpful message
  - [ ] Clicking novel card navigates to detail page

  **QA Scenarios**:
  ```
  Scenario: Create novel and see it in list
    Tool: Playwright
    Preconditions: Logged in
    Steps:
      1. Navigate to /novels
      2. Click "Create Novel" button (selector: [data-testid="create-novel-btn"])
      3. Fill title: "Playwright Test Novel", select genre: "Fantasy"
      4. Click Submit
      5. Assert: modal closes
      6. Assert: novel card with title "Playwright Test Novel" appears in list (selector: [data-testid="novel-card"])
      7. Assert: status badge shows DRAFT
    Expected Result: Full create-and-list flow from UI
    Evidence: .omo/evidence/task-45-create-novel.png
  ```

  **Commit**: YES (groups with Wave 7)
  - Message: `feat(frontend): add novels list page, NovelCard, and create form`
  - Files: `novels/page.tsx`, `NovelCard.tsx`, `NovelForm.tsx`

- [x] 46. Novel detail page with tabs (Characters, Chapters, EventLog)

  **What to do**:
  - Create `frontend/src/app/novels/[id]/page.tsx`:
    - Fetch novel via `useNovelQuery(id)` from URL params
    - Tabs: "Characters", "Chapters", "Event Log"
    - Novel header: title, genre, status badge, chapter count
    - Status actions: Publish button (if DRAFT, has chapters), Archive button
  - Create `frontend/src/components/NovelDetailTabs.tsx`:
    - Tab navigation with active state (Tailwind)
    - Render correct tab content based on selection
  - Create `frontend/src/components/CharacterList.tsx`:
    - List of characters with name, traits, status (alive/dead)
    - "Add Character" button → modal form (name, traits, backstory, speech style)
    - "Kill Character" button on each (with chapter selection dropdown)
    - Click character → expand/collapse details
  - Create `frontend/src/components/ChapterList.tsx`:
    - Ordered list of chapters with title, status, word count
    - "Add Chapter" button → modal with title, character selection (active + flashback)
    - "Generate" button on pending chapters → opens generation instruction modal
    - Chapter status badge (PENDING=gray, GENERATING=blue pulse, COMPLETED=green, FAILED=red)

  **Must NOT do**:
  - Do NOT implement the generation streaming viewer here — that's T47

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: Complex detail page with tabs, multiple modals, character/chapter CRUD
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T43-T45, T47-T48)
  - **Parallel Group**: Wave 7 (with Tasks 43-45, 47-48)
  - **Blocked By**: T43 (GraphQL hooks)

  **Acceptance Criteria**:
  - [ ] Novel detail loads with title, genre, status
  - [ ] Tab switching works (Characters / Chapters / EventLog)
  - [ ] Add character form submits mutation, character appears in list
  - [ ] Kill character button submits mutation, status changes to dead
  - [ ] Publish button visible when DRAFT + has chapters
  - [ ] Archive button always visible (unless already archived)

  **QA Scenarios**:
  ```
  Scenario: Add character to novel from detail page
    Tool: Playwright
    Preconditions: On novel detail page
    Steps:
      1. Click "Characters" tab (selector: [data-testid="tab-characters"])
      2. Click "Add Character" (selector: [data-testid="add-character-btn"])
      3. Fill name: "Aria", add traits: "brave, wise"
      4. Click Submit
      5. Assert: modal closes, "Aria" appears in character list
    Expected Result: Character added via UI with immediate list update
    Evidence: .omo/evidence/task-46-add-character.png
  ```

  **Commit**: YES (groups with Wave 7)
  - Message: `feat(frontend): add novel detail page with character and chapter tabs`
  - Files: `novels/[id]/page.tsx`, `NovelDetailTabs.tsx`, `CharacterList.tsx`, `ChapterList.tsx`

- [x] 47. Chapter generation streaming viewer

  **What to do**:
  - Create `frontend/src/components/ChapterGenerationStream.tsx`:
    - When user clicks "Generate" → opens this component
    - Shows instruction input + "Start Generation" button
    - On start: subscribe to `chapterTextStream` via `useChapterStream` hook
    - Real-time text display: append incoming chunks to content area (typewriter effect)
    - Show status indicator: "Generating... ⏳" → "Generation complete ✓"
    - On completion: show full generated text, offer "Regenerate" button
    - On failure: show error message with reason
    - Cancel button: unsubscribe from stream
  - Create `frontend/src/components/GenerationProgressBar.tsx`:
    - Animated progress bar during generation (indeterminate)
    - Token count display (once complete)

  **Must NOT do**:
  - Do NOT poll for status — use GraphQL subscriptions
  - Do NOT block the UI during generation

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: Real-time streaming UI with WebSocket subscription, typewriter animation
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T43-T46, T48)
  - **Parallel Group**: Wave 7 (with Tasks 43-46, 48)
  - **Blocked By**: T43 (useChapterStream hook), backend subscription (T40)

  **Acceptance Criteria**:
  - [ ] Subscribes to `chapterTextStream` and displays chunks in real-time
  - [ ] Status changes from "Generating..." to "Complete" automatically
  - [ ] "Regenerate" button triggers new generation
  - [ ] Cancel button disconnects subscription

  **QA Scenarios**:
  ```
  Scenario: Streaming text appears in real-time
    Tool: Playwright
    Preconditions: On chapter detail, click "Generate"
    Steps:
      1. Enter instruction: "The hero discovers a hidden door"
      2. Click "Start Generation" (selector: [data-testid="start-generation-btn"])
      3. Assert: status text "Generating..." appears (wait: 3s)
      4. Assert: text area content grows over time (multiple chunks received)
      5. Assert: eventually status changes to "Complete ✓"
      6. Assert: final text is non-empty (longer than 50 chars)
    Expected Result: User sees AI-generated content stream in real-time
    Evidence: .omo/evidence/task-47-streaming.png + .omo/evidence/task-47-streaming-final.png
  ```

  **Commit**: YES (groups with Wave 7)
  - Message: `feat(frontend): add chapter generation streaming viewer with real-time updates`
  - Files: `ChapterGenerationStream.tsx`, `GenerationProgressBar.tsx`

- [x] 48. EventLog timeline viewer

  **What to do**:
  - Create `frontend/src/components/EventLogTimeline.tsx`:
    - Query `useEventLogQuery(aggregateId)` with cursor pagination
    - Vertical timeline layout:
      - Each event: colored dot (color by event type), timestamp, event name, expandable JSON data
      - Event type legend: different colors for different event categories (Novel events=blue, Character events=green, Chapter events=orange)
    - "Load More" button at bottom for pagination
    - Scroll container with max height
    - JSON data collapsed by default, expand on click
  - Handle empty state: "No events yet for this aggregate"

  **Must NOT do**:
  - Do NOT paginate client-side — use cursor-based pagination from API

  **Recommended Agent Profile**:
  - **Category**: `visual-engineering`
    - Reason: Timeline layout visualization with expandable JSON, pagination
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T43-T47)
  - **Parallel Group**: Wave 7 (with Tasks 43-47)
  - **Blocked By**: T43 (useEventLogQuery hook)

  **Acceptance Criteria**:
  - [ ] Timeline renders events in chronological order (oldest first)
  - [ ] Clicking event expands JSON data panel
  - [ ] "Load More" fetches next page via cursor
  - [ ] Event type colors distinguish event categories

  **QA Scenarios**:
  ```
  Scenario: Event log displays chronologically
    Tool: Playwright
    Preconditions: Novel with 3+ events (created, character added, chapter added)
    Steps:
      1. Navigate to novel detail → Click "Event Log" tab (selector: [data-testid="tab-eventlog"])
      2. Assert: 3+ event entries visible in timeline
      3. Assert: oldest event at top (NovelCreated)
      4. Assert: newest event at bottom (ChapterAdded)
      5. Click first event entry → Assert: JSON data panel expands
      6. Assert: JSON contains "type": "NovelCreated"
    Expected Result: Full event sourcing audit trail visible
    Evidence: .omo/evidence/task-48-eventlog.png
  ```

  **Commit**: YES (groups with Wave 7)
  - Message: `feat(frontend): add event log timeline viewer with pagination`
  - Files: `EventLogTimeline.tsx`

- [x] 49. es-core unit tests (Aggregate, EventStore, CommandBus, Projector)

  **What to do**:
  - Create `es-core/src/test/kotlin/dev/novelflow/escore/`:
    - `AggregateTest.kt`:
      - Test `rehydrate()` restores full state from event list
      - Test `getUncommittedEvents()` returns only uncommitted
      - Test `markEventsAsCommitted()` clears uncommitted list
      - Test `version` increments with each applied event
    - `CommandBusTest.kt`:
      - Test `register()` → `dispatch()` routes to correct handler
      - Test dispatch with no registered handler → throws
      - Test dispatch with ConcurrencyException from handler → propagated
    - `EventStoreTest.kt` (abstract test template for implementations):
      - Test `saveEvents()` with correct expectedVersion → succeeds
      - Test `saveEvents()` with wrong expectedVersion → ConcurrencyException
      - Test `saveEvents()` for new aggregate (expectedVersion=0) → succeeds
      - Test `getEventsForAggregate()` returns events in order
      - Test `getEventsForAggregate()` for non-existent aggregate → empty list
    - `ProjectorTest.kt`:
      - Test `processEvents()` calls `project()` for each event
      - Test `processEvents()` updates offset after successful projection
      - Test `processEvents()` with no new events → skips

  **Must NOT do**:
  - Do NOT test with actual database — use in-memory EventStore mock

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Unit tests with JUnit 5 + assertions on standalone classes
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T50)
  - **Parallel Group**: Wave 8 (with Task 50)
  - **Blocks**: N/A
  - **Blocked By**: T9-T11 (es-core classes)

  **Acceptance Criteria**:
  - [ ] All tests pass: `gradle :es-core:test`
  - [ ] `AggregateTest.kt` — 4 test cases minimum
  - [ ] `CommandBusTest.kt` — 3 test cases
  - [ ] `EventStoreTest.kt` — 5 test cases
  - [ ] `ProjectorTest.kt` — 3 test cases

  **QA Scenarios**:
  ```
  Scenario: Full es-core test suite passes
    Tool: Bash
    Steps:
      1. gradle :es-core:test
      2. Assert: BUILD SUCCESSFUL
      3. Assert: all 15+ tests pass, 0 failures
      4. gradle :es-core:test --info | grep "tests passed" → assert all count
    Expected Result: Core ES infrastructure verified via tests
    Evidence: .omo/evidence/task-49-es-core-tests.txt
  ```

  **Commit**: YES (groups with Wave 8)
  - Message: `test(es-core): add unit tests for Aggregate, CommandBus, EventStore, Projector`
  - Files: `test/**/*.kt`

- [x] 50. Domain unit tests (Novel invariants, Chapter invariants)

  **What to do**:
  - Create `domain/src/test/kotlin/dev/novelflow/domain/`:
    - `NovelAggregateTest.kt`:
      - Test `create()` with valid title → NovelCreated event
      - Test `create()` with blank title → exception
      - Test `addCharacter()` adds CharacterCreated event
      - Test `addCharacter()` with duplicate name → exception
      - Test `killCharacter()` on alive character → CharacterKilled event
      - Test `killCharacter()` on dead character → exception
      - Test `killCharacter()` on non-existent character → exception
      - Test `addChapter()` increments orderIndex
      - Test `addChapter()` with dead character not in flashback → exception
      - Test `publish()` with >= 1 chapters → NovelPublished
      - Test `publish()` with 0 chapters → EmptyChapterListException
      - Test `publish()` when already PUBLISHED → exception
      - Test `archive()` → NovelArchived
      - Test `archive()` when already ARCHIVED → exception
      - Test `rehydrate()` restores all characters, chapters, status
    - `ChapterAggregateTest.kt`:
      - Test `startGeneration()` when PENDING → ChapterGenerationStarted
      - Test `startGeneration()` when GENERATING → exception
      - Test `startGeneration()` when COMPLETED → exception
      - Test `completeGeneration()` → ChapterGenerationCompleted
      - Test `failGeneration()` → ChapterGenerationFailed
      - Test `rehydrate()` restores status from events

  **Must NOT do**:
  - Do NOT test infrastructure — only aggregate invariants and event production

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: JUnit tests on aggregate domain logic
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T49)
  - **Parallel Group**: Wave 8 (with Task 49)
  - **Blocks**: N/A
  - **Blocked By**: T15 (Novel), T16 (Chapter)

  **Acceptance Criteria**:
  - [ ] All tests pass: `gradle :domain:test`
  - [ ] `NovelAggregateTest.kt` — 15 test cases minimum
  - [ ] `ChapterAggregateTest.kt` — 6 test cases minimum
  - [ ] Each invariant has at least one happy-path and one failure test

  **QA Scenarios**:
  ```
  Scenario: Full domain test suite passes
    Tool: Bash
    Steps:
      1. gradle :domain:test
      2. Assert: BUILD SUCCESSFUL
      3. Assert: all 21+ tests pass, 0 failures
    Expected Result: All domain invariants verified
    Evidence: .omo/evidence/task-50-domain-tests.txt
  ```

  **Commit**: YES (groups with Wave 8)
  - Message: `test(domain): add unit tests for Novel and Chapter aggregate invariants`
  - Files: `domain/src/test/**/*.kt`

- [x] 51. README.md with architecture explanation

  **What to do**:
  - Create project root `README.md`:
    - Title: "NovelFlow — AI-Assisted Novel Writing Platform"
    - Badge: Kotlin, Ktor, GraphQL, Event Sourcing, CQRS, Next.js
    - **Section: Architecture Overview** — diagram description (ascii or link to diagram)
    - **Section: Why Event Sourcing?** — explain why ES was chosen: full audit trail, temporal queries, AI generation traceability, CQRS separation
    - **Section: Why NOT Axon Framework?** — portfolio purpose: demonstrate deep ES understanding by building from scratch
    - **Section: Tech Stack** — table: Technology (Kotlin 2.x, Ktor 3.x, PostgreSQL, GraphQL, Next.js, Tailwind, etc.) with Purpose column
    - **Section: Getting Started** — prerequisites (JDK 21, Docker, Node 20+), setup steps:
      1. Clone + open in IntelliJ
      2. Copy `.env.example` to `.env`, set `AI_API_KEY`
      3. `docker compose up -d postgres` (or use existing PostgreSQL)
      4. `gradle :api:run`
      5. `cd frontend && npm install && npm run dev`
      6. Open http://localhost:3000
    - **Section: Module Architecture** — diagram showing 5 Gradle modules + frontend
    - **Section: Event Flow** — describe: Command → Aggregate → Event → EventStore → Projector → ReadModel
    - **Section: AI Generation Pipeline** — describe: GenerateChapter → ContextBuilder → OpenAI → Streaming → SummarizationJob
    - **Section: API Playground** — link to GraphQL Playground at http://localhost:8080/graphql
    - **Section: Testing** — `gradle test` runs all tests

  **Must NOT do**:
  - Do NOT write in Indonesian — English only for portfolio

  **Recommended Agent Profile**:
  - **Category**: `writing`
    - Reason: Technical documentation and portfolio README
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T52-T53)
  - **Parallel Group**: Wave 9 (with Tasks 52-53)
  - **Blocks**: N/A
  - **Blocked By**: All implementation complete

  **Acceptance Criteria**:
  - [ ] README has all 8 sections listed above
  - [ ] Setup steps are reproducible (copy-paste-able commands)
  - [ ] Architecture explanation references ES/CQRS concepts correctly
  - [ ] No broken links or placeholder text

  **QA Scenarios**:
  ```
  Scenario: README structure complete
    Tool: Read file
    Steps:
      1. Read README.md
      2. Assert: contains "## Architecture Overview"
      3. Assert: contains "## Getting Started"
      4. Assert: contains "## Why Event Sourcing?"
      5. Assert: contains `docker compose up`
    Expected Result: Complete portfolio README with all required sections
    Evidence: .omo/evidence/task-51-readme.txt
  ```

  **Commit**: YES (groups with Wave 9)
  - Message: `docs: add comprehensive README with architecture and setup`
  - Files: `README.md`

- [x] 52. Postman collection (all GraphQL operations)

  **What to do**:
  - Create `postman/NovelFlow.postman_collection.json`:
    - Variables: `{{baseUrl}}` (http://localhost:8080/graphql), `{{token}}` (JWT)
    - **Auth folder**:
      - Register (mutation)
      - Login (mutation)
    - **Novels folder**:
      - Create Novel (mutation)
      - List Novels (query, with pagination)
      - Get Novel (query)
      - Publish Novel (mutation)
      - Archive Novel (mutation)
    - **Characters folder**:
      - Add Character (mutation)
      - Kill Character (mutation)
    - **Chapters folder**:
      - Add Chapter (mutation)
      - Generate Chapter (mutation)
    - **Event Log folder**:
      - Get Event Log (query, with pagination)
    - Pre-request scripts: auto-set `Authorization: Bearer {{token}}` header
    - Tests (Postman assertions): check HTTP 200, verify response structure
  - Ensure collection is importable (valid JSON)

  **Must NOT do**:
  - Do NOT include environment file — only collection

  **Recommended Agent Profile**:
  - **Category**: `quick`
    - Reason: Postman collection JSON generation with pre-request scripts and tests
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T51, T53)
  - **Parallel Group**: Wave 9 (with Tasks 51, 53)
  - **Blocks**: N/A
  - **Blocked By**: T38-T39 (GraphQL resolvers must exist)

  **Acceptance Criteria**:
  - [ ] Collection contains all 10+ GraphQL operations
  - [ ] Valid JSON that imports into Postman
  - [ ] Pre-request scripts correctly set auth header
  - [ ] At least 1 test assertion per operation

  **QA Scenarios**:
  ```
  Scenario: Postman collection is valid and importable
    Tool: Bash
    Steps:
      1. cat postman/NovelFlow.postman_collection.json | python -m json.tool > /dev/null
      2. Assert: exit code 0 (valid JSON)
      3. Assert: file contains "info", "item", "auth"
    Expected Result: Well-formed, importable Postman collection
    Evidence: .omo/evidence/task-52-postman-valid.txt
  ```

  **Commit**: YES (groups with Wave 9)
  - Message: `docs: add Postman collection for all GraphQL operations`
  - Files: `postman/NovelFlow.postman_collection.json`

- [x] 53. Architecture diagram (module + event flow)

  **What to do**:
  - Create `docs/architecture.md` with Mermaid diagrams:
    - **Module Dependency Diagram**: 5 Gradle modules + frontend with dependency arrows
    ```
    graph TD
      FE[Next.js Frontend] --> API[api module]
      API --> APP[application]
      APP --> DOM[domain]
      APP --> INFRA[infrastructure]
      DOM --> ES[es-core]
      INFRA --> DOM
      INFRA --> ES
    ```
    - **Command Flow Sequence**: User → API → CommandBus → Handler → Aggregate → Event → EventStore → EventPublisher → Projector → ReadModel
    - **AI Generation Flow**: GenerateChapter → ContextBuilder → OpenAI → Streaming → SummarizationJob
    - **CQRS Read/Write Separation**: Write side (Commands → Events) vs Read side (Projector → ReadModels → Queries)
  - Diagrams must render on GitHub (Mermaid syntax in code blocks)

  **Must NOT do**:
  - Do NOT create image files — Mermaid text diagrams only

  **Recommended Agent Profile**:
  - **Category**: `writing`
    - Reason: Technical diagram documentation with Mermaid syntax
  - **Skills**: none

  **Parallelization**:
  - **Can Run In Parallel**: YES (with T51-T52)
  - **Parallel Group**: Wave 9 (with Tasks 51-52)
  - **Blocks**: N/A
  - **Blocked By**: All implementation complete

  **Acceptance Criteria**:
  - [ ] At least 4 Mermaid diagrams
  - [ ] Diagrams render correctly in GitHub (valid Mermaid syntax)
  - [ ] Module dependency diagram matches build.gradle.kts dependencies
  - [ ] Event flow diagram correctly shows ES/CQRS flow

  **QA Scenarios**:
  ```
  Scenario: Architecture diagrams valid Mermaid
    Tool: Read file
    Steps:
      1. Read docs/architecture.md
      2. Assert: contains 4+ ```mermaid blocks
      3. Assert: each block has valid syntax (graph/direction/arrows)
    Expected Result: Architecture documented with renderable diagrams
    Evidence: .omo/evidence/task-53-architecture.md
  ```

  **Commit**: YES (groups with Wave 9)
  - Message: `docs: add architecture diagrams with Mermaid`
  - Files: `docs/architecture.md`

---

## Final Verification Wave (MANDATORY — after ALL implementation tasks)

> 4 review agents run in PARALLEL. ALL must APPROVE. Present consolidated results to user and get explicit "okay" before completing.

- [x] F1. **Plan Compliance Audit** — `oracle`
  Read the plan end-to-end. For each "Must Have": verify implementation exists (read file, curl endpoint, run command). For each "Must NOT Have": search codebase for forbidden patterns — reject with file:line if found. Check evidence files exist in .omo/evidence/. Compare deliverables against plan.
  Output: `Must Have [N/N] | Must NOT Have [N/N] | Tasks [N/N] | VERDICT: APPROVE/REJECT`

- [x] F2. **Code Quality Review** — `unspecified-high`
  Run `gradle build` + `gradle test`. Review all changed files for: unchecked casts, empty catches, println in production, commented-out code, unused imports. Check AI slop: excessive comments, over-abstraction, generic names (data/result/item/temp). Verify no Axon imports anywhere.
  Output: `Build [PASS/FAIL] | Lint [PASS/FAIL] | Tests [N pass/N fail] | Files [N clean/N issues] | VERDICT`

- [x] F3. **Real Manual QA** — `unspecified-high` (+ `playwright` skill)
  Start from clean state (`gradle clean`, fresh DB). Execute EVERY QA scenario from EVERY task — follow exact steps, capture evidence. Test cross-task integration: create novel → add characters → add chapters → generate chapter → stream text → verify completion → check summarization at 5th chapter. Test edge cases: empty state, invalid input, concurrent generation attempts, auth token expiry.
  Save to `.omo/evidence/final-qa/`.
  Output: `Scenarios [N/N pass] | Integration [N/N] | Edge Cases [N tested] | VERDICT`

- [x] F4. **Scope Fidelity Check** — `deep`
  For each task: read "What to do", read actual diff (git log/diff). Verify 1:1 — everything in spec was built (no missing), nothing beyond spec was built (no creep). Check "Must NOT do" compliance. Detect cross-task contamination: Task N touching Task M's files. Flag unaccounted changes. Verify module dependency rules (domain purity, es-core purity).
  Output: `Tasks [N/N compliant] | Contamination [CLEAN/N issues] | Unaccounted [CLEAN/N files] | VERDICT`

---

## Commit Strategy

- **Commit style**: Conventional Commits — `feat(module): description` or `test(module): description`
- **Commit groups**: One commit per wave, squashing all tasks in that wave
- **Pre-commit verification**: `gradle build` must pass before each commit

---

## Success Criteria

### Verification Commands
```bash
# Backend build
gradle build  # Expected: BUILD SUCCESSFUL
gradle test   # Expected: all tests pass (es-core + domain)

# Database migrations
psql -U novelflow -d novelflow -c "\dt"  # Expected: 8 tables listed

# GraphQL API
curl -X POST http://localhost:8080/graphql \
  -H "Content-Type: application/json" \
  -d '{"query":"{ novels { id title } }"}'  # Expected: 200 with JSON data

# JWT auth
curl -X POST http://localhost:8080/graphql \
  -H "Content-Type: application/json" \
  -d '{"query":"mutation { register(input: {email: \"test@test.com\", password: \"Test123!\"}) { token } }"}' \
  # Expected: JWT token string

# Frontend
npx playwright test  # Expected: all page tests pass
```

### Final Checklist
- [ ] All "Must Have" present (verified by F1)
- [ ] All "Must NOT Have" absent (verified by F1)
- [ ] All tests pass (verified by F2)
- [ ] Gradle build succeeds (verified by F2)
- [ ] All QA scenarios pass (verified by F3)
- [ ] No scope creep (verified by F4)
- [ ] User explicitly approves (after FINAL wave review)
