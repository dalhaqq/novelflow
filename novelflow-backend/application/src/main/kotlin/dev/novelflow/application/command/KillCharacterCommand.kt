package dev.novelflow.application.command

data class KillCharacterCommand(
    val novelId: String,
    val characterId: String,
    val killedInChapterId: String? = null,
)
