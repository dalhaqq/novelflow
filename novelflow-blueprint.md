# NovelFlow — Complete Blueprint

> Portfolio project untuk Genki (Mid-Level Backend Developer)
> Stack: Kotlin + Ktor + PostgreSQL + GraphQL + Event Sourcing/CQRS + Next.js

---

## 1. Tujuan Project

Membangun AI-assisted novel writing platform yang menggunakan Event Sourcing sebagai core architecture.
Tujuan utama: mendemonstrasikan pemahaman mendalam tentang ES/CQRS dalam Kotlin — sama seperti yang Genki lakukan di sistem mereka sendiri.

### Kenapa tidak pakai Axon Framework
Axon menyembunyikan mechanics ES yang justru ingin didemonstrasikan. Genki membangun custom framework sendiri — dengan tidak memakai Axon, kita menunjukkan pemahaman yang sama. Axon tetap pilihan valid untuk production, tapi bukan untuk tujuan ini.

Kalimat untuk README:
> "I deliberately avoided Axon Framework to demonstrate a ground-up understanding of Event Sourcing mechanics — the same approach Genki took when building their custom framework."

---

## 2. Arsitektur Keseluruhan

```
CLIENT LAYER
├── Next.js UI (demo untuk orang lain)
└── GraphQL Playground (demo teknis)
         │
         │ GraphQL over HTTP + WebSocket
         ▼
KTOR SERVER
├── GraphQL Endpoint: /graphql
└── WebSocket Endpoint: /graphql/subscriptions
         │
    ┌────┴────┐
    ▼         ▼
COMMAND BUS   QUERY BUS
(Write Side)  (Read Side)
    │         │
    ▼         ▼
DOMAIN     READ MODELS
LAYER      (Projections)
    │
    ▼
EVENT STORE
(PostgreSQL)
    │
    ▼
PROJECTOR + AI PIPELINE
(Coroutines, Flow)
```

### Dependency antar modul
- `api` → `application`
- `application` → `domain` + `es-core`
- `infrastructure` → `application` + `domain` + `es-core`
- `domain` → `es-core`
- `es-core` → tidak ada dependency internal

**Aturan penting**: `domain` tidak boleh tahu tentang database, HTTP, atau AI.
`es-core` tidak boleh tahu tentang domain apapun.

---

## 3. Database Schema

### Write Side — Event Store

```sql
CREATE TABLE events (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_id  UUID NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,  -- 'Novel', 'Character', 'Chapter'
    event_type    VARCHAR(100) NOT NULL,  -- 'NovelCreated', 'CharacterKilled', dst
    event_data    JSONB NOT NULL,
    version       BIGINT NOT NULL,        -- per aggregate, mulai dari 1
    created_at    TIMESTAMPTZ DEFAULT now(),
    UNIQUE (aggregate_id, version)        -- optimistic locking
);

CREATE TABLE projector_offsets (
    projector_name VARCHAR(100) PRIMARY KEY,
    last_event_id  UUID NOT NULL,
    updated_at     TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE snapshots (
    aggregate_id   UUID PRIMARY KEY,
    aggregate_type VARCHAR(50) NOT NULL,
    state_data     JSONB NOT NULL,
    version        BIGINT NOT NULL,
    created_at     TIMESTAMPTZ DEFAULT now()
);
```

### Read Side — Projections

