package dev.novelflow.api.graphql.type

/**
 * Input for the generateChapter mutation.
 *
 * @property novelId    The ID of the parent novel.
 * @property chapterId  The ID of the chapter to generate content for.
 * @property instruction Optional user-provided instruction to guide AI generation.
 */
data class GenerateChapterInput(
    val novelId: String,
    val chapterId: String,
    val instruction: String? = null,
)
