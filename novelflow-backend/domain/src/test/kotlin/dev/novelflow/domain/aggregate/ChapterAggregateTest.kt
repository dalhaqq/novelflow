package dev.novelflow.domain.aggregate

import dev.novelflow.domain.event.ChapterCreated
import dev.novelflow.domain.event.ChapterGenerationCompleted
import dev.novelflow.domain.event.ChapterGenerationFailed
import dev.novelflow.domain.event.ChapterGenerationStarted
import dev.novelflow.domain.exception.ChapterException
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChapterAggregateTest {

    @Test
    fun `should create chapter with pending status`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        assertEquals(id, chapter.id)
        assertEquals("novel-1", chapter.novelId)
        assertEquals(1, chapter.orderIndex)
        assertEquals(ChapterStatus.PENDING, chapter.status)
        assertEquals(1, chapter.uncommittedEvents.size)
        assertTrue(chapter.uncommittedEvents[0] is ChapterCreated)
        assertEquals("ChapterCreated", chapter.uncommittedEvents[0].eventType)
    }

    @Test
    fun `should start generation and emit event`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        chapter.startGeneration()

        assertEquals(ChapterStatus.GENERATING, chapter.status)
        assertEquals(1, chapter.uncommittedEvents.size)
        assertTrue(chapter.uncommittedEvents[0] is ChapterGenerationStarted)
    }

    @Test
    fun `should reject double generation`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        chapter.startGeneration()

        assertThrows<ChapterException> { chapter.startGeneration() }
    }

    @Test
    fun `should complete generation and set content`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        chapter.startGeneration()

        val genStartedEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(genStartedEvents)

        chapter.completeGeneration("Generated content here")

        assertEquals(ChapterStatus.COMPLETED, chapter.status)
        assertEquals("Generated content here", chapter.content)
        assertTrue(chapter.uncommittedEvents.last() is ChapterGenerationCompleted)
    }

    @Test
    @DisplayName("failGeneration should set status=FAILED and failureReason, emit ChapterGenerationFailed")
    fun `should fail generation and set reason`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        chapter.startGeneration()

        val genStartedEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(genStartedEvents)

        val reason = "LLM timeout after 30 seconds"
        assertDoesNotThrow { chapter.failGeneration(reason) }

        assertEquals(ChapterStatus.FAILED, chapter.status)
        assertEquals(reason, chapter.failureReason)
        assertEquals(1, chapter.uncommittedEvents.size)
        assertTrue(chapter.uncommittedEvents.last() is ChapterGenerationFailed)
    }

    @Test
    @DisplayName("completeGeneration should reject when chapter is not GENERATING")
    fun `should reject complete generation when not GENERATING`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        assertThrows<ChapterException> { chapter.completeGeneration("some content") }
    }

    @Test
    @DisplayName("failGeneration should reject when chapter is not GENERATING")
    fun `should reject fail generation when not GENERATING`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        assertThrows<ChapterException> { chapter.failGeneration("reason") }
    }

    @Test
    @DisplayName("startGeneration should reject when chapter is already COMPLETED")
    fun `should reject start generation when already COMPLETED`() {
        val id = UUID.randomUUID().toString()
        val chapter = Chapter.create(id, "novel-1", "Chapter 1", 1)

        val createdEvents = chapter.uncommittedEvents.toList()
        chapter.markCommitted()
        chapter.rehydrate(createdEvents)

        chapter.startGeneration()
        chapter.completeGeneration("Finished content")

        assertThrows<ChapterException> { chapter.startGeneration() }
    }
}
