# NovelFlow Architecture

NovelFlow is an AI-assisted novel writing platform built on Event Sourcing and CQRS. The backend is a Kotlin/Ktor multi-module Gradle project with a custom event sourcing framework. The frontend is a Next.js application that communicates via GraphQL.

Axon Framework was deliberately avoided. The custom `es-core` module demonstrates a ground-up understanding of event sourcing mechanics: aggregate rehydration, optimistic concurrency, polling projectors, and command/query separation.

---

## 1. Module Dependency Diagram

The backend consists of five Gradle modules arranged in a strict dependency hierarchy. Each module depends only on modules below it in the stack. No circular dependencies exist.

`es-core` sits at the bottom with zero internal dependencies. `domain` builds on it with business rules. `application` orchestrates commands and queries using ports defined as interfaces. `infrastructure` provides concrete implementations for every port. `api` wires everything together and exposes the GraphQL endpoint.

```mermaid
graph TD
    es-core(["es-core\n[Aggregate, Event, EventStore, CommandBus, Projector]"])
    domain(["domain\n[Novel, Chapter, Domain Events, Invariants]"])
    application(["application\n[Handlers, AIPipeline, Ports, Read Models]"])
    infrastructure(["infrastructure\n[PostgresEventStore, Projector, OpenAIClient]"])
    api(["api\n[GraphQL Resolvers, Ktor, AppModule]"])

    es-core -->|"base abstractions"| domain
    es-core -->|"base abstractions"| application
    es-core -->|"base abstractions"| infrastructure
    domain -->|"business rules"| application
    domain -->|"business rules"| infrastructure
    application -->|"ports"| infrastructure
    application -->|"handlers"| api
    infrastructure -->|"implementations"| api
```

**Module responsibilities:**

