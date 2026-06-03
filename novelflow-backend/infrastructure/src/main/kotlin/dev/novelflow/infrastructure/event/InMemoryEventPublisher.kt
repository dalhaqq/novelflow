package dev.novelflow.infrastructure.event

import dev.novelflow.application.port.EventPublisher
import dev.novelflow.es.Event
import dev.novelflow.es.EventPublisher as EsEventPublisher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter

class InMemoryEventPublisher : EventPublisher, EsEventPublisher {

    private val _events = MutableSharedFlow<Event>(
        replay = 0,
        extraBufferCapacity = 64
    )

    override suspend fun publish(event: Event) {
        _events.emit(event)
    }

    override fun subscribe(aggregateId: String): Flow<Event> {
        return _events.filter { it.aggregateId == aggregateId }
    }

    fun subscribeAll(): Flow<Event> {
        return _events.asSharedFlow()
    }
}