```sql
CREATE TABLE novel_view (
    id          UUID PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    genre       VARCHAR(100),
    status      VARCHAR(50) NOT NULL,  -- DRAFT, PUBLISHED, ARCHIVED
    author_id   UUID NOT NULL,
    chapter_count INT DEFAULT 0,
    created_at  TIMESTAMPTZ,
    updated_at  TIMESTAMPTZ
);

CREATE TABLE character_view (
    id           UUID PRIMARY KEY,
    novel_id     UUID NOT NULL REFERENCES novel_view(id),
    name         VARCHAR(255) NOT NULL,
    traits       TEXT[],
    backstory    TEXT,
    speech_style TEXT,
    is_alive     BOOLEAN DEFAULT true,
    created_at   TIMESTAMPTZ
);

CREATE TABLE chapter_view (
    id            UUID PRIMARY KEY,
    novel_id      UUID NOT NULL REFERENCES novel_view(id),
    order_index   INT NOT NULL,
    title         VARCHAR(255),
    content       TEXT,
    status        VARCHAR(50) NOT NULL,  -- PENDING, GENERATING, COMPLETED, FAILED
    summary       TEXT,
    is_summarized BOOLEAN DEFAULT false,
    created_at    TIMESTAMPTZ,
    updated_at    TIMESTAMPTZ
);

CREATE TABLE scene_character_view (
    chapter_id   UUID REFERENCES chapter_view(id),
    character_id UUID REFERENCES character_view(id),
    is_flashback BOOLEAN DEFAULT false,
    PRIMARY KEY (chapter_id, character_id)
);

CREATE TABLE novel_summary_view (
    id           UUID PRIMARY KEY,
    novel_id     UUID NOT NULL REFERENCES novel_view(id),
    from_chapter INT NOT NULL,
    to_chapter   INT NOT NULL,
    summary_text TEXT NOT NULL,
    created_at   TIMESTAMPTZ
);
```

---

## 4. Domain Events

```kotlin
// NOVEL
data class NovelCreated(val novelId: UUID, val title: String, val genre: String, val authorId: UUID)
data class NovelPublished(val novelId: UUID)
data class NovelArchived(val novelId: UUID)

// CHARACTER
data class CharacterCreated(
    val characterId: UUID, val novelId: UUID, val name: String,
    val traits: List<String>, val backstory: String?, val speechStyle: String?
)
data class CharacterRenamed(val characterId: UUID, val newName: String)
data class CharacterKilled(val characterId: UUID, val novelId: UUID, val killedInChapterId: UUID)

// CHAPTER
data class ChapterAdded(
    val chapterId: UUID, val novelId: UUID, val orderIndex: Int,
    val title: String, val activeCharacterIds: List<UUID>, val hasFlashbackIds: List<UUID>
)
data class ChapterGenerationStarted(
    val chapterId: UUID, val novelId: UUID,
    val instruction: String, val promptUsed: String
)
data class ChapterGenerationCompleted(val chapterId: UUID, val content: String, val tokenCount: Int)
data class ChapterGenerationFailed(val chapterId: UUID, val reason: String)
data class ChapterSummarized(
    val novelId: UUID, val fromChapter: Int,
    val toChapter: Int, val summaryText: String
)
```

---

## 5. Domain Invariants

### Novel Aggregate
1. Tidak bisa `addChapter` kalau status = ARCHIVED
2. Tidak bisa `publish` kalau `chapterCount = 0`
3. Tidak bisa `publish` kalau ada chapter dengan status = GENERATING
4. Title tidak boleh kosong

### Character (state di dalam Novel)
1. Name harus unik dalam satu novel
2. Character `isAlive = false` tidak bisa di-assign ke chapter baru KECUALI ada di `hasFlashbackIds`
3. Tidak bisa kill character yang sudah mati

### Chapter Aggregate
1. `orderIndex` harus sequential — tidak ada gap
2. `activeCharacterIds` hanya boleh berisi character `isAlive = true` ATAU ada di `hasFlashbackIds`
3. Tidak bisa trigger generation kalau status = GENERATING (prevent double-trigger)
4. Content tidak bisa di-overwrite kalau status = COMPLETED — harus buat chapter baru

---

## 6. Feature Flows

### Flow 1: Setup Novel
```
createNovel(title, genre)
  → validate title not empty
  → generate novelId (server-side UUID)
  → emit NovelCreated
  → Projector: INSERT INTO novel_view
```

