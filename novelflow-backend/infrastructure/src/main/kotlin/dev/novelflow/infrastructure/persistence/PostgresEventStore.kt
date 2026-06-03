package dev.novelflow.infrastructure.persistence

import dev.novelflow.domain.event.ChapterAdded
import dev.novelflow.domain.event.ChapterContentStreamed
import dev.novelflow.domain.event.ChapterCreated
import dev.novelflow.domain.event.ChapterGenerationCompleted
import dev.novelflow.domain.event.ChapterGenerationFailed
import dev.novelflow.domain.event.ChapterGenerationStarted
import dev.novelflow.domain.event.CharacterAdded as NovelCharacterAdded
import dev.novelflow.domain.event.CharacterKilled
import dev.novelflow.domain.event.CharacterCreated
import dev.novelflow.domain.event.CharacterUpdated
import dev.novelflow.domain.event.NovelArchived
import dev.novelflow.domain.event.NovelCreated
import dev.novelflow.domain.event.NovelPublished
import dev.novelflow.domain.event.NovelUnpublished
import dev.novelflow.es.ConcurrencyException
import dev.novelflow.es.Event
import dev.novelflow.es.EventStore
import dev.novelflow.infrastructure.persistence.tables.EventsTable
import dev.novelflow.infrastructure.persistence.tables.SnapshotsTable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.upsert
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

/**
 * PostgreSQL-backed event store implementing [EventStore].
 *
 * Stores events as JSON-serialized rows in the `events` table.
 * Uses Exposed for query construction and HikariCP via [DataSource] for connection pooling.
 */
