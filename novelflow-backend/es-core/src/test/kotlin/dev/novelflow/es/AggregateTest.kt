package dev.novelflow.es

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AggregateTest {

    // ── Aggregate lifecycle ────────────────────────────────────────────

    @Test
    @DisplayName("applyChange adds event to uncommittedEvents and updates state")
    fun `should add event to uncommittedEvents on create`() {
        val aggregate = TestAggregate("agg-001")

        aggregate.create("initial-state")

        assertEquals(1, aggregate.uncommittedEvents.size)
        val event = aggregate.uncommittedEvents[0]
        assertEquals("TestCreated", event.eventType)
        assertEquals("initial-state", event.payload)
        assertEquals("initial-state", aggregate.statePayload,
            "State should be updated via apply()")
    }

    @Test
    @DisplayName("multiple applyChange calls accumulate uncommitted events")
    fun `should accumulate multiple uncommitted events`() {
        val aggregate = TestAggregate("agg-001")
        aggregate.create("state-1")

        aggregate.update("state-2")

        assertEquals(2, aggregate.uncommittedEvents.size)
        assertEquals("TestCreated", aggregate.uncommittedEvents[0].eventType)
        assertEquals("TestUpdated", aggregate.uncommittedEvents[1].eventType)
        assertEquals("state-2", aggregate.statePayload)
    }

    @Test
    @DisplayName("markCommitted clears uncommittedEvents")
    fun `should clear uncommittedEvents on markCommitted`() {
        val aggregate = TestAggregate("agg-001")
        aggregate.create("state-1")

        aggregate.markCommitted()

        assertEquals(0, aggregate.uncommittedEvents.size,
            "uncommittedEvents should be empty after markCommitted")
    }

    @Test
    @DisplayName("rehydrate restores state from event list")
    fun `should restore state via rehydrate`() {
        val events = listOf(
            testEvent(eventType = "TestCreated", version = 1L, payload = "hydrated-state")
        )
        val aggregate = TestAggregate("agg-001")

        aggregate.rehydrate(events)

        assertEquals("hydrated-state", aggregate.statePayload,
            "State should be restored from rehydrated event")
        assertEquals(1L, aggregate.version,
            "Version should reflect last event version")
        assertEquals(0, aggregate.uncommittedEvents.size,
            "uncommittedEvents should be empty after rehydrate")
    }

    @Test
    @DisplayName("rehydrate with multiple events restores final state and highest version")
    fun `should restore state from multiple rehydrated events`() {
        val events = listOf(
            testEvent(eventType = "TestCreated", version = 1L, payload = "s1"),
            testEvent(eventType = "TestUpdated", version = 2L, payload = "s2"),
            testEvent(eventType = "TestUpdated", version = 3L, payload = "s3")
        )
        val aggregate = TestAggregate("agg-001")

        aggregate.rehydrate(events)

        assertEquals("s3", aggregate.statePayload)
        assertEquals(3L, aggregate.version)
    }

    @Test
    @DisplayName("rehydrate resets version to 0 before applying events")
    fun `should reset version before rehydrating`() {
        val aggregate = TestAggregate("agg-001")
        aggregate.create("state-1")
        val events = aggregate.uncommittedEvents.toList()
        aggregate.markCommitted()

        // Rehydrate with same events - version should equal last event version
        aggregate.rehydrate(events)

        assertEquals(1L, aggregate.version,
            "Version should be the last event version after rehydrate")
        assertEquals("state-1", aggregate.statePayload)
    }

    @Test
    @DisplayName("full create-commit-rehydrate cycle preserves correctness")
    fun `should complete full create-commit-rehydrate cycle`() {
        val aggregate = TestAggregate("agg-001")

        // Create
        aggregate.create("original")
        val events = aggregate.uncommittedEvents.toList()
        assertEquals(1, events.size)

        // Commit
        aggregate.markCommitted()
        assertEquals(0, aggregate.uncommittedEvents.size)

        // Rehydrate
        aggregate.rehydrate(events)
        assertEquals("original", aggregate.statePayload)
        assertEquals(1L, aggregate.version)
        assertEquals(0, aggregate.uncommittedEvents.size)
    }

    @Test
    @DisplayName("uncommittedEvents returns a defensive copy")
    fun `should return defensive copy from uncommittedEvents`() {
        val aggregate = TestAggregate("agg-001")
        aggregate.create("state")

        val copy1 = aggregate.uncommittedEvents
        val copy2 = aggregate.uncommittedEvents

        @Suppress("ReplaceGetOrSet")
        val areSame = copy1 === copy2
        kotlin.test.assertFalse(areSame, "Consecutive calls return new list instances each time")
    }

    // ── CommandBus ──────────────────────────────────────────────────────

    @Test
    @DisplayName("CommandBus routes command to registered handler and returns result")
    fun `should route command to correct handler`() {
        val bus = InMemoryCommandBus()
        val handler = TestCommandHandler(returnValue = "handled-result")
        bus.registerHandler(TestCommand::class.java, handler)

        val result = runBlocking {
            bus.send(TestCommand("test-data"))
        }

        assertEquals("handled-result", result)
        assertEquals("test-data", handler.lastHandled?.data,
            "Handler should have received the command")
    }

    @Test
    @DisplayName("CommandBus throws when no handler registered for command type")
    fun `should throw on missing handler`() {
        val bus = InMemoryCommandBus()

        assertThrows<IllegalArgumentException> {
            runBlocking { bus.send(TestCommand("orphan")) }
        }
    }

    @Test
    @DisplayName("CommandBus routes different command types to different handlers")
    fun `should route different command types to respective handlers`() {
        val bus = InMemoryCommandBus()
        val handlerA = TestCommandHandler(returnValue = "result-A")
        val handlerB = AnotherCommandHandler()

        bus.registerHandler(TestCommand::class.java, handlerA)
        bus.registerHandler(AnotherCommand::class.java, handlerB)

        val resultA = runBlocking { bus.send(TestCommand("a")) }
        val resultB = runBlocking { bus.send(AnotherCommand("b")) }

        assertEquals("result-A", resultA)
        assertEquals("another-result", resultB)
        assertEquals("a", handlerA.lastHandled?.data)
        assertEquals("b", handlerB.lastHandled?.data)
    }

    @Test
    @DisplayName("CommandBus handler registration does not throw")
    fun `should register handler without throwing`() {
        val bus = InMemoryCommandBus()

        assertDoesNotThrow {
            bus.registerHandler(TestCommand::class.java, TestCommandHandler())
        }
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private fun testEvent(
        eventType: String,
        version: Long,
        payload: String
    ) = TestEvent(
        eventId = UUID.randomUUID().toString(),
        aggregateId = "agg-001",
        aggregateType = "TestAggregate",
        eventType = eventType,
        version = version,
        timestamp = Instant.now(),
        payload = payload
    )

    // ── internal test types ─────────────────────────────────────────────

    data class TestEvent(
        override val eventId: String,
        override val aggregateId: String,
        override val aggregateType: String,
        override val eventType: String,
        override val version: Long,
        override val timestamp: Instant,
        val payload: String = ""
    ) : Event

    class TestAggregate(override val id: String) : Aggregate<TestEvent>() {
        override val aggregateType: String = "TestAggregate"

        var statePayload: String = ""
            private set

        fun create(initialPayload: String) {
            applyChange(
                TestEvent(
                    eventId = UUID.randomUUID().toString(),
                    aggregateId = id,
                    aggregateType = aggregateType,
                    eventType = "TestCreated",
                    version = version + 1,
                    timestamp = Instant.now(),
                    payload = initialPayload
                )
            )
        }

        fun update(newPayload: String) {
            applyChange(
                TestEvent(
                    eventId = UUID.randomUUID().toString(),
                    aggregateId = id,
                    aggregateType = aggregateType,
                    eventType = "TestUpdated",
                    version = version + 1,
                    timestamp = Instant.now(),
                    payload = newPayload
                )
            )
        }

        override fun apply(event: TestEvent) {
            statePayload = event.payload
        }
    }

    data class TestCommand(val data: String)
    data class AnotherCommand(val data: String)

    class TestCommandHandler(
        val returnValue: Any? = "default-result"
    ) : CommandHandler<TestCommand> {
        var lastHandled: TestCommand? = null

        override suspend fun handle(command: TestCommand): Any? {
            lastHandled = command
            return returnValue
        }
    }

    class AnotherCommandHandler : CommandHandler<AnotherCommand> {
        var lastHandled: AnotherCommand? = null

        override suspend fun handle(command: AnotherCommand): Any? {
            lastHandled = command
            return "another-result"
        }
    }
}