### Flow 2: Add Character
```
addCharacter(novelId, name, traits, backstory, speechStyle)
  → load Novel aggregate (replay events)
  → validate novel exists & not ARCHIVED
  → validate name belum dipakai di novel ini
  → emit CharacterCreated
  → Projector: INSERT INTO character_view
```

### Flow 3: Add Chapter
```
addChapter(novelId, title, activeCharacterIds, flashbackIds?)
  → load Novel aggregate
  → validate novel status = DRAFT
  → validate tiap characterId:
      - milik novel ini?
      - isAlive = true? ATAU ada di flashbackIds?
  → hitung orderIndex otomatis (lastOrder + 1)
  → emit ChapterAdded
  → Projector: INSERT INTO chapter_view (status = PENDING)
              INSERT INTO scene_character_view
```

### Flow 4: Generate Chapter (CORE FLOW)
```
generateChapter(chapterId, instruction)
  → load Chapter aggregate
  → validate status != GENERATING
  → load Novel aggregate
  → validate novel status = DRAFT
  → emit ChapterGenerationStarted
  → Projector: UPDATE chapter_view SET status = GENERATING
  → return immediately { chapterId, status: "GENERATING" }

  [Async Coroutine]
  → ContextBuilder:
      - query novel_summary_view (summary chapter lama)
      - query chapter_view (3 chapter terakhir, raw content)
      - query character_view (active characters di chapter ini)
      - build prompt
  → Call AI Provider (streaming):
      - emit setiap chunk ke GraphQL Subscription
      - collect full text
  → On Success:
      - emit ChapterGenerationCompleted
      - Projector: UPDATE chapter_view SET content, status = COMPLETED
      - check: kalau chapter ke-5/10/15/... → trigger SummarizationJob
  → On Failure:
      - emit ChapterGenerationFailed
      - Projector: UPDATE chapter_view SET status = FAILED
```

### Flow 5: Summarization (Otomatis, tiap kelipatan 5 chapter)
```
SummarizationJob(novelId, fromChapter, toChapter)
  → query chapter_view: ambil content chapter X-Y
  → build summarization prompt
  → call AI
  → emit ChapterSummarized
  → Projector:
      - INSERT INTO novel_summary_view
      - UPDATE chapter_view SET is_summarized = true
```

### Flow 6: Publish Novel
```
publishNovel(novelId)
  → load Novel aggregate
  → validate chapterCount > 0
  → validate tidak ada chapter status = GENERATING
  → validate tidak ada chapter status = FAILED
  → emit NovelPublished
  → Projector: UPDATE novel_view SET status = PUBLISHED
```

---

## 7. Prompt Structure

```
[SYSTEM]
You are a professional fiction co-author. Write in the genre and
tone specified. Stay strictly consistent with the characters and
story context provided. Never contradict established facts.

[NOVEL CONTEXT]
Title: {novel.title}
Genre: {novel.genre}

[STORY SO FAR]
{summaries dari novel_summary_view, kalau ada}
{raw content 3 chapter terakhir yang belum di-summarize}

[ACTIVE CHARACTERS IN THIS SCENE]
{foreach character di activeCharacterIds}
- {name}: {traits joined by comma}
  Backstory: {backstory}
  Speaks like: "{speechStyle}"
{/foreach}

[DEAD CHARACTERS IN FLASHBACK (if any)]
{foreach character di flashbackIds}
- {name} (deceased): ...
{/foreach}

[CURRENT SCENE GOAL]
Chapter {orderIndex}: {chapter.title}
Instruction: {instruction}

[TASK]
Write approximately 600 words for this scene.
Maintain consistent character voices.
End with a hook that leads to the next scene.
```

---

## 8. GraphQL Schema

