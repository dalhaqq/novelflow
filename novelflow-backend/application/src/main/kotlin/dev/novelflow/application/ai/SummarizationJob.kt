package dev.novelflow.application.ai

import dev.novelflow.application.port.AIClient
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.readmodel.ChapterReadModel
import dev.novelflow.application.readmodel.NovelSummaryReadModel
import dev.novelflow.es.EventPublisher
import dev.novelflow.es.EventStore
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.util.UUID

/**
 * Automatically summarizes a novel every [SUMMARY_INTERVAL] chapters.
 *
 * Called by AIGenerationPipeline after each chapter is successfully generated.
 * When the chapter count hits a multiple of 5, the last 5 chapters are collected,
 * an AI prompt is built, and a one-shot (non-streaming) summary is requested.
 * The resulting summary is persisted via [NovelReadRepository.saveSummary].
 *
 * @param chapterRepo    Read-side query source for chapters.
 * @param novelRepo      Read-side query source for novels and summary persistence.
 * @param aiClient       AI client used to generate the summary text.
 * @param eventStore     Event store (reserved for future use).
 * @param eventPublisher Event publisher (reserved for future use).
 */
class SummarizationJob(
    private val chapterRepo: ChapterReadRepository,
    private val novelRepo: NovelReadRepository,
    private val aiClient: AIClient,
    private val eventStore: EventStore,
    private val eventPublisher: EventPublisher
) {
    companion object {
        private const val SUMMARY_INTERVAL = 5
    }

    /**
     * Checks whether the novel has reached a summarization threshold
     * (every [SUMMARY_INTERVAL] chapters) and, if so, generates and
     * persists a summary.
     *
     * Idempotent — skips if a summary already exists for the chapter range.
     *
     * @param novelId The ID of the novel to check.
     */
    suspend fun checkAndSummarize(novelId: String) {
        // 1. Query chapter count for the novel
        val chapters = chapterRepo.findByNovelId(novelId)
        val chapterCount = chapters.size

        // 2. Only summarize every SUMMARY_INTERVAL chapters
        if (chapterCount == 0 || chapterCount % SUMMARY_INTERVAL != 0) return

        // 3. Get last SUMMARY_INTERVAL chapters
        //    (sorted by orderIndex descending, take N, then reverse to chronological)
        val recentChapters = chapters
            .sortedByDescending { it.orderIndex }
            .take(SUMMARY_INTERVAL)
            .reversed()

        val fromChapter = recentChapters.first().orderIndex
        val toChapter = recentChapters.last().orderIndex

        // 4. Check existing summaries — skip if this range is already covered
        val existingSummaries = novelRepo.findSummariesByNovelId(novelId)
        if (existingSummaries.any { it.fromChapter == fromChapter && it.toChapter == toChapter }) return

        // 5. Get novel metadata for the prompt
        val novel = novelRepo.findById(novelId) ?: return

        // 6. Build summary prompt
        val prompt = buildPrompt(novel.title, novel.genre, recentChapters)

        // 7. Call AI — single response, not streaming
        val summaryText = aiClient.generateContent(prompt).first()

        // 8. Create summary entry
        val summary = NovelSummaryReadModel(
            id = UUID.randomUUID().toString(),
            novelId = novelId,
            fromChapter = fromChapter,
            toChapter = toChapter,
            summaryText = summaryText,
            createdAt = Instant.now()
        )

        // 9. Save to repository
        novelRepo.saveSummary(summary)
    }

    /**
     * Builds the summarization prompt for the AI.
     */
    private fun buildPrompt(
        novelTitle: String,
        genre: String,
        chapters: List<ChapterReadModel>
    ): String {
        val chaptersText = chapters.joinToString("\n\n") { chapter ->
            "Chapter ${chapter.orderIndex}: ${chapter.title}\n" +
                (chapter.content ?: "")
        }
        return "Summarize these chapters from novel $novelTitle (genre: $genre):\n\n$chaptersText"
    }
}
