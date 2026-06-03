package dev.novelflow.domain.event

import dev.novelflow.es.Event
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
sealed class CharacterEvent : Event {
    abstract override val eventId: String
    abstract override val aggregateId: String
    abstract override val eventType: String
    abstract override val version: Long
    @Contextual abstract override val timestamp: Instant

    override val aggregateType: String get() = "Character"
}

@Serializable
data class CharacterCreated(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val name: String,
    val novelId: String,
    val traits: List<String> = emptyList(),
    val backstory: String? = null,
    val speechStyle: String? = null,
    @Contextual override val timestamp: Instant = Instant.now(),
) : CharacterEvent() {
    override val eventType: String = "CharacterCreated"
}

@Serializable
data class CharacterUpdated(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val name: String? = null,
    val traits: List<String>? = null,
    val backstory: String? = null,
    val speechStyle: String? = null,
    @Contextual override val timestamp: Instant = Instant.now(),
) : CharacterEvent() {
    override val eventType: String = "CharacterUpdated"
}
