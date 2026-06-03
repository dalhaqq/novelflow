package dev.novelflow.application.command.handler

import dev.novelflow.application.command.AddCharacterCommand
import dev.novelflow.domain.aggregate.Novel
import dev.novelflow.domain.event.CharacterAdded
import dev.novelflow.domain.event.NovelEvent
import dev.novelflow.es.AggregateNotFoundException
import dev.novelflow.es.CommandHandler
import dev.novelflow.es.EventPublisher
import dev.novelflow.es.EventStore
import java.util.UUID

class AddCharacterHandler(
    private val eventStore: EventStore,
    private val eventPublisher: EventPublisher,
    private val getUserId: suspend () -> String,
) : CommandHandler<AddCharacterCommand> {

    override suspend fun handle(command: AddCharacterCommand): String {
        val userId = getUserId()
        val snapshotJson = eventStore.loadSnapshotState(command.novelId)
        val snapshotVersion = eventStore.getLatestSnapshotVersion(command.novelId)
        val novel = Novel()

        if (snapshotJson != null && snapshotVersion != null) {
            novel.restoreSnapshot(snapshotJson)
            val eventsSince = eventStore.getEventsAfterVersion(command.novelId, snapshotVersion)
            novel.rehydrate(eventsSince as List<NovelEvent>, fromVersion = snapshotVersion)
        } else {
            val events = eventStore.getEvents(command.novelId)
            if (events.isEmpty()) {
                throw AggregateNotFoundException(command.novelId, "Novel")
            }
            novel.rehydrate(events as List<NovelEvent>)
        }

        if (novel.authorId != userId) {
            throw dev.novelflow.domain.exception.NovelException("Forbidden: you do not own this novel")
        }

        val expectedVersion = novel.version
        val characterId = UUID.randomUUID().toString()

        novel.addCharacter(characterId, command.name, command.traits, command.backstory, command.speechStyle)

        val uncommitted = novel.uncommittedEvents
        val savedEvents = uncommitted.mapIndexed { index, event ->
            val newVersion = expectedVersion + 1 + index
            when (event) {
                is CharacterAdded -> event.copy(version = newVersion)
                else -> event
            }
        }

        eventStore.saveEvents(command.novelId, savedEvents, expectedVersion)
        savedEvents.forEach { eventPublisher.publish(it) }
        novel.markCommitted()

        val finalVersion = savedEvents.last().version
        if (finalVersion > 0 && finalVersion % 10L == 0L) {
            eventStore.saveSnapshot(
                aggregateId = command.novelId,
                lastEventId = savedEvents.last().eventId,
                lastEventVersion = finalVersion,
                stateJson = novel.toSnapshotJson()
            )
        }

        return characterId
    }
}
