package dev.novelflow.application.command

data class AddCharacterCommand(
    val novelId: String,
    val name: String,
    val traits: List<String>,
    val backstory: String? = null,
    val speechStyle: String? = null,
)