```graphql
type Mutation {
  createNovel(input: CreateNovelInput!): Novel!
  addCharacter(input: AddCharacterInput!): Character!
  killCharacter(novelId: ID!, characterId: ID!): Character!
  addChapter(input: AddChapterInput!): Chapter!
  generateChapter(chapterId: ID!, instruction: String!): GenerationStarted!
  publishNovel(novelId: ID!): Novel!
  archiveNovel(novelId: ID!): Novel!
}

type Query {
  novel(id: ID!): Novel
  novels: [Novel!]!
  character(id: ID!): Character
  chapter(id: ID!): Chapter
  eventLog(aggregateId: ID!): [DomainEvent!]!
  novelTimeline(novelId: ID!): [DomainEvent!]!
}

type Subscription {
  chapterTextStream(chapterId: ID!): TextChunk!
  chapterStatusChanged(chapterId: ID!): Chapter!
}

input CreateNovelInput { title: String!, genre: String! }
input AddCharacterInput {
  novelId: ID!, name: String!, traits: [String!]!,
  backstory: String, speechStyle: String
}
input AddChapterInput {
  novelId: ID!, title: String!,
  activeCharacterIds: [ID!]!, flashbackCharacterIds: [ID!]
}

type Novel {
  id: ID!, title: String!, genre: String!, status: NovelStatus!
  characters: [Character!]!, chapters: [Chapter!]!, summaries: [Summary!]!
}
type Character {
  id: ID!, name: String!, traits: [String!]!,
  backstory: String, speechStyle: String, isAlive: Boolean!
}
type Chapter {
  id: ID!, orderIndex: Int!, title: String!, content: String,
  status: ChapterStatus!, activeCharacters: [Character!]!,
  flashbackCharacters: [Character!]!, summary: String
}
type DomainEvent {
  id: ID!, aggregateId: ID!, aggregateType: String!,
  eventType: String!, eventData: String!, version: Int!, createdAt: String!
}
type GenerationStarted { chapterId: ID!, status: ChapterStatus!, message: String! }
type TextChunk { chapterId: ID!, chunk: String!, isDone: Boolean! }
type Summary { fromChapter: Int!, toChapter: Int!, summaryText: String! }

enum NovelStatus { DRAFT PUBLISHED ARCHIVED }
enum ChapterStatus { PENDING GENERATING COMPLETED FAILED }
```

---

## 9. Class Contracts per Modul

### Modul `es-core`

**`Event`** — Interface dasar semua domain events. Setiap event wajib punya `aggregateId` dan timestamp. Tidak ada business logic.

**`Aggregate<S>`** — Abstract class yang diextend semua domain aggregates. Menyimpan uncommitted events, menyediakan method `apply(event)` yang memanggil handler state dan menambahkan event ke uncommitted list. Bisa reconstruct state dari list events (rehydration).

**`EventStore`** — Interface untuk simpan dan ambil events. Harus bisa:
- Simpan list events dengan version check (optimistic locking — throw exception kalau version tidak cocok)
- Ambil semua events berdasarkan `aggregateId` mulai dari version tertentu
- Ambil semua events setelah event ID tertentu (untuk projector)

**`CommandBus`** — Interface sederhana. Terima command, temukan handler yang tepat, jalankan. Map dari command class ke handler.

**`CommandHandler<C>`** — Interface yang diimplementasi setiap handler. Satu handler untuk satu jenis command.

**`Projector`** — Abstract class untuk read model. Polling events baru dari EventStore berdasarkan offset, panggil handler per event type, simpan posisi event terakhir. Kalau crash dan restart, resume dari posisi terakhir.

**Exceptions**: `ConcurrencyException`, `AggregateNotFoundException`

---

### Modul `domain`

