package dev.novelflow.es

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectorTest {

    @Test
    @DisplayName("processEvents projects all events returned by loadNewEvents")
    fun `should project all loaded events`() {
        val store = InMemoryEventStore()
        val projector = TestProjector("test-proj")
        val events = listOf(
            testEvent("e-001", version = 1L),
            testEvent("e-002", version = 2L),
            testEvent("e-003", version = 3L)
        )
        projector.eventsToReturn = events

        runBlocking {
            projector.processEvents(store)
        }

        assertEquals(3, projector.projectedEvents.size)
        assertEquals("e-001", projector.projectedEvents[0].eventId)
        assertEquals("e-003", projector.projectedEvents[2].eventId)
    }

    @Test
    @DisplayName("processEvents updates lastEventId to last processed event")
    fun `should update lastEventId after processing`() {
        val store = InMemoryEventStore()
        val projector = TestProjector("test-proj")
        projector.eventsToReturn = listOf(
            testEvent("e-001", version = 1L),
            testEvent("e-002", version = 2L)
        )

        assertNull(projector.getLastEventId(), "Should start with null offset")

        runBlocking {
            projector.processEvents(store)
        }

        assertEquals("e-002", projector.getLastEventId(),
            "lastEventId should be the last processed event's ID")
    }

    @Test
    @DisplayName("loadNewEvents skips events up to lastEventId (already processed)")
    fun `should skip already-processed events by offset`() {
        val allEvents = listOf(
            testEvent("e-001", version = 1L),
            testEvent("e-002", version = 2L),
            testEvent("e-003", version = 3L),
            testEvent("e-004", version = 4L)
        )
        // Simulate: first batch (e-001, e-002) already processed
        val projector = TestProjector("test-proj")
        projector.setLastEventId("e-002")
        projector.eventsToReturn = allEvents
        projector.skipBefore = "e-002"

        runBlocking {
            projector.processEvents(InMemoryEventStore())
        }

        assertEquals(2, projector.projectedEvents.size,
            "Should only project e-003 and e-004")
        assertEquals("e-003", projector.projectedEvents[0].eventId)
        assertEquals("e-004", projector.projectedEvents[1].eventId)
    }

    @Test
    @DisplayName("processEvents with empty loadNewEvents result does nothing")
    fun `should do nothing when no new events`() {
        val store = InMemoryEventStore()
        val projector = TestProjector("test-proj")
        projector.eventsToReturn = emptyList()

        runBlocking {
            projector.processEvents(store)
        }

        assertEquals(0, projector.projectedEvents.size)
        assertNull(projector.getLastEventId(),
            "lastEventId should remain null when no events processed")
    }

    @Test
    @DisplayName("setLastEventId allows explicit offset management")
    fun `should allow explicit offset via setLastEventId`() {
        val projector = TestProjector("test-proj")

        projector.setLastEventId("manual-offset-42")

        assertEquals("manual-offset-42", projector.getLastEventId())
    }

    @Test
    @DisplayName("setLastEventId to null resets offset")
    fun `should reset offset when setLastEventId is null`() {
        val projector = TestProjector("test-proj")
        projector.setLastEventId("e-001")

        projector.setLastEventId(null)

        assertNull(projector.getLastEventId())
    }

    @Test
    @DisplayName("multiple processEvents cycles advance offset each time")
    fun `should advance offset across multiple processing cycles`() {
        val store = InMemoryEventStore()
        val projector = TestProjector("test-proj")

        // First cycle: process e-001 and e-002
        projector.eventsToReturn = listOf(
            testEvent("e-001", version = 1L),
            testEvent("e-002", version = 2L)
        )
        runBlocking { projector.processEvents(store) }
        assertEquals("e-002", projector.getLastEventId())

        // Second cycle: process e-003 and e-004
        projector.skipBefore = "e-002"
        projector.eventsToReturn = listOf(
            testEvent("e-001", version = 1L),
            testEvent("e-002", version = 2L),
            testEvent("e-003", version = 3L),
            testEvent("e-004", version = 4L)
        )
        runBlocking { projector.processEvents(store) }
        assertEquals("e-004", projector.getLastEventId())
        assertEquals(4, projector.projectedEvents.size,
            "Total of 4 events processed across 2 cycles")
    }

    @Test
    @DisplayName("Projector name is accessible")
    fun `should expose projector name`() {
        val projector = TestProjector("chapter-projector")

        assertEquals("chapter-projector", projector.name)
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private fun testEvent(eventId: String, version: Long): TestEvent = TestEvent(
        eventId = eventId,
        aggregateId = "agg-001",
        aggregateType = "TestAggregate",
        eventType = "TestEvent",
        version = version,
        timestamp = Instant.now()
    )

    // ── inline EventStore stub (minimal for projector tests) ────────────

    private class InMemoryEventStore : EventStore {
        override suspend fun saveEvents(
            aggregateId: String,
            events: List<Event>,
            expectedVersion: Long
        ) {
            // not needed for projector tests
        }

        override suspend fun getEvents(aggregateId: String): List<Event> = emptyList()

        override suspend fun getEventsSince(eventId: String?, limit: Int): List<Event> = emptyList()
    }

    // ── TestProjector ───────────────────────────────────────────────────

    private class TestProjector(override val name: String) : Projector() {
        val projectedEvents = mutableListOf<Event>()
        var eventsToReturn: List<Event> = emptyList()
        var skipBefore: String? = null

        override suspend fun loadNewEvents(eventStore: EventStore): List<Event> {
            val last = getLastEventId()
            if (last == null) return eventsToReturn
            val skipId = skipBefore ?: last
            return eventsToReturn.filter { it.eventId > skipId }
        }

        override suspend fun project(event: Event) {
            projectedEvents.add(event)
        }
    }

    // ── internal test types ─────────────────────────────────────────────

    private data class TestEvent(
        override val eventId: String,
        override val aggregateId: String,
        override val aggregateType: String,
        override val eventType: String,
        override val version: Long,
        override val timestamp: Instant
    ) : Event
}
