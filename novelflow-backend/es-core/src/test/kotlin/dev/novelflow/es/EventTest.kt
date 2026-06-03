package dev.novelflow.es

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EventTest {

    @Test
    @DisplayName("Event implementation stores and returns all interface fields correctly")
    fun `should store and return all event fields`() {
        val eventId = "evt-001"
        val aggregateId = "agg-001"
        val now = Instant.now()

        val event = TestEvent(
            eventId = eventId,
            aggregateId = aggregateId,
            aggregateType = "TestAggregate",
            eventType = "TestCreated",
            version = 1L,
            timestamp = now
        )

        assertEquals(eventId, event.eventId)
        assertEquals(aggregateId, event.aggregateId)
        assertEquals("TestAggregate", event.aggregateType)
        assertEquals("TestCreated", event.eventType)
        assertEquals(1L, event.version)
        assertEquals(now, event.timestamp)
    }

    @Test
    @DisplayName("Events with different event types are distinguishable")
    fun `should distinguish events by eventType`() {
        val created = TestEvent(
            eventId = "evt-001", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestCreated", version = 1L
        )
        val updated = TestEvent(
            eventId = "evt-002", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestUpdated", version = 2L
        )

        assertEquals("TestCreated", created.eventType)
        assertEquals("TestUpdated", updated.eventType)
        assertNotEquals(created.eventType, updated.eventType)
    }

    @Test
    @DisplayName("Event version tracks order within same aggregate")
    fun `should track version for ordering within aggregate`() {
        val e1 = TestEvent(
            eventId = "evt-001", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestCreated", version = 1L
        )
        val e2 = TestEvent(
            eventId = "evt-002", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestUpdated", version = 2L
        )

        assertTrue(e2.version > e1.version, "Version 2 should be greater than version 1")
    }

    @Test
    @DisplayName("Each event has unique eventId")
    fun `should have unique eventId per event`() {
        val e1 = TestEvent(
            eventId = "evt-001", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestCreated", version = 1L
        )
        val e2 = TestEvent(
            eventId = "evt-002", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestUpdated", version = 2L
        )

        assertNotEquals(e1.eventId, e2.eventId)
    }

    @Test
    @DisplayName("Events from different aggregates have different aggregateId")
    fun `should have different aggregateId for different aggregates`() {
        val e1 = TestEvent(
            eventId = "evt-001", aggregateId = "agg-001",
            aggregateType = "TestAggregate", eventType = "TestCreated", version = 1L
        )
        val e2 = TestEvent(
            eventId = "evt-002", aggregateId = "agg-002",
            aggregateType = "TestAggregate", eventType = "TestCreated", version = 1L
        )

        assertNotEquals(e1.aggregateId, e2.aggregateId)
    }

    /** Minimal Event implementation for testing. */
    private data class TestEvent(
        override val eventId: String,
        override val aggregateId: String,
        override val aggregateType: String,
        override val eventType: String,
        override val version: Long,
        override val timestamp: Instant = Instant.now()
    ) : Event
}
