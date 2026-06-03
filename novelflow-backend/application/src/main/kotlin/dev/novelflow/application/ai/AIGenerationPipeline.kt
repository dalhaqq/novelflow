package dev.novelflow.application.ai

import dev.novelflow.application.port.AIClient
import dev.novelflow.application.port.EventPublisher
import dev.novelflow.domain.aggregate.Chapter
import dev.novelflow.domain.aggregate.ChapterStatus
import dev.novelflow.domain.event.ChapterContentStreamed
import dev.novelflow.domain.event.ChapterEvent
import dev.novelflow.domain.event.ChapterGenerationCompleted
import dev.novelflow.domain.event.ChapterGenerationFailed
import dev.novelflow.es.AggregateNotFoundException
import dev.novelflow.es.EventStore
import dev.novelflow.es.Projector
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeout

/**
 * Orchestrates AI-powered chapter generation with streaming content delivery.
 *
 * Called asynchronously from [GenerateChapterHandler] via a coroutine launch.
 * Reads the chapter aggregate from the [EventStore], builds a contextual
 * prompt through [ContextBuilder], streams AI-generated text via [AIClient],
 * publishes real-time [ChapterContentStreamed] chunks for GraphQL subscriptions,
 * and persists the completed or failed chapter to the event store.
 *
 * On success, triggers [SummarizationJob.checkAndSummarize] for automatic
 * novel summarization every 5th chapter.
 *
 * @param contextBuilder   Assembles AI prompt from read models.
 * @param aiClient         AI provider used for streaming chapter generation.
 * @param eventStore       Event store for reading/writing chapter events.
 * @param eventPublisher   Publishes domain events (including streaming chunks).
 * @param summarizationJob Checks and triggers novel summarization periodically.
 */
