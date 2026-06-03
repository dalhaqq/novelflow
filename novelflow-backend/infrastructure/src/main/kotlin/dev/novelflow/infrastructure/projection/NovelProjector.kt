package dev.novelflow.infrastructure.projection

import dev.novelflow.domain.event.*
import dev.novelflow.es.Event
import dev.novelflow.es.EventStore
import dev.novelflow.es.Projector
import dev.novelflow.infrastructure.persistence.tables.CharacterViewTable
import dev.novelflow.infrastructure.persistence.tables.ChapterViewTable
import dev.novelflow.infrastructure.persistence.tables.NovelViewTable
import dev.novelflow.infrastructure.persistence.tables.ProjectorOffsetsTable
import dev.novelflow.infrastructure.persistence.tables.SceneCharacterViewTable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.upsert
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import javax.sql.DataSource

/**
 * Polling-based projector that reads domain events from [EventStore] and
 * updates the read model view tables (novel_view, character_view, chapter_view).
 *
 * Inherits offset tracking via [Projector.getLastEventId] / [Projector.setLastEventId].
 * Call [startPolling] to begin the periodic poll loop.
 */
class NovelProjector(
    private val eventStore: EventStore,
    dataSource: DataSource,
    private val pollIntervalMs: Long = 5000,
) : Projector() {

    override val name: String = "NovelProjector"

    private val database = Database.connect(dataSource)
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Loads new events from the event store since the last processed event.
     * Returns an empty list on first run (no offset persisted yet).
     */
    override suspend fun loadNewEvents(eventStore: EventStore): List<Event> {
        return eventStore.getEventsSince(getLastEventId())
    }

    /**
     * Projects a single domain event to the appropriate read model table(s).
     * All mutations run inside a single [transaction] bound to [database].
     */
    override suspend fun project(event: Event) {
        transaction(database) {
            when (event) {
                // ── Novel aggregate events ──────────────────────────────────

                is NovelCreated -> {
                    NovelViewTable.upsert {
                        it[id] = UUID.fromString(event.aggregateId)
                        it[title] = event.title
                        it[genre] = event.genre
                        it[authorId] = UUID.fromString(event.authorId)
                        it[status] = "DRAFT"
                        it[chapterCount] = 0
                        it[createdAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is CharacterAdded -> {
                    CharacterViewTable.upsert {
                        it[id] = UUID.fromString(event.characterId)
                        it[novelId] = UUID.fromString(event.aggregateId)
                        it[name] = event.name
                        it[traits] = json.encodeToString(event.traits)
                        it[backstory] = event.backstory
                        it[speechStyle] = event.speechStyle
                        it[isAlive] = true
                        it[createdAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is CharacterKilled -> {
                    CharacterViewTable.update(
                        where = { CharacterViewTable.id eq UUID.fromString(event.characterId) },
                    ) {
                        it[isAlive] = false
                    }
                }

                is ChapterAdded -> {
                    val chapterUuid = UUID.fromString(event.chapterId)
                    val novelUuid = UUID.fromString(event.aggregateId)

                    // Upsert chapter row (ChapterCreated from Character aggregate may already have created it)
                    ChapterViewTable.upsert {
                        it[id] = chapterUuid
                        it[novelId] = novelUuid
                        it[orderIndex] = event.orderIndex
                        it[title] = event.title
                        it[status] = "PENDING"
                        it[isSummarized] = false
                        it[plot] = event.plot
                        it[createdAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }

                    // Persist character-chapter associations (idempotent - upsert with composite PK)
                    val seenChars = mutableSetOf<String>()
                    event.characterIds.forEach { charId ->
                        if (charId !in seenChars) {
                            SceneCharacterViewTable.upsert(
                                SceneCharacterViewTable.chapterId,
                                SceneCharacterViewTable.characterId,
                            ) {
                                it[chapterId] = chapterUuid
                                it[characterId] = UUID.fromString(charId)
                                it[isFlashback] = false
                            }
                            seenChars.add(charId)
                        }
                    }
                    event.flashbackCharacterIds.forEach { charId ->
                        if (charId !in seenChars) {
                            SceneCharacterViewTable.upsert(
                                SceneCharacterViewTable.chapterId,
                                SceneCharacterViewTable.characterId,
                            ) {
                                it[chapterId] = chapterUuid
                                it[characterId] = UUID.fromString(charId)
                                it[isFlashback] = true
                            }
                            seenChars.add(charId)
                        }
                    }

                    // Reconcile chapter_count from actual rows (idempotent)
                    val actualCount = ChapterViewTable.selectAll()
                        .where { ChapterViewTable.novelId eq novelUuid }
                        .count()
                    NovelViewTable.update(
                        where = { NovelViewTable.id eq novelUuid },
                    ) {
                        it[chapterCount] = actualCount.toInt()
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is NovelPublished -> {
                    NovelViewTable.update(
                        where = { NovelViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        it[status] = "PUBLISHED"
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is NovelUnpublished -> {
                    NovelViewTable.update(
                        where = { NovelViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        it[status] = "DRAFT"
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is NovelArchived -> {
                    NovelViewTable.update(
                        where = { NovelViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        it[status] = "ARCHIVED"
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                // ── Chapter aggregate events ────────────────────────────────

                is ChapterCreated -> {
                    // Chapter aggregate creates the chapter row in the view.
                    // ChapterAdded (Novel aggregate) may also insert a row for
                    // the same chapter UUID; a PK conflict means both fired
                    // and the view will have one row either way.
                    ChapterViewTable.upsert {
                        it[id] = UUID.fromString(event.aggregateId)
                        it[novelId] = UUID.fromString(event.novelId)
                        it[orderIndex] = event.orderIndex
                        it[title] = event.title
                        it[status] = "PENDING"
                        it[isSummarized] = false
                        it[createdAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is ChapterGenerationStarted -> {
                    ChapterViewTable.update(
                        where = { ChapterViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        it[status] = "GENERATING"
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is ChapterGenerationCompleted -> {
                    ChapterViewTable.update(
                        where = { ChapterViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        it[status] = "COMPLETED"
                        it[content] = event.content
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is ChapterGenerationFailed -> {
                    ChapterViewTable.update(
                        where = { ChapterViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        it[status] = "FAILED"
                        it[updatedAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                // ── Character aggregate events ──────────────────────────────

                is CharacterCreated -> {
                    CharacterViewTable.upsert {
                        it[id] = UUID.fromString(event.aggregateId)
                        it[novelId] = UUID.fromString(event.novelId)
                        it[name] = event.name
                        it[traits] = json.encodeToString(event.traits)
                        it[backstory] = event.backstory
                        it[speechStyle] = event.speechStyle
                        it[isAlive] = true
                        it[createdAt] = event.timestamp.atZone(ZoneOffset.UTC).toLocalDateTime()
                    }
                }

                is CharacterUpdated -> {
                    CharacterViewTable.update(
                        where = { CharacterViewTable.id eq UUID.fromString(event.aggregateId) },
                    ) {
                        event.name?.let { nameVal ->
                            it[CharacterViewTable.name] = nameVal
                        }
                        event.traits?.let { traitsVal ->
                            it[CharacterViewTable.traits] = json.encodeToString(traitsVal)
                        }
                        event.backstory?.let { backstoryVal ->
                            it[CharacterViewTable.backstory] = backstoryVal
                        }
                        event.speechStyle?.let { speechStyleVal ->
                            it[CharacterViewTable.speechStyle] = speechStyleVal
                        }
                    }
                }

                // ── Skipped events ──────────────────────────────────────────

                is ChapterContentStreamed -> {}

                else -> {
                    /* Events not relevant to read models */
                }
            }
        }
    }

    /**
     * Launches a coroutine that polls [EventStore] for new events every
     * [pollIntervalMs] milliseconds. Runs until the [scope] is cancelled.
     */
    fun startPolling(scope: CoroutineScope) {
        scope.launch {
            restoreOffset()
            while (isActive) {
                processEvents(eventStore)
                persistOffset()
                delay(pollIntervalMs)
            }
        }
    }

    private fun restoreOffset() {
        transaction(database) {
            val row = ProjectorOffsetsTable.selectAll()
                .where { ProjectorOffsetsTable.projectorName eq name }
                .singleOrNull()
            val offset = row?.get(ProjectorOffsetsTable.lastEventId)?.toString()
            if (offset != null) setLastEventId(offset)
        }
    }

    private suspend fun persistOffset() {
        val offset = getLastEventId()
        transaction(database) {
            ProjectorOffsetsTable.upsert(ProjectorOffsetsTable.projectorName) {
                it[projectorName] = name
                it[lastEventId] = offset?.let { UUID.fromString(it) }
                it[updatedAt] = LocalDateTime.now()
            }
        }
    }
}
