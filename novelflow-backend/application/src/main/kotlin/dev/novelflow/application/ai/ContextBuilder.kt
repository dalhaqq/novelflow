package dev.novelflow.application.ai

import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository

/**
 * Assembles AI generation prompts from read models.
 *
 * Queries the read side (via [NovelReadRepository] and [ChapterReadRepository])
 * to collect all context needed for chapter generation — novel metadata,
 * existing characters, previous chapters, and summaries — and returns a
 * self-contained [ChapterGenerationRequest] data object.
 *
 * This class does **not** call any AI API nor perform status validation;
 * it only builds the prompt payload.
 */
class ContextBuilder(
    private val novelRepo: NovelReadRepository,
    private val chapterRepo: ChapterReadRepository
) {

    /**
     * Builds a [ChapterGenerationRequest] for the given novel and chapter.
     *
     * @param novelId  The ID of the novel.
     * @param chapterId The ID of the chapter to generate content for.
     * @param instruction Optional user instruction to pass through to the AI.
     * @return A fully populated [ChapterGenerationRequest].
     * @throws IllegalArgumentException if the novel or chapter is not found.
     */
    suspend fun buildPrompt(
        novelId: String,
        chapterId: String,
        instruction: String?
    ): ChapterGenerationRequest {
        val novel = novelRepo.findById(novelId)
            ?: throw IllegalArgumentException("Novel not found: $novelId")

        val chapter = chapterRepo.findById(chapterId)
            ?: throw IllegalArgumentException("Chapter not found: $chapterId")

        val allChapters = chapterRepo.findByNovelId(novelId)
        val characters = novelRepo.findCharactersByNovelId(novelId)

        // All chapters excluding the current one, ordered by orderIndex
        val previousChapters = allChapters
            .filter { it.id != chapterId }
            .map { ChapterSummary(
                orderIndex = it.orderIndex,
                title = it.title,
                content = it.content,
                summary = it.summary,
                plot = it.plot,
            ) }

        // Flat list of non-null summary texts from previous chapters
        val previousSummaries = allChapters
            .filter { it.id != chapterId && it.summary != null }
            .map { it.summary!! }

        return ChapterGenerationRequest(
            chapterTitle = chapter.title,
            novelTitle = novel.title,
            genre = novel.genre,
            existingCharacters = characters.map { CharacterSummary(
                name = it.name,
                traits = it.traits,
                backstory = it.backstory,
                speechStyle = it.speechStyle,
                isAlive = it.isAlive
            ) },
            previousChapters = previousChapters,
            previousSummaries = previousSummaries,
            userInstruction = instruction,
            plot = chapter.plot,
        )
    }
}

// ---- Data objects --------------------------------------------------------

/**
 * Self-contained request payload for chapter generation.
 * Carries all context the AI needs to generate the next chapter.
 */
data class ChapterGenerationRequest(
    val chapterTitle: String,
    val novelTitle: String,
    val genre: String,
    val existingCharacters: List<CharacterSummary>,
    val previousChapters: List<ChapterSummary>,
    val previousSummaries: List<String>,
    val userInstruction: String?,
    val plot: String? = null,
)

/**
 * Summary of a single character for AI context.
 */
data class CharacterSummary(
    val name: String,
    val traits: List<String>,
    val backstory: String?,
    val speechStyle: String?,
    val isAlive: Boolean
)

/**
 * Summary of a single chapter for AI context.
 */
data class ChapterSummary(
    val orderIndex: Int,
    val title: String,
    val content: String? = null,
    val summary: String?,
    val plot: String? = null,
)
