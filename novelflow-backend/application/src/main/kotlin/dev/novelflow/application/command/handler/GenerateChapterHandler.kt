package dev.novelflow.application.command.handler

import dev.novelflow.application.command.GenerateChapterCommand
import dev.novelflow.domain.aggregate.Chapter
import dev.novelflow.domain.event.ChapterEvent
import dev.novelflow.domain.event.ChapterGenerationStarted
import dev.novelflow.es.AggregateNotFoundException
import dev.novelflow.es.CommandHandler
import dev.novelflow.es.EventPublisher
import dev.novelflow.es.EventStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GenerateChapterHandler(
    private val eventStore: EventStore,
    private val eventPublisher: EventPublisher,
    private val getUserId: suspend () -> String,
    private val triggerGeneration: suspend (chapterId: String, prompt: String) -> Unit,
) : CommandHandler<GenerateChapterCommand> {

    @Suppress("UNCHECKED_CAST")
    override suspend fun handle(command: GenerateChapterCommand): Any? {
        val (novelId, chapterId, instruction) = command

        // Validate authentication context
        getUserId()

        // 1. Load Chapter aggregate from EventStore
        val events = eventStore.getEvents(chapterId)
        if (events.isEmpty()) {
            throw AggregateNotFoundException(chapterId, "Chapter")
        }
        val chapter = Chapter()
        chapter.rehydrate(events as List<ChapterEvent>)

        // 2. Start generation — validates status isn't GENERATING or COMPLETED
        chapter.startGeneration()

        // 3. Capture, fix versions, save, and publish events
        val expectedVersion = chapter.version
        val uncommitted = chapter.uncommittedEvents
        val savedEvents = uncommitted.mapIndexed { index, event ->
            val newVersion = expectedVersion + 1 + index
            when (event) {
                is ChapterGenerationStarted -> event.copy(version = newVersion)
                else -> event
            }
        }
        eventStore.saveEvents(chapterId, savedEvents, expectedVersion)
        savedEvents.forEach { eventPublisher.publish(it) }
        chapter.markCommitted()

        // 4. Fire-and-forget AI generation — do NOT block
        val prompt = instruction ?: "Generate the next chapter"
        CoroutineScope(Dispatchers.Default).launch {
            triggerGeneration(chapterId, prompt)
        }

        return Unit
    }
}