**`Novel`** (Aggregate) — State: `title`, `genre`, `status`, `chapterIds`, list `CharacterEntry`
- `create(title, genre)` → validate title not empty → emit `NovelCreated`
- `addCharacter(characterId, name, traits, backstory, speechStyle)` → validate not ARCHIVED, validate name unique → emit `CharacterCreated`
- `killCharacter(characterId)` → validate exists & isAlive → emit `CharacterKilled`
- `addChapter(title, activeCharacterIds, flashbackIds)` → validate status DRAFT, validate each characterId (exists in novel, isAlive OR in flashbackIds), auto-increment orderIndex → emit `ChapterAdded`
- `publish()` → validate chapterCount > 0, no GENERATING chapters → emit `NovelPublished`
- `archive()` → emit `NovelArchived`

**`Chapter`** (Aggregate) — State: `novelId`, `orderIndex`, `title`, `status`, `activeCharacterIds`, `flashbackCharacterIds`, `content`
- `startGeneration(instruction)` → validate status != GENERATING → emit `ChapterGenerationStarted`
- `completeGeneration(content)` → validate status == GENERATING → emit `ChapterGenerationCompleted`
- `failGeneration(reason)` → emit `ChapterGenerationFailed`

**`CharacterEntry`** — Value object di dalam Novel state. Fields: `characterId`, `name`, `traits`, `isAlive`. Tidak punya behavior, hanya data.

**Enums**: `NovelStatus` (DRAFT, PUBLISHED, ARCHIVED), `ChapterStatus` (PENDING, GENERATING, COMPLETED, FAILED)

**Exceptions**: `NovelNotFoundException`, `DuplicateCharacterNameException`, `InvalidChapterOrderException`, `CharacterAlreadyDeadException`

---

### Modul `application`

**`CreateNovelHandler`** — Terima `CreateNovelCommand(title, genre, authorId)`. Buat Novel aggregate baru, panggil `novel.create()`, simpan events.

**`AddCharacterHandler`** — Terima `AddCharacterCommand`. Load Novel via EventStore, panggil `novel.addCharacter()`, simpan events.

**`AddChapterHandler`** — Terima `AddChapterCommand`. Load Novel, validasi semua characterId, panggil `novel.addChapter()`, simpan events.

**`GenerateChapterHandler`** — Terima `GenerateChapterCommand(chapterId, instruction)`.
1. Load Chapter aggregate
2. Load Novel aggregate (untuk validasi status)
3. Panggil `chapter.startGeneration(instruction)`
4. Simpan event `ChapterGenerationStarted`
5. Return segera (tidak tunggu AI)
6. Launch coroutine → `AIGenerationPipeline`

**`AIGenerationPipeline`** — Async service:
1. Panggil `ContextBuilder` untuk build prompt
2. Panggil `AIClient` dengan prompt, terima response sebagai stream
3. Emit setiap chunk ke GraphQL subscription via `EventPublisher`
4. Sukses → `chapter.completeGeneration(content)` → simpan event
5. Gagal → `chapter.failGeneration(reason)` → simpan event
6. Cek apakah perlu trigger `SummarizationJob` (kelipatan 5)

**`ContextBuilder`** — Query Read Model (BUKAN EventStore langsung):
- `novel_summary_view` untuk summary lama
- `chapter_view` untuk 3 chapter terakhir raw content
- `character_view` untuk active characters
- Rakit menjadi prompt string sesuai template

**`SummarizationJob`** — Dipanggil tiap kelipatan 5 chapter. Ambil content dari `chapter_view`, kirim ke AI, simpan sebagai `ChapterSummarized` event, update Read Model.

**`GetNovelHandler`, `GetChapterHandler`, `ListNovelsHandler`** — Query langsung ke Read Model. Tidak pernah menyentuh EventStore.

**`GetEventLogHandler`** — Query langsung ke EventStore. Untuk tampilan timeline history di UI.

**Ports (interfaces yang diimplementasi infrastructure)**:
- `AIClient` — interface untuk call AI provider
- `NovelReadRepository` — query ke `novel_view` dan `character_view`
- `ChapterReadRepository` — query ke `chapter_view` dan `scene_character_view`
- `EventPublisher` — push update ke GraphQL subscription

