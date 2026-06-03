package dev.novelflow.application.readmodel

data class CharacterReadModel(
    val id: String,
    val novelId: String,
    val name: String,
    val traits: List<String>,
    val backstory: String?,
    val speechStyle: String?,
    val isAlive: Boolean,
)
