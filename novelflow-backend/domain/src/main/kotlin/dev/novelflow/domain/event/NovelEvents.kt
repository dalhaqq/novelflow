package dev.novelflow.domain.event

import dev.novelflow.es.Event
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
sealed class NovelEvent : Event {
    abstract override val eventId: String
    abstract override val aggregateId: String
    abstract override val eventType: String
    abstract override val version: Long
    @Contextual abstract override val timestamp: Instant

    override val aggregateType: String get() = "Novel"
}

@Serializable
data class NovelCreated(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val title: String,
    val genre: String,
    val authorId: String,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "NovelCreated"
}

@Serializable
data class CharacterAdded(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val characterId: String,
    val name: String,
    val traits: List<String> = emptyList(),
    val backstory: String? = null,
    val speechStyle: String? = null,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "CharacterAdded"
}

@Serializable
data class CharacterKilled(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val characterId: String,
    val killedInChapterId: String? = null,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "CharacterKilled"
}

@Serializable
data class ChapterAdded(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val chapterId: String,
    val title: String,
    val orderIndex: Int,
    val characterIds: List<String> = emptyList(),
    val flashbackCharacterIds: List<String> = emptyList(),
    val plot: String? = null,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "ChapterAdded"
}

@Serializable
data class NovelPublished(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "NovelPublished"
}

@Serializable
data class NovelUnpublished(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "NovelUnpublished"
}

@Serializable
data class NovelArchived(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    @Contextual override val timestamp: Instant = Instant.now(),
) : NovelEvent() {
    override val eventType: String = "NovelArchived"
}
