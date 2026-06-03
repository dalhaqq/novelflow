package dev.novelflow.application.query.handler

import dev.novelflow.application.query.EventLogEntry
import dev.novelflow.application.query.GetEventLogQuery
import dev.novelflow.application.query.PaginatedResult
import dev.novelflow.domain.event.ChapterAdded
import dev.novelflow.domain.event.CharacterAdded
import dev.novelflow.domain.event.CharacterKilled
import dev.novelflow.domain.event.NovelArchived
import dev.novelflow.domain.event.NovelCreated
import dev.novelflow.domain.event.NovelPublished
import dev.novelflow.domain.event.NovelUnpublished
import dev.novelflow.es.Event
import dev.novelflow.es.EventStore

class GetEventLogHandler(
    private val eventStore: EventStore,
) {
    suspend fun handle(query: GetEventLogQuery): PaginatedResult<EventLogEntry> {
        val events = if (query.after != null) {
            eventStore.getEventsSince(query.after, query.first + 1)
        } else {
            val all = eventStore.getEvents(query.aggregateId)
            all.take(query.first + 1)
        }

        val items = if (events.size > query.first) events.dropLast(1) else events
        val hasMore = events.size > query.first
        val endCursor = items.lastOrNull()?.eventId

        return PaginatedResult(
            items = items.map { it.toEventLogEntry() },
            hasMore = hasMore,
            endCursor = endCursor,
        )
    }

    private fun Event.toEventLogEntry(): EventLogEntry = EventLogEntry(
        eventId = eventId,
        aggregateId = aggregateId,
        eventType = eventType,
        data = extractData(),
        version = version,
        createdAt = timestamp,
    )

    private fun Event.extractData(): Map<String, Any?> = when (this) {
        is NovelCreated -> mapOf(
            "title" to title,
            "genre" to genre,
            "authorId" to authorId,
        )
        is CharacterAdded -> mapOf(
            "characterId" to characterId,
            "name" to name,
            "traits" to traits,
            "backstory" to backstory,
            "speechStyle" to speechStyle,
        )
        is CharacterKilled -> mapOf(
            "characterId" to characterId,
            "killedInChapterId" to killedInChapterId,
        )
        is ChapterAdded -> mapOf(
            "chapterId" to chapterId,
            "title" to title,
            "orderIndex" to orderIndex,
        )
        is NovelPublished -> emptyMap()
        is NovelUnpublished -> emptyMap()
        is NovelArchived -> emptyMap()
        else -> emptyMap()
    }
}