**Read Models (data classes, bukan aggregates)**:
- `NovelReadModel`, `CharacterReadModel`, `ChapterReadModel`, `EventLogEntry`

---

### Modul `infrastructure`

**`PostgresEventStore`** — Implementasi `EventStore`. INSERT ke tabel `events` dengan optimistic locking: cek version terakhir untuk aggregate, kalau tidak cocok throw `ConcurrencyException`.

**`NovelProjector`** — Extends `Projector`. Update Read Model berdasarkan events:
- `NovelCreated` → INSERT `novel_view`
- `CharacterCreated` → INSERT `character_view`
- `CharacterKilled` → UPDATE `character_view` SET `isAlive=false`
- `ChapterAdded` → INSERT `chapter_view` (PENDING) + `scene_character_view`
- `ChapterGenerationStarted` → UPDATE `chapter_view` SET status=GENERATING
- `ChapterGenerationCompleted` → UPDATE `chapter_view` SET content, status=COMPLETED
- `ChapterGenerationFailed` → UPDATE `chapter_view` SET status=FAILED
- `ChapterSummarized` → INSERT `novel_summary_view`, UPDATE `chapter_view` SET `is_summarized=true`
- `NovelPublished` → UPDATE `novel_view` SET status=PUBLISHED

**`OpenAIClient`** — Implementasi `AIClient`. Wrapper untuk API provider. Handle HTTP, retry, timeout. Return `Flow<String>` untuk streaming.

**`PostgresNovelReadRepository`** — Implementasi `NovelReadRepository`. Query ke Read Model tables.

**`InMemoryEventPublisher`** — Implementasi `EventPublisher`. Pakai Kotlin `Channel` untuk broadcast chunks ke subscriber GraphQL subscription.

**`DatabaseConfig`** — Setup koneksi database.

**`MigrationRunner`** — Jalankan Flyway migrations saat aplikasi start.

**Tables (Exposed definitions)**: `EventsTable`, `ProjectorOffsetsTable`, `NovelViewTable`, `CharacterViewTable`, `ChapterViewTable`, `SceneCharacterViewTable`, `NovelSummaryViewTable`

---

### Modul `api`

**`Application.kt`** — Ktor entry point. Install plugins, setup routing.

**`GraphQLConfig`** — Setup schema, wiring semua resolver ke tipe GraphQL.

**`NovelResolver`** — GraphQL mutations dan queries untuk novel. Terjemahkan GraphQL input ke command object, lempar ke CommandBus, kembalikan result. Zero business logic.

**`ChapterResolver`** — Sama untuk chapter. Mutation `generateChapter` langsung return `{ chapterId, status: "GENERATING" }` tanpa tunggu AI.

**`SubscriptionResolver`** — Kelola GraphQL subscription untuk streaming teks. Teruskan chunks dari `AIGenerationPipeline` ke client yang subscribe via WebSocket.

**`AppModule.kt`** — Wiring semua dependency (manual DI atau Koin).

**Plugins**: `Routing.kt`, `Serialization.kt`, `StatusPages.kt`

---

## 10. Struktur Folder Backend

