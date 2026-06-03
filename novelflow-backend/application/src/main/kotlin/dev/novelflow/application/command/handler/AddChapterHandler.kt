package dev.novelflow.application.command.handler

import dev.novelflow.application.command.AddChapterCommand
import dev.novelflow.domain.aggregate.Chapter
import dev.novelflow.domain.aggregate.Novel
import dev.novelflow.domain.event.ChapterAdded
import dev.novelflow.domain.event.ChapterCreated
import dev.novelflow.domain.event.NovelEvent
import dev.novelflow.domain.exception.NovelException
import dev.novelflow.es.AggregateNotFoundException
import dev.novelflow.es.CommandHandler
import dev.novelflow.es.EventPublisher
import dev.novelflow.es.EventStore
import java.util.UUID

class AddChapterHandler(
    private val eventStore: EventStore,
    private val eventPublisher: EventPublisher,
    private val getUserId: suspend () -> String,
) : CommandHandler<AddChapterCommand> {

    override suspend fun handle(command: AddChapterCommand): String {
        val userId = getUserId()
        val (novelId, title, characterIds, flashbackCharacterIds, plot) = command

        val snapshotJson = eventStore.loadSnapshotState(novelId)
        val snapshotVersion = eventStore.getLatestSnapshotVersion(novelId)
        val novel = Novel()

        if (snapshotJson != null && snapshotVersion != null) {
            novel.restoreSnapshot(snapshotJson)
            val eventsSince = eventStore.getEventsAfterVersion(novelId, snapshotVersion)
            novel.rehydrate(eventsSince as List<NovelEvent>, fromVersion = snapshotVersion)
        } else {
            val events = eventStore.getEvents(novelId)
            if (events.isEmpty()) {
                throw AggregateNotFoundException(novelId, "Novel")
            }
            novel.rehydrate(events as List<NovelEvent>)
        }

        if (novel.authorId != userId) {
            throw NovelException("Forbidden: you do not own this novel")
        }

        val allCharacterIds = characterIds + flashbackCharacterIds
        for (id in allCharacterIds) {
            if (novel.getCharacter(id) == null) {
                throw NovelException("Character $id not found in novel $novelId")
            }
        }

        val flashbackSet = flashbackCharacterIds.toSet()
        for (id in characterIds) {
            val character = novel.getCharacter(id)!!
            if (!character.isAlive && id !in flashbackSet) {
                throw NovelException(
                    "Character $id is dead and can only appear in flashbackCharacterIds"
                )
            }
        }

        val novelExpectedVersion = novel.version
        val chapterId = UUID.randomUUID().toString()
        val orderIndex = novel.chapterCount + 1

        novel.addChapter(chapterId, title, orderIndex, characterIds, flashbackCharacterIds, plot)

        val chapter = Chapter.create(
            id = chapterId,
            novelId = novelId,
            title = title,
            orderIndex = orderIndex,
        )
        val chapterExpectedVersion = chapter.version

        val novelUncommitted = novel.uncommittedEvents
        val savedNovelEvents = novelUncommitted.mapIndexed { index, event ->
            val newVersion = novelExpectedVersion + 1 + index
            when (event) {
                is ChapterAdded -> event.copy(version = newVersion)
                else -> event
            }
        }
        eventStore.saveEvents(novelId, savedNovelEvents, novelExpectedVersion)
        savedNovelEvents.forEach { eventPublisher.publish(it) }
        novel.markCommitted()

        val finalVersion = savedNovelEvents.last().version
        if (finalVersion > 0 && finalVersion % 10L == 0L) {
            eventStore.saveSnapshot(
                aggregateId = novelId,
                lastEventId = savedNovelEvents.last().eventId,
                lastEventVersion = finalVersion,
                stateJson = novel.toSnapshotJson()
            )
        }

        val chapterUncommitted = chapter.uncommittedEvents
        val savedChapterEvents = chapterUncommitted.mapIndexed { index, event ->
            val newVersion = chapterExpectedVersion + 1 + index
            when (event) {
                is ChapterCreated -> event.copy(version = newVersion)
                else -> event
            }
        }
        eventStore.saveEvents(chapterId, savedChapterEvents, chapterExpectedVersion)
        savedChapterEvents.forEach { eventPublisher.publish(it) }
        chapter.markCommitted()

        return chapterId
    }
}