class PostgresEventStore(
    dataSource: DataSource,
    private val json: Json = Json {
        serializersModule = SerializersModule {
            contextual(InstantSerializer)
        }
        ignoreUnknownKeys = true
    }
) : EventStore {

    private val db: Database = Database.connect(dataSource)

    override suspend fun saveEvents(aggregateId: String, events: List<Event>, expectedVersion: Long) {
        transaction(db) {
            val aggregateUuid = UUID.fromString(aggregateId)

            // Concurrency check: ensure the aggregate hasn't advanced past expectedVersion
            val currentMaxVersion = EventsTable.selectAll()
                .where { EventsTable.aggregateId eq aggregateUuid }
                .map { row -> row[EventsTable.version] }
                .maxOrNull() ?: 0L

            if (currentMaxVersion > expectedVersion) {
                throw ConcurrencyException(aggregateId, expectedVersion, currentMaxVersion)
            }

            // Persist events with sequential versions starting from expectedVersion + 1
            var seq = expectedVersion
            for (event in events) {
                seq++
                EventsTable.insert {
                    it[EventsTable.id] = UUID.fromString(event.eventId)
                    it[EventsTable.aggregateId] = UUID.fromString(event.aggregateId)
                    it[EventsTable.aggregateType] = event.aggregateType
                    it[EventsTable.eventType] = event.eventType
                    it[EventsTable.eventData] = serializeEvent(event)
                    it[EventsTable.version] = seq
                }
            }

            // Auto-snapshot every 10 events per aggregate (version tracking only — state_data
            // is populated by the handler via saveSnapshot after generating the full state)
            if (seq > 0 && seq % 10L == 0L) {
                val lastEvent = events.last()
                SnapshotsTable.upsert(SnapshotsTable.aggregateId) {
                    it[SnapshotsTable.id] = java.util.UUID.randomUUID()
                    it[SnapshotsTable.aggregateId] = aggregateUuid
                    it[SnapshotsTable.lastEventId] = UUID.fromString(lastEvent.eventId)
                    it[SnapshotsTable.lastEventVersion] = seq
                    it[SnapshotsTable.updatedAt] = java.time.LocalDateTime.now()
                }
            }
        }
    }

    override suspend fun getEvents(aggregateId: String): List<Event> {
        return transaction(db) {
            EventsTable.selectAll()
                .where { EventsTable.aggregateId eq UUID.fromString(aggregateId) }
                .orderBy(EventsTable.version to SortOrder.ASC)
                .map { row -> rowToEvent(row) }
        }
    }

    override suspend fun getEventsSince(eventId: String?, limit: Int): List<Event> {
        return transaction(db) {
            if (eventId == null) {
                // First run: return the oldest `limit` events globally
                return@transaction EventsTable.selectAll()
                    .orderBy(EventsTable.createdAt to SortOrder.ASC, EventsTable.version to SortOrder.ASC)
                    .take(limit)
                    .map { row -> rowToEvent(row) }
            }

            // Locate the source event by ID (different aggregates allowed — projector needs global ordering)
            val sourceEvent = EventsTable.selectAll()
                .where { EventsTable.id eq UUID.fromString(eventId) }
                .singleOrNull() ?: return@transaction emptyList()

            val sourceCreatedAt = sourceEvent[EventsTable.createdAt]
            val sourceVersion = sourceEvent[EventsTable.version]

            EventsTable.selectAll()
                .where {
                    Op.build {
                        (EventsTable.createdAt greater sourceCreatedAt) or
                            ((EventsTable.createdAt eq sourceCreatedAt) and (EventsTable.version greater sourceVersion))
                    }
                }
                .orderBy(EventsTable.createdAt to SortOrder.ASC, EventsTable.version to SortOrder.ASC)
                .take(limit)
                .map { row -> rowToEvent(row) }
    }
}

override suspend fun getEventsAfterVersion(aggregateId: String, afterVersion: Long): List<Event> {
        return transaction(db) {
            EventsTable.selectAll()
                .where {
                    (EventsTable.aggregateId eq UUID.fromString(aggregateId)) and
                        (EventsTable.version greater afterVersion)
                }
                .orderBy(EventsTable.version to SortOrder.ASC)
                .map { row -> rowToEvent(row) }
        }
    }

    override suspend fun saveSnapshot(aggregateId: String, lastEventId: String, lastEventVersion: Long, stateJson: String?) {
        transaction(db) {
            SnapshotsTable.upsert(SnapshotsTable.aggregateId) {
                it[SnapshotsTable.id] = java.util.UUID.randomUUID()
                it[SnapshotsTable.aggregateId] = UUID.fromString(aggregateId)
                it[SnapshotsTable.lastEventId] = UUID.fromString(lastEventId)
                it[SnapshotsTable.lastEventVersion] = lastEventVersion
                it[SnapshotsTable.stateData] = stateJson
                it[SnapshotsTable.updatedAt] = java.time.LocalDateTime.now()
            }
        }
    }

    override suspend fun getLatestSnapshotVersion(aggregateId: String): Long? {
        return transaction(db) {
            SnapshotsTable.selectAll()
                .where { SnapshotsTable.aggregateId eq UUID.fromString(aggregateId) }
                .map { row -> row[SnapshotsTable.lastEventVersion] }
                .singleOrNull()
        }
    }

    override suspend fun loadSnapshotState(aggregateId: String): String? {
        return transaction(db) {
            SnapshotsTable.selectAll()
                .where { SnapshotsTable.aggregateId eq UUID.fromString(aggregateId) }
                .map { row -> row[SnapshotsTable.stateData] }
                .singleOrNull()
        }
    }

    // ---- Serialization helpers ----

    private fun serializeEvent(event: Event): String = when (event) {
        is NovelCreated -> json.encodeToString(event)
        is NovelCharacterAdded -> json.encodeToString(event)
        is CharacterKilled -> json.encodeToString(event)
        is ChapterAdded -> json.encodeToString(event)
        is NovelPublished -> json.encodeToString(event)
        is NovelUnpublished -> json.encodeToString(event)
        is NovelArchived -> json.encodeToString(event)
        is ChapterCreated -> json.encodeToString(event)
        is ChapterGenerationStarted -> json.encodeToString(event)
        is ChapterGenerationCompleted -> json.encodeToString(event)
        is ChapterGenerationFailed -> json.encodeToString(event)
        is ChapterContentStreamed -> json.encodeToString(event)
        is CharacterCreated -> json.encodeToString(event)
        is CharacterUpdated -> json.encodeToString(event)
        else -> throw IllegalArgumentException("Unknown event type: ${event.eventType}")
    }

    private fun rowToEvent(row: ResultRow): Event {
        val eventData = row[EventsTable.eventData]
        val eventType = row[EventsTable.eventType]
            ?: throw IllegalArgumentException("Missing event type in row ${row[EventsTable.id]}")

        return when (eventType) {
            "NovelCreated" -> json.decodeFromString<NovelCreated>(eventData)
            "CharacterAdded" -> json.decodeFromString<NovelCharacterAdded>(eventData)
            "CharacterKilled" -> json.decodeFromString<CharacterKilled>(eventData)
            "ChapterAdded" -> json.decodeFromString<ChapterAdded>(eventData)
            "NovelPublished" -> json.decodeFromString<NovelPublished>(eventData)
            "NovelUnpublished" -> json.decodeFromString<NovelUnpublished>(eventData)
            "NovelArchived" -> json.decodeFromString<NovelArchived>(eventData)
            "ChapterCreated" -> json.decodeFromString<ChapterCreated>(eventData)
            "ChapterGenerationStarted" -> json.decodeFromString<ChapterGenerationStarted>(eventData)
            "ChapterGenerationCompleted" -> json.decodeFromString<ChapterGenerationCompleted>(eventData)
            "ChapterGenerationFailed" -> json.decodeFromString<ChapterGenerationFailed>(eventData)
            "ChapterContentStreamed" -> json.decodeFromString<ChapterContentStreamed>(eventData)
            "CharacterCreated" -> json.decodeFromString<CharacterCreated>(eventData)
            "CharacterUpdated" -> json.decodeFromString<CharacterUpdated>(eventData)
            else -> throw IllegalArgumentException("Unknown event type: $eventType")
        }
    }
}

/**
 * Custom [KSerializer] for [Instant] that serializes to ISO-8601 string.
 *
 * Registered contextually to satisfy `@Contextual` annotations on domain event [Instant] fields.
 */
private object InstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Instant {
        return Instant.parse(decoder.decodeString())
    }
}
