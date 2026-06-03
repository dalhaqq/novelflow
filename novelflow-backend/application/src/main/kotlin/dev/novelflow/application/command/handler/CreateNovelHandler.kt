package dev.novelflow.application.command.handler

import dev.novelflow.application.command.CreateNovelCommand
import dev.novelflow.domain.aggregate.Novel
import dev.novelflow.es.CommandHandler
import dev.novelflow.es.EventPublisher
import dev.novelflow.es.EventStore

class CreateNovelHandler(
    private val eventStore: EventStore,
    private val eventPublisher: EventPublisher,
    private val getUserId: suspend () -> String,
) : CommandHandler<CreateNovelCommand> {

    override suspend fun handle(command: CreateNovelCommand): String {
        val authorId = getUserId()
        val novel = Novel.create(command.title, command.genre, authorId)
        val events = novel.uncommittedEvents
        eventStore.saveEvents(novel.id, events, 0)
        events.forEach { eventPublisher.publish(it) }
        novel.markCommitted()
        return novel.id
    }
}
