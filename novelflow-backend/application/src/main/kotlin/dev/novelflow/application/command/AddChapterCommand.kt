package dev.novelflow.application.command

data class AddChapterCommand(
    val novelId: String,
    val title: String,
    val characterIds: List<String> = emptyList(),
    val flashbackCharacterIds: List<String> = emptyList(),
    val plot: String? = null,
)
