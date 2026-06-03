package dev.novelflow.application.command

data class GenerateChapterCommand(
    val novelId: String,
    val chapterId: String,
    val instruction: String? = null,
)