class AIGenerationPipeline(
    private val contextBuilder: ContextBuilder,
    private val aiClient: AIClient,
    private val eventStore: EventStore,
    private val eventPublisher: EventPublisher,
    private val summarizationJob: SummarizationJob,
    private val projector: Projector,
) {

    /**
     * Generates content for a chapter using AI and streams chunks in real time.
     *
     * Flow:
     * 1. Rehydrate the Chapter aggregate from the event store.
     * 2. Build an AI prompt via [ContextBuilder].
     * 3. Stream AI-generated content via [AIClient.generateContent].
     * 4. Publish each chunk as [ChapterContentStreamed] for GraphQL subscriptions.
     * 5. On success: complete the chapter, persist events, trigger summarization.
     * 6. On failure: mark the chapter as failed with the error reason.
     *
     * Designed for idempotent execution — no auto-retry on failure.
     *
     * @param chapterId   The ID of the chapter to generate content for.
     * @param instruction Optional user-provided guidance for the AI.
     */
    suspend fun generate(chapterId: String, instruction: String? = null) {
        // 1. Read current chapter from EventStore
        val events = eventStore.getEvents(chapterId)
        if (events.isEmpty()) {
            throw AggregateNotFoundException(chapterId, "Chapter")
        }
        val chapter = Chapter()
        chapter.rehydrate(events as List<ChapterEvent>)

        // 2. Get novelId from rehydrated chapter
        val novelId = chapter.novelId

        // 3. Build prompt request via ContextBuilder
        val request = contextBuilder.buildPrompt(novelId, chapterId, instruction)

        // 4. Call AIClient to get streaming Flow<String>
        val aiFlow = aiClient.generateContent(buildPromptText(request))

        // 5. Subscribe to the flow: collect chunks, publish streamed events, accumulate
        val fullContent = StringBuilder()
        var chunkIndex = 0
        val streamingVersion = chapter.version

        try {
            withTimeout(120_000L) {
                aiFlow.collect { chunk ->
                    val streamedEvent = ChapterContentStreamed(
                        aggregateId = chapterId,
                        version = streamingVersion,
                        chunk = chunk,
                        chunkIndex = chunkIndex,
                    )
                    eventPublisher.publish(streamedEvent)
                    fullContent.append(chunk)
                    chunkIndex++
                }
            }

            // 6. On completion — persist success
            chapter.completeGeneration(fullContent.toString())
            saveAndPublish(chapter, chapterId)

            // Trigger summarization if needed (every 5 chapters)
            summarizationJob.checkAndSummarize(novelId)
        } catch (e: TimeoutCancellationException) {
            chapter.failGeneration("AI generation timed out after 120 seconds")
            saveAndPublish(chapter, chapterId)
        } catch (e: Exception) {
            // 7. On error — persist failure (no auto-retry)
            chapter.failGeneration(e.message ?: "Unknown error")
            saveAndPublish(chapter, chapterId)
        }
    }

    /**
     * Saves uncommitted events to the event store with version-based
     * optimistic concurrency control, publishes them, and marks the
     * aggregate as committed.
     */
    private suspend fun saveAndPublish(chapter: Chapter, chapterId: String) {
        val expectedVersion = chapter.version
        val uncommittedEvents = chapter.uncommittedEvents

        val savedEvents = uncommittedEvents.mapIndexed { index, event ->
            val newVersion = expectedVersion + 1 + index
            when (event) {
                is ChapterGenerationCompleted -> event.copy(version = newVersion)
                is ChapterGenerationFailed -> event.copy(version = newVersion)
                else -> event
            }
        }

        eventStore.saveEvents(chapterId, savedEvents, expectedVersion)
        savedEvents.forEach { eventPublisher.publish(it) }
        chapter.markCommitted()

        // Flush projector so the read model reflects the new status
        // before subscribers trigger a refetch
        projector.processEvents(eventStore)
    }

    /**
     * Dynamically builds the full AI prompt text from the [ChapterGenerationRequest] data.
     *
     * The prompt is assembled from available context — novel metadata, character profiles,
     * previous chapter summaries, and optional user instruction. Sections are only included
     * when the corresponding data is present.
     */
    private fun buildPromptText(request: ChapterGenerationRequest): String {
        val sb = StringBuilder()

        // Novel context
        sb.appendLine("You are an AI writing assistant for the novel \"${request.novelTitle}\".")
        sb.appendLine("Genre: ${request.genre}")
        sb.appendLine()
        sb.appendLine("IMPORTANT: Output ONLY the raw chapter body text. Do NOT include:")
        sb.appendLine("- Chapter titles, headings, or markdown headers (no \"Chapter X: Title\", no \"### Title\")")
        sb.appendLine("- Meta-commentary like \"Here is chapter X\", \"I'll write...\", or any narration about the novel")
        sb.appendLine("- Opening addresses to the reader, sign-offs, or closing remarks")
        sb.appendLine("- The word count, word limit, or any notes about the task")
        sb.appendLine("Start directly with the story content — the first word should be the first word of the chapter.")
        sb.appendLine()

        // Previous summaries (context window management)
        if (request.previousSummaries.isNotEmpty()) {
            sb.appendLine("--- Previous Story Summaries ---")
            request.previousSummaries.forEach { summary ->
                sb.appendLine(summary)
                sb.appendLine()
            }
        }

        // Active characters with detailed profiles
        if (request.existingCharacters.isNotEmpty()) {
            sb.appendLine("--- Characters ---")
            request.existingCharacters.forEach { character ->
                sb.append(buildCharacterEntry(character))
            }
            sb.appendLine()
        }

        // Previous chapters for continuity
        if (request.previousChapters.isNotEmpty()) {
            sb.appendLine("--- Previous Chapters ---")
            request.previousChapters.forEach { chapter ->
                sb.appendLine("Chapter ${chapter.orderIndex}: ${chapter.title}")
                if (!chapter.summary.isNullOrBlank()) {
                    sb.appendLine("Summary: ${chapter.summary}")
                }
                sb.appendLine()
            }
        }

        // Current chapter instruction
        sb.appendLine("--- Chapter to Write ---")
        sb.appendLine("Write the body text for the chapter titled \"${request.chapterTitle}\". The chapter title is for your context only — do NOT output it. Start the text immediately.")

        if (!request.plot.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine("Planned plot for this chapter:")
            sb.appendLine(request.plot)
        }

        // Optional user guidance
        if (!request.userInstruction.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine("Additional instructions:")
            sb.appendLine(request.userInstruction)
        }

        return sb.toString().trimEnd()
    }

    /** Formats a single character's profile for the AI prompt. */
    private fun buildCharacterEntry(character: CharacterSummary): String {
        val sb = StringBuilder()
        sb.append("- ${character.name}")
        if (character.traits.isNotEmpty()) {
            sb.append(" (${character.traits.joinToString(", ")})")
        }
        if (!character.isAlive) {
            sb.append(" [DECEASED]")
        }
        sb.appendLine()
        if (!character.backstory.isNullOrBlank()) {
            sb.appendLine("  Backstory: ${character.backstory}")
        }
        if (!character.speechStyle.isNullOrBlank()) {
            sb.appendLine("  Speech style: ${character.speechStyle}")
        }
        return sb.toString()
    }
}
