package dev.novelflow.es

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

abstract class Projector {
    abstract val name: String

    private var lastEventId: String? = null
    private val mutex = Mutex()

    fun getLastEventId(): String? = lastEventId

    fun setLastEventId(eventId: String?) {
        lastEventId = eventId
    }

    /**
     * Loads undispatched events from [eventStore], projects each one, and
     * advances the in-memory offset.  Protected by a [Mutex] so that
     * background polling and synchronous mutation-flushes cannot interleave.
     */
    suspend fun processEvents(eventStore: EventStore) {
        mutex.withLock {
            val events = loadNewEvents(eventStore)
            for (event in events) {
                project(event)
                lastEventId = event.eventId
            }
        }
    }

    protected abstract suspend fun loadNewEvents(eventStore: EventStore): List<Event>

    protected abstract suspend fun project(event: Event)
}