```
novelflow-backend/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
│
├── es-core/
│   ├── build.gradle.kts
│   └── src/main/kotlin/dev/novelflow/escore/
│       ├── Aggregate.kt
│       ├── Event.kt
│       ├── EventStore.kt
│       ├── CommandBus.kt
│       ├── CommandHandler.kt
│       ├── Projector.kt
│       └── exceptions/
│           ├── ConcurrencyException.kt
│           └── AggregateNotFoundException.kt
│
├── domain/
│   ├── build.gradle.kts
│   └── src/main/kotlin/dev/novelflow/domain/
│       ├── novel/
│       │   ├── Novel.kt
│       │   ├── NovelStatus.kt
│       │   └── CharacterEntry.kt
│       ├── chapter/
│       │   ├── Chapter.kt
│       │   └── ChapterStatus.kt
│       ├── events/
│       │   ├── NovelEvents.kt
│       │   ├── CharacterEvents.kt
│       │   └── ChapterEvents.kt
│       └── exceptions/
│           ├── NovelNotFoundException.kt
│           ├── DuplicateCharacterNameException.kt
│           ├── InvalidChapterOrderException.kt
│           └── CharacterAlreadyDeadException.kt
│
├── application/
│   ├── build.gradle.kts
│   └── src/main/kotlin/dev/novelflow/application/
│       ├── command/
│       │   ├── novel/
│       │   │   ├── CreateNovelCommand.kt
│       │   │   ├── CreateNovelHandler.kt
│       │   │   ├── AddCharacterCommand.kt
│       │   │   ├── AddCharacterHandler.kt
│       │   │   ├── KillCharacterCommand.kt
│       │   │   ├── KillCharacterHandler.kt
│       │   │   ├── PublishNovelCommand.kt
│       │   │   └── PublishNovelHandler.kt
│       │   └── chapter/
│       │       ├── AddChapterCommand.kt
│       │       ├── AddChapterHandler.kt
│       │       ├── GenerateChapterCommand.kt
│       │       └── GenerateChapterHandler.kt
│       ├── query/
│       │   ├── GetNovelQuery.kt + GetNovelHandler.kt
│       │   ├── GetChapterQuery.kt + GetChapterHandler.kt
│       │   ├── ListNovelsQuery.kt + ListNovelsHandler.kt
│       │   └── GetEventLogQuery.kt + GetEventLogHandler.kt
│       ├── readmodel/
│       │   ├── NovelReadModel.kt
│       │   ├── CharacterReadModel.kt
│       │   ├── ChapterReadModel.kt
│       │   └── EventLogEntry.kt
│       └── port/
│           ├── AIClient.kt
│           ├── NovelReadRepository.kt
│           ├── ChapterReadRepository.kt
│           └── EventPublisher.kt
│
├── infrastructure/
│   ├── build.gradle.kts
│   └── src/main/kotlin/dev/novelflow/infrastructure/
│       ├── persistence/
│       │   ├── PostgresEventStore.kt
│       │   ├── NovelProjector.kt
│       │   └── tables/
│       │       ├── EventsTable.kt
│       │       ├── ProjectorOffsetsTable.kt
│       │       ├── NovelViewTable.kt
│       │       ├── CharacterViewTable.kt
│       │       ├── ChapterViewTable.kt
│       │       ├── SceneCharacterViewTable.kt
│       │       └── NovelSummaryViewTable.kt
│       ├── repository/
│       │   ├── PostgresNovelReadRepository.kt
│       │   └── PostgresChapterReadRepository.kt
│       ├── ai/
│       │   ├── OpenAIClient.kt
│       │   ├── ContextBuilder.kt
│       │   └── SummarizationJob.kt
│       ├── pubsub/
│       │   └── InMemoryEventPublisher.kt
│       └── config/
│           ├── DatabaseConfig.kt
│           └── MigrationRunner.kt
│
├── api/
│   ├── build.gradle.kts
│   └── src/main/kotlin/dev/novelflow/api/
│       ├── Application.kt
│       ├── graphql/
│       │   ├── GraphQLConfig.kt
│       │   ├── resolver/
│       │   │   ├── NovelResolver.kt
│       │   │   ├── ChapterResolver.kt
│       │   │   └── SubscriptionResolver.kt
│       │   └── type/
│       │       ├── NovelTypes.kt
│       │       ├── CharacterTypes.kt
│       │       ├── ChapterTypes.kt
│       │       └── EventLogTypes.kt
│       ├── plugin/
│       │   ├── Routing.kt
│       │   ├── Serialization.kt
│       │   └── StatusPages.kt
│       └── di/
│           └── AppModule.kt
│
└── db/
    └── migration/
        ├── V1__create_event_store.sql
        ├── V2__create_read_model.sql
        └── V3__create_projector_offsets.sql
```

