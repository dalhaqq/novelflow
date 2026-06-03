package dev.novelflow.domain.event

import dev.novelflow.es.Event
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
sealed class ChapterEvent : Event {
    abstract override val eventId: String
    abstract override val aggregateId: String
    abstract override val eventType: String
    abstract override val version: Long
    @Contextual abstract override val timestamp: Instant

    override val aggregateType: String get() = "Chapter"
}

@Serializable
data class ChapterCreated(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val novelId: String,
    val title: String,
    val orderIndex: Int,
    @Contextual override val timestamp: Instant = Instant.now(),
) : ChapterEvent() {
    override val eventType: String = "ChapterCreated"
}

@Serializable
data class ChapterGenerationStarted(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    @Contextual override val timestamp: Instant = Instant.now(),
) : ChapterEvent() {
    override val eventType: String = "ChapterGenerationStarted"
}

@Serializable
data class ChapterGenerationCompleted(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val content: String,
    @Contextual override val timestamp: Instant = Instant.now(),
) : ChapterEvent() {
    override val eventType: String = "ChapterGenerationCompleted"
}

@Serializable
data class ChapterGenerationFailed(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val reason: String,
    @Contextual override val timestamp: Instant = Instant.now(),
) : ChapterEvent() {
    override val eventType: String = "ChapterGenerationFailed"
}

@Serializable
data class ChapterContentStreamed(
    override val eventId: String = java.util.UUID.randomUUID().toString(),
    override val aggregateId: String,
    override val version: Long,
    val chunk: String,
    val chunkIndex: Int,
    @Contextual override val timestamp: Instant = Instant.now(),
) : ChapterEvent() {
    override val eventType: String = "ChapterContentStreamed"
}
