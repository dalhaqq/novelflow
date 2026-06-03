package dev.novelflow.es

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EventStoreTest {

    @Test
    @DisplayName("saveEvents stores events and getEvents retrieves them")
    fun `should save and retrieve events for aggregate`() {
        val store = InMemoryEventStore()
        val events = listOf(
            event("agg-001", version = 1L),
            event("agg-001", version = 2L)
        )

        runBlocking {
            store.saveEvents("agg-001", events, expectedVersion = 0L)
            val retrieved = store.getEvents("agg-001")
            assertEquals(2, retrieved.size)
            assertEquals(1L, retrieved[0].version)
            assertEquals(2L, retrieved[1].version)
        }
    }

    @Test
    @DisplayName("getEvents returns only events for requested aggregate")
    fun `should isolate events by aggregateId`() {
        val store = InMemoryEventStore()

        runBlocking {
            store.saveEvents("agg-001", listOf(event("agg-001", version = 1L)), 0L)
            store.saveEvents("agg-002", listOf(event("agg-002", version = 1L)), 0L)

            val agg1Events = store.getEvents("agg-001")
            val agg2Events = store.getEvents("agg-002")

            assertEquals(1, agg1Events.size)
            assertEquals(1, agg2Events.size)
            assertEquals("agg-001", agg1Events[0].aggregateId)
            assertEquals("agg-002", agg2Events[0].aggregateId)
        }
    }

    @Test
    @DisplayName("getEvents returns empty list for unknown aggregate")
    fun `should return empty list for unknown aggregate`() {
        val store = InMemoryEventStore()

        runBlocking {
            val events = store.getEvents("no-such-agg")
            assertEquals(0, events.size)
        }
    }

    @Test
    @DisplayName("getEventsSince returns events after given eventId")
    fun `should return events after given eventId`() {
        val store = InMemoryEventStore()
        val evt1 = event("agg-001", version = 1L, eventId = "e-001")
        val evt2 = event("agg-001", version = 2L, eventId = "e-002")
        val evt3 = event("agg-001", version = 3L, eventId = "e-003")

        runBlocking {
            store.saveEvents("agg-001", listOf(evt1), 0L)
            store.saveEvents("agg-001", listOf(evt2), 1L)
            store.saveEvents("agg-001", listOf(evt3), 2L)

            val since = store.getEventsSince("e-001", limit = 100)
            assertEquals(2, since.size, "Should return events after e-001")
            assertEquals("e-002", since[0].eventId)
            assertEquals("e-003", since[1].eventId)
        }
    }

    @Test
    @DisplayName("getEventsSince respects limit parameter")
    fun `should respect limit in getEventsSince`() {
        val store = InMemoryEventStore()

        runBlocking {
            store.saveEvents("agg-001", listOf(event("agg-001", eventId = "e-001", version = 1L)), 0L)
            store.saveEvents("agg-001", listOf(event("agg-001", eventId = "e-002", version = 2L)), 1L)
            store.saveEvents("agg-001", listOf(event("agg-001", eventId = "e-003", version = 3L)), 2L)
            store.saveEvents("agg-001", listOf(event("agg-001", eventId = "e-004", version = 4L)), 3L)

            val limited = store.getEventsSince("e-001", limit = 2)
            assertEquals(2, limited.size)
        }
    }

    @Test
    @DisplayName("getEventsSince returns empty for unknown eventId")
    fun `should return empty for unknown eventId in getEventsSince`() {
        val store = InMemoryEventStore()

        runBlocking {
            store.saveEvents("agg-001", listOf(event("agg-001", version = 1L)), 0L)

            val result = store.getEventsSince("nonexistent", limit = 100)
            assertEquals(0, result.size)
        }
    }

    @Test
    @DisplayName("saveEvents throws ConcurrencyException on version mismatch")
    fun `should throw ConcurrencyException on version mismatch`() {
        val store = InMemoryEventStore()

        runBlocking {
            store.saveEvents("agg-001", listOf(event("agg-001", version = 1L)), expectedVersion = 0L)

            // Save with wrong expected version (current version is 1L)
            val ex = assertThrows<ConcurrencyException> {
                store.saveEvents("agg-001", listOf(event("agg-001", version = 2L)), expectedVersion = 0L)
            }
            assertTrue(ex.message!!.contains("agg-001"),
                "Exception message should reference the aggregate")
            assertTrue(ex.message!!.contains("expected version"),
                "Exception message should mention expected version")
        }
    }

    @Test
    @DisplayName("ConcurrencyException carries aggregateId, expected, and actual versions")
    fun `should carry version info in ConcurrencyException`() {
        val store = InMemoryEventStore()

        runBlocking {
            store.saveEvents("agg-042", listOf(event("agg-042", version = 1L)), 0L)
            store.saveEvents("agg-042", listOf(event("agg-042", version = 2L)), 1L)

            val ex = assertThrows<ConcurrencyException> {
                store.saveEvents("agg-042", listOf(event("agg-042", version = 3L)), expectedVersion = 1L)
            }

            assertTrue(ex.message!!.contains("agg-042"))
            assertTrue(ex.message!!.contains("2"), "Should reference actual version 2")
        }
    }

    @Test
    @DisplayName("saveEvents with correct expectedVersion succeeds")
    fun `should succeed when expectedVersion matches`() {
        val store = InMemoryEventStore()

        runBlocking {
            store.saveEvents("agg-001", listOf(event("agg-001", version = 1L)), 0L)
            store.saveEvents("agg-001", listOf(event("agg-001", version = 2L)), 1L)
            store.saveEvents("agg-001", listOf(event("agg-001", version = 3L)), 2L)

            val events = store.getEvents("agg-001")
            assertEquals(3, events.size)
        }
    }

    @Test
    @DisplayName("AggregateNotFoundException has descriptive message")
    fun `should have descriptive AggregateNotFoundException`() {
        val ex = AggregateNotFoundException("agg-missing", "Novel")

        assertTrue(ex.message!!.contains("Novel"))
        assertTrue(ex.message!!.contains("agg-missing"))
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private fun event(
        aggregateId: String,
        version: Long,
        eventId: String = UUID.randomUUID().toString()
    ) = TestEvent(
        eventId = eventId,
        aggregateId = aggregateId,
        aggregateType = "TestAggregate",
        eventType = "TestEvent",
        version = version,
        timestamp = Instant.now()
    )

    // ── inline EventStore stub ──────────────────────────────────────────

    private class InMemoryEventStore : EventStore {
        private val events = mutableListOf<Event>()
        private val sortedEvents = events.sortedBy { it.version }

        override suspend fun saveEvents(
            aggregateId: String,
            events: List<Event>,
            expectedVersion: Long
        ) {
            val currentVersion = this.events.lastOrNull { it.aggregateId == aggregateId }?.version ?: 0
            if (expectedVersion != currentVersion) {
                throw ConcurrencyException(aggregateId, expectedVersion, currentVersion)
            }
            this.events.addAll(events)
        }

        override suspend fun getEvents(aggregateId: String): List<Event> {
            return events.filter { it.aggregateId == aggregateId }
        }

        override suspend fun getEventsSince(eventId: String?, limit: Int): List<Event> {
            val idx = events.indexOfFirst { it.eventId == eventId }
            if (idx == -1) return emptyList()
            return events.drop(idx + 1).take(limit)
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
