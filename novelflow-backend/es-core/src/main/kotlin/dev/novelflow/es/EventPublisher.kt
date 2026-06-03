package dev.novelflow.es

interface EventPublisher {
    suspend fun publish(event: Event)
}
