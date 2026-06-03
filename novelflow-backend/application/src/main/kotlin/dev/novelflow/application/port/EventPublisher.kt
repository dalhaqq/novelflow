package dev.novelflow.application.port

import dev.novelflow.es.Event
import kotlinx.coroutines.flow.Flow

interface EventPublisher {
    fun subscribe(aggregateId: String): Flow<Event>
    suspend fun publish(event: Event)
}