---

## 11. Struktur Folder Frontend

```
novelflow-frontend/
├── package.json
├── next.config.ts
└── src/
    ├── app/
    │   ├── layout.tsx
    │   ├── page.tsx                      # redirect ke /novels
    │   ├── novels/
    │   │   ├── page.tsx                  # list novels
    │   │   ├── new/page.tsx              # form create novel
    │   │   └── [id]/
    │   │       ├── page.tsx              # novel detail (tab: characters, chapters)
    │   │       └── chapters/[chapterId]/page.tsx
    ├── components/
    │   ├── novel/ (NovelCard, NovelForm, NovelStatusBadge)
    │   ├── character/ (CharacterList, CharacterForm, CharacterCard)
    │   ├── chapter/ (ChapterList, ChapterForm, ChapterContent, GenerationStream)
    │   └── eventlog/ (EventLogTimeline)   ← penting untuk demo
    ├── graphql/
    │   ├── client.ts                     # Apollo Client setup
    │   ├── mutations/ (createNovel, addCharacter, addChapter, generateChapter)
    │   ├── queries/ (getNovel, listNovels, getChapter, getEventLog)
    │   └── subscriptions/ (chapterTextStream)
    └── lib/
        └── apolloProvider.tsx
```

---

## 12. Urutan Build

```
Phase 1 — es-core
  Aggregate, EventStore interface, CommandBus, Projector base, Exceptions

Phase 2 — domain
  Novel aggregate + semua invariants
  Chapter aggregate + semua invariants
  Semua domain events (sealed classes)

Phase 3 — infrastructure (persistence only dulu)
  PostgresEventStore implementation
  Tabel Exposed definitions
  Database migration files
  NovelProjector

Phase 4 — application
  Semua command handlers
  ContextBuilder
  AIGenerationPipeline
  SummarizationJob
  Query handlers
  Port interfaces

Phase 5 — infrastructure (sisanya)
  OpenAIClient (streaming)
  PostgresNovelReadRepository
  InMemoryEventPublisher

Phase 6 — api
  GraphQL schema
  Semua resolver
  Subscription handler
  AppModule (DI wiring)

Phase 7 — frontend
  Apollo Client setup
  Halaman novels list + create
  Novel detail + character + chapter tabs
  Chapter generation + streaming view
  EventLog timeline viewer

Phase 8 — polish
  README dengan penjelasan arsitektur
  Diagram dependency antar modul
  Agentic development log (screenshot prompt yang dipakai)
  Postman collection
```

---

## 13. Penjelasan Gradle vs Package

`es-core` adalah **nama modul Gradle** — untuk build system, supaya modul lain bisa depend dengan `implementation(project(":es-core"))`.

`dev.novelflow.escore` adalah **package name Kotlin** — yang ditulis di atas setiap file: `package dev.novelflow.escore`.

Struktur folder wajib: `es-core/src/main/kotlin/dev/novelflow/escore/` karena Gradle butuh `src/main/kotlin` sebagai root source set.

```
settings.gradle.kts isi:
rootProject.name = "novelflow-backend"
include("es-core", "domain", "application", "infrastructure", "api")
```

---

## 14. Tiga Hal yang Harus Ada di README

1. **Kenapa tidak pakai Axon** — jelaskan trade-off, tunjukkan kamu berpikir bukan copy-paste
2. **Summarization strategy** — diagram bagaimana context window dikelola (summary lama + raw 3 chapter terakhir)
3. **Agentic development log** — screenshot prompt yang dipakai untuk generate boilerplate, tunjukkan bagian mana yang dirancang manual

---

*Generated from NovelFlow architecture session. Last updated: Juni 2026.*