| Module | Package Responsibility |
|--------|---------|----------------|
|`es-core` | `dev.novelflow.es` | `Aggregate`, `Event`, `EventStore`, `CommandBus`, `CommandHandler`, `Projector`, `EventPublisher`, exceptions |
|`domain` | `dev.novelflow.domain` | `Novel` aggregate, `Chapter` aggregate, domain events, enums, domain exceptions |
|`application` | `dev.novelflow.application` | Command/query handlers, `AIGenerationPipeline`, `ContextBuilder`, `SummarizationJob`, read model classes, port interfaces |
|`infrastructure` | `dev.novelflow.infrastructure` | `PostgresEventStore`, `NovelProjector`, `OpenAIClient`, read repositories, table definitions, config |
|`api` | `dev.novelflow.api` | `Application.kt`, `GraphQLConfig`, resolvers ( NovelResolver`, `ChapterResolver`, `SubscriptionResolver`), `AppModule.kt` |

**Key constraint:** neither `domain` nor `es-core` may reference database, HTTP, or AI concepts. All infrastructure concerns are injected through interfaces defined in `application/port/`.

**DI approach:** manual wiring in `AppModule.kt` (no Spring, no Koin). Every dependency is instantiated and passed via constructor injection. The `AppModule` creates the object graph top-down: infrastructure implementations first, then application services, then resolvers.

---

## 2. Command Flow Sequence

Every write operation follows the same path. The client sends a GraphQL mutation. The resolver converts it into a command object and dispatches it through the `CommandBus`. The handler loads the aggregate from the event store (replaying all past events to reconstruct state), calls the appropriate domain method, captures emitted events, saves them with optimistic concurrency control, publishes them, and returns the response.

```mermaid
sequenceDiagram
    actor Client
    participant Resolver as GraphQL Resolver
    participant Bus as InMemoryCommandBus
    participant Handler as CommandHandler
    participant Aggregate as Aggregate(Novel/Chapter)
    participant Store as PostgresEventStore
    participant Publisher as InMemoryEventPublisher
    participant Projector as NovelProjector
    participant ReadDB as "Read Model<br/>(PostgreSQL views)"

    Client->>Resolver: GraphQL Mutation
    Resolver->>Resolver: Build command object
    Resolver->>Bus: commandBus.send(command)
    Bus->>Handler: handle(command)

    Handler->>Store: getEvents(aggregateId)
    Store-->>Handler: List of past events
    Handler->>Aggregate: rehydrate(events)
    Note over Aggregate: Reconstruct full state<br/>from event history

    Handler->>Aggregate: Call domain method(create/addChapter/etc)
    Note over Aggregate: Validate invariants<br/>applyChange(event)
    Aggregate-->>Handler: uncommittedEvents

    Handler->>Handler: Fix version numbers(sequential)
    Handler->>Store: saveEvents(id, events, expectedVersion)
    Note over Store: Optimistic concurrency check<br/>UNIQUE(aggregate_id, version)

    loop For each saved event
        Handler->>Publisher: publish(event)
    end

    Handler->>Aggregate: markCommitted()
    Handler-->>Bus: Return result
    Bus-->>Resolver: Result
    Resolver-->>Client: GraphQL Response

    Note over Projector,ReadDB: Async polling (delayed by poll interval)

    par Async Projection
        Projector->>Store: getEventsSince(lastEventId)
        Store-->>Projector: New events
        loop For each new event
            Projector->>ReadDB: INSERT/UPDATE view table
        end
        Projector->>Projector: Update lastEventId
    end
```

**Optimistic concurrency:** `PostgresEventStore.saveEvents()` checks whether the aggregate's version in the database exceeds the expected version. If it does, a `ConcurrencyException` is thrown. This prevents conflicting writes without holding locks.

**Async projection:** the `NovelProjector` polls the event store on a configurable interval (`PROJECTOR_POLL_INTERVAL_MS`, default 5000ms). It tracks its position via `lastEventId` and resumes from that offset on restart. This means read models are eventually consistent, not immediately consistent.

**Command-to-handler mapping** uses a `Map<Class, CommandHandler>` inside `InMemoryCommandBus`. Each handler implements `CommandHandler<C>` with a single `handle(command)` method.

---

## 3. AI Generation Flow

Chapter generation is the core feature. When the client triggers `generateChapter`, the handler validates the request, saves a `ChapterGenerationStarted` event, launches the AI pipeline as a fire-and-forget coroutine, and returns immediately with status `GENERATING`. The actual generation runs asynchronously.

```mermaid
sequenceDiagram
    actor Client
    participant Handler as GenerateChapterHandler
    participant Store as PostgresEventStore
    participant Pipeline as AIGenerationPipeline
    participant Context as ContextBuilder
    participant ReadRepo as Read Repository
    participant AI as AIClient(OpenAI-compatible)
    participant Publisher as InMemoryEventPublisher
    participant SummaryJob as SummarizationJob
    participant SubResolver as SubscriptionResolver

    Client->>Handler: generateChapter(chapterId, instruction)
    Handler->>Store: getEvents(chapterId)
    Store-->>Handler: Chapter events
    Handler->>Handler: chapter.rehydrate(events)
    Handler->>Handler: chapter.startGeneration()
    Note over Handler: Validates status != GENERATING

    Handler->>Handler: Fix version, build event list
    Handler->>Store: saveEvents(id, events, expectedVersion)

    loop For each event
        Handler->>Publisher: publish(ChapterGenerationStarted)
    end

    Handler->>Handler: chapter.markCommitted()

    Handler-->>Client: { chapterId, status: "GENERATING" }
    Note over Handler,Client: Returns immediately,<br/>does not wait for AI

    Handler->>Pipeline: launch { generate(chapterId, instruction) }
    Note over Pipeline: Fire-and-forget coroutine<br/>on Dispatchers.Default

    Pipeline->>Store: getEvents(chapterId)
    Store-->>Pipeline: Chapter events
    Pipeline->>Pipeline: chapter.rehydrate(events)

    Pipeline->>Context: buildPrompt(novelId, chapterId, instruction)
    Context->>ReadRepo: Query novel summary view
    ReadRepo-->>Context: Previous summaries
    Context->>ReadRepo: Query chapter view(last 3 chapters)
    ReadRepo-->>Context: Raw chapter content
    Context->>ReadRepo: Query character view(active characters)
    ReadRepo-->>Context: Character profiles
    Context-->>Pipeline: ChapterGenerationRequest

    Pipeline->>Pipeline: buildPromptText(request)
    Note over Pipeline: Assembles prompt from<br/>novel context, characters,<br/>previous chapters, summaries

    Pipeline->>AI: generateContent(prompt)
    Note over AI: SSE streaming connection<br/>Flow<String>

    loop For each text chunk
        AI-->>Pipeline: chunk
        Pipeline->>Publisher: publish(ChapterContentStreamed)
        Publisher->>SubResolver: Forward chunk to subscribers
        SubResolver->>Client: chapterTextStream(chunk)
        Pipeline->>Pipeline: Append chunk to StringBuilder
    end

    alt Generation succeeds
        Pipeline->>Pipeline: chapter.completeGeneration(content)
        Pipeline->>Store: saveEvents(id, [ChapterGenerationCompleted], version)
        Pipeline->>Publisher: publish(ChapterGenerationCompleted)

        Pipeline->>SummaryJob: checkAndSummarize(novelId)
        Note over SummaryJob: Triggers if chapterCount % 5 == 0
        alt Every 5th chapter
            SummaryJob->>ReadRepo: Query chapters X to Y
            ReadRepo-->>SummaryJob: Chapter contents
            SummaryJob->>AI: generateContent(summarization prompt)
            AI-->>SummaryJob: Summary text
            SummaryJob->>Store: saveEvents(id, [ChapterSummarized], version)
            SummaryJob->>Publisher: publish(ChapterSummarized)
            SummaryJob->>ReadRepo: INSERT novel_summary_view
            SummaryJob->>ReadRepo: UPDATE chapter_view SET is_summarized=true
        end
    else Generation fails
        Pipeline->>Pipeline: chapter.failGeneration(reason)
        Pipeline->>Store: saveEvents(id, [ChapterGenerationFailed], version)
        Pipeline->>Publisher: publish(ChapterGenerationFailed)
    end
```

**Prompt assembly** happens dynamically in `AIGenerationPipeline.buildPromptText()`. Sections are only included when the corresponding data is present:

1. Novel context (title, genre)
2. Previous story summaries (from `novel_summary_view`)
3. Character profiles (name, traits, backstory, speech style, alive/deceased)
4. Previous chapter content (last 3 unfinished chapters)
5. Current chapter title and user instruction

The prompt is a plain string, not a structured template. No fixed delimiter or token budgeting is enforced at the pipeline level -- the AI model's context window is the only limit.

**Streaming** uses Kotlin `Flow<String>` from `AIClient.generateContent()`. Each chunk is wrapped in a `ChapterContentStreamed` event and published via `InMemoryEventPublisher` (backed by Kotlin `Channel`). The `SubscriptionResolver` subscribes to this channel and forwards chunks to connected GraphQL WebSocket clients.

**Summarization strategy:** every 5th chapter triggers `SummarizationJob.checkAndSummarize()`. It queries the read model for the last 5 chapters, sends a summarization prompt to the AI provider, saves a `ChapterSummarized` event, and updates the `novel_summary_view` table. This keeps the AI generation context manageable by replacing raw chapter text with concise summaries.

**Error handling:** on failure, `ChapterGenerationFailed` is persisted. No automatic retry occurs. The client can manually retrigger generation.

---

## 4. CQRS Read/Write Separation

NovelFlow implements CQRS with separate write and read paths. The write side uses event sourcing with aggregates that emit domain events. The read side uses PostgreSQL view tables updated by a polling projector. Queries never touch the event store (with one exception: the event log timeline viewer).

```mermaid
graph TB
    subgraph "Write Side (Command)"
        direction TB
        W1[Client] -->|"GraphQL Mutation"| W2[GraphQL Resolver]
        W2 -->|"Builds command object"| W3[Command Bus]
        W3 -->|"Dispatches to handler"| W4[CommandHandler]
        W4 -->|"Loads & validates"| W5["Aggregate<br/>(Novel / Chapter)"]
        W5 -->|"applyChange()"| W6[Domain Events]
        W6 -->|"saveEvents()"| W7["PostgresEventStore<br/>(events table)"]
    end

    subgraph "Projection Layer (Async)"
        direction TB
        P1["EventPublisher<br/>(InMemoryEventPublisher)"] -->|"publish()"| P2["NovelProjector<br/>(polling loop)"]
        P2 -->|"periodic poll"| W7
        P2 -->|"INSERT/UPDATE"| R1["Read Model<br/>(novel_view, character_view,<br/>chapter_view, novel_summary_view)"]
    end

    subgraph "Read Side (Query)"
        direction TB
        R1 -->|"Query"| R2["Read Repository<br/>(PostgresNovelReadRepository<br/>PostgresChapterReadRepository)"]
        R2 -->|"Returns DTO"| R3[QueryHandler]
        R3 -->|"Returns read model"| R4[GraphQL Query Resolver]
        R4 -->|"GraphQL Query Response"| W1
    end

    subgraph "Event Log (Exception)"
        direction TB
        E1["GetEventLogHandler"] -->|"getEvents(aggregateId)"| W7
        E1 -->|"Returns event list"| E2[EventLog Timeline UI]
    end

    W6 -->|"publish(event)"| P1

    style W7 fill:#e1f5fe
    style R1 fill:#fff3e0
    style P2 fill:#f3e5f5
```

**Write path (left):**

1. Client sends a GraphQL mutation (`createNovel`, `addCharacter`, `generateChapter`, etc.)
2. The resolver builds a command object (`CreateNovelCommand`, `AddCharacterCommand`, etc.)
3. `InMemoryCommandBus.send(command)` finds the matching handler and delegates
4. The handler loads the aggregate from `PostgresEventStore.getEvents()`, rehydrates it, and calls the domain method
5. The aggregate validates invariants and emits domain events via `applyChange()`
6. The handler saves events to the `events` table with optimistic concurrency control
7. The handler publishes each event through `InMemoryEventPublisher`

**Projection layer (center, async):**

1. `InMemoryEventPublisher.publish()` notifies subscribers (including the `SubscriptionResolver` for real-time streaming)
2. `NovelProjector` runs a polling loop (`startPolling()`), calling `getEventsSince(lastEventId)` on a configurable interval
3. For each new event, the projector updates the appropriate read model table:
   - `NovelCreated` -> INSERT `novel_view`
   - `CharacterCreated` / `CharacterAdded` -> INSERT `character_view`
   - `ChapterAdded`  -> INSERT `chapter_view`, increment `novel_view.chapter_count`
   - `ChapterGenerationStarted`  -> UPDATE `chapter_view.status = 'GENERATING'`
   - `ChapterGenerationCompleted` -> UPDATE `chapter_view.content`, `status = 'COMPLETED'`
   - `ChapterGenerationFailed` -> UPDATE `chapter_view.status = 'FAILED'`
   - `NovelPublished` -> UPDATE `novel_view.status = 'PUBLISHED'`
4. The projector tracks its position via `lastEventId` stored in memory, resumed on restart from the event store

**Read path (right):**

1. Client sends a GraphQL query (`novel`, `novels`, `character`, `chapter`)
2. The resolver calls the appropriate query handler (`GetNovelHandler`, `ListNovelsHandler`, `GetChapterHandler`)
3. The handler queries the read model through repository interfaces (`NovelReadRepository`, `ChapterReadRepository`)
4. The repository implementation (`PostgresNovelReadRepository`, `PostgresChapterReadRepository`) runs SQL against the view tables
5. Results are returned as read model DTOs (`NovelReadModel`, `ChapterReadModel`, etc.)
6. The query handler returns the DTO to the resolver, which maps it to the GraphQL response

**Event log exception (right, bottom):**

`GetEventLogHandler` and the `eventLog(aggregateId)` / `novelTimeline(novelId)` queries bypass the read model entirely. They query `PostgresEventStore.getEvents()` directly to return the full event history. This is the only read path that touches the event store, used exclusively for the timeline debugging view.

**Key design decisions:**

- Write and read models are physically separate tables in the same PostgreSQL database. This is CQRS at the database level, not the infrastructure level.
- The projector is asynchronous and polling-based, meaning read models are eventually consistent. The delay is bounded by `PROJECTOR_POLL_INTERVAL_MS` (default 5000ms).
- Query handlers never load aggregates. They read directly from the view tables, avoiding event replay overhead.
- The frontend queries the read model for list/detail views and subscribes to `chapterTextStream` for real-time AI generation updates.

---

## Technology Stack Summary

| Layer | Technology | Purpose |
|-------|--------|--------|
| Build | Gradle 8.13 (Kotlin DSL) | Multi-module project management |
| Runtime | JDK 21 | Kotlin/JVM execution |
| HTTP Server | Ktor 3.0 | GraphQL endpoint, WebSocket subscriptions |
| GraphQL | graphql-kotlin-ktor-server 9.0.0 | Schema generation, resolver wiring |
| Database Access | Exposed (JetBrains) | Type-safe SQL DSL, table definitions |
| Connection Pool | HikariCP 5.1 | PostgreSQL connection pooling |
| Migrations | Flyway 10.x | Database schema versioning |
| Serialization | kotlinx.serialization | JSON event payloads |
| Coroutines | kotlinx.coroutines | Async AI pipeline, projector polling |
| AI Integration | OpenAI-compatible API | Streaming text generation |
| Frontend | Next.js 14 (App Router) | React-based UI |
| UI Styling | Tailwind CSS 3.4 | Utility-first CSS |
| GraphQL Client | Apollo Client 3.11 | Queries, mutations, subscriptions |
| WebSocket Protocol | graphql-ws | Subscription transport |
| Database | PostgreSQL 16 | Event store + read models |

---

## Backend Folder Structure

```
novelflow-backend/
  es-core/            Base framework: Aggregate, Event, EventStore, CommandBus, Projector
  domain/             Business logic: Novel, Chapter, domain events, invariants
  application/        Orchestration: command/query handlers, AI pipeline, ports, read models
  infrastructure/     Concrete implementations: PostgresEventStore, NovelProjector, OpenAIClient
  api/                HTTP layer: Ktor application, GraphQL resolvers, AppModule DI
  db/migration/       Flyway SQL migrations (V0 through V3)
```

## Frontend Folder Structure

```
novelflow-frontend/
  src/
    app/              Next.js App Router pages (novels/, novels/[id]/, chapters/)
    components/       React components (novel/, character/, chapter/, eventlog/)
    graphql/          Apollo queries, mutations, subscriptions
    contexts/         AuthContext (JWT token management)
    lib/              Apollo client setup, TypeScript types, provider wrappers
```
