package dev.novelflow.domain.aggregate

import dev.novelflow.domain.event.CharacterAdded
import dev.novelflow.domain.event.CharacterKilled
import dev.novelflow.domain.event.ChapterAdded
import dev.novelflow.domain.event.NovelArchived
import dev.novelflow.domain.event.NovelCreated
import dev.novelflow.domain.event.NovelPublished
import dev.novelflow.domain.event.NovelUnpublished
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NovelAggregateTest {

    @Test
    fun `should create novel with draft status`() {
        val novel = Novel.create("Test Novel", "Fantasy", "author-1")

        assertNotNull(novel.id)
        assertTrue(novel.id.isNotEmpty())
        assertEquals("Test Novel", novel.title)
        assertEquals("Fantasy", novel.genre)
        assertEquals("author-1", novel.authorId)
        assertEquals(NovelStatus.DRAFT, novel.status)
        assertEquals(1, novel.uncommittedEvents.size)
        assertTrue(novel.uncommittedEvents[0] is NovelCreated)
        assertEquals("NovelCreated", novel.uncommittedEvents[0].eventType)
    }

    @Test
    fun `should publish novel when has chapters`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")

        // Save events, mark committed, then rehydrate to test from clean state
        val createdEvents = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(createdEvents)

        novel.addChapter(UUID.randomUUID().toString(), "Chapter 1", 1)
        val beforeCount = novel.uncommittedEvents.size
        novel.publish()

        assertEquals(NovelStatus.PUBLISHED, novel.status)
        assertTrue(novel.uncommittedEvents.last() is NovelPublished)
        assertEquals(beforeCount + 1, novel.uncommittedEvents.size)
    }

    @Test
    fun `should reject publish when no chapters`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")

        val createdEvents = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(createdEvents)

        assertThrows<NovelException> { novel.publish() }
        assertEquals(NovelStatus.DRAFT, novel.status)
    }

    @Test
    fun `should archive published novel`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")

        // Add chapter and publish
        novel.addChapter(UUID.randomUUID().toString(), "Ch 1", 1)
        novel.publish()

        // Commit and rehydrate to simulate persisted state
        val publishedEvents = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(publishedEvents)

        novel.archive()
        assertEquals(NovelStatus.ARCHIVED, novel.status)
    }

    @Test
    @DisplayName("addCharacter should add CharacterEntry and emit CharacterAdded event")
    fun `should add character and emit CharacterAdded event`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        val createdEvents = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(createdEvents)

        novel.addCharacter("char-1", "Hero", listOf("brave", "loyal"), "Former farmer", "gruff")

        val character = novel.getCharacter("char-1")
        assertNotNull(character)
        assertEquals("Hero", character.name)
        assertEquals(listOf("brave", "loyal"), character.traits)
        assertEquals("Former farmer", character.backstory)
        assertEquals("gruff", character.speechStyle)
        assertTrue(character.isAlive)
        assertEquals(1, novel.uncommittedEvents.size)
        assertTrue(novel.uncommittedEvents.last() is CharacterAdded)
    }

    @Test
    @DisplayName("killCharacter should set isAlive=false and emit CharacterKilled event")
    fun `should kill character and emit CharacterKilled event`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        novel.addCharacter("char-1", "Hero", emptyList(), null, null)
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        novel.killCharacter("char-1", "ch-2")

        val character = novel.getCharacter("char-1")
        assertNotNull(character)
        assertFalse(character.isAlive)
        assertEquals("ch-2", character.killedInChapterId)
        assertTrue(novel.uncommittedEvents.last() is CharacterKilled)
    }

    @Test
    @DisplayName("addChapter should increment chapterCount and emit ChapterAdded event")
    fun `should add chapter and increment chapterCount`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        val createdEvents = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(createdEvents)

        assertEquals(0, novel.chapterCount)
        novel.addChapter("ch-1", "Chapter One", 1)
        assertEquals(1, novel.chapterCount)
        assertEquals(1, novel.uncommittedEvents.size)
        assertTrue(novel.uncommittedEvents[0] is ChapterAdded)
    }

    @Test
    @DisplayName("unpublish should set status=DRAFT and emit NovelUnpublished event")
    fun `should unpublish novel back to DRAFT`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        novel.addChapter("ch-1", "Chapter 1", 1)
        novel.publish()
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertDoesNotThrow { novel.unpublish() }
        assertEquals(NovelStatus.DRAFT, novel.status)
        assertTrue(novel.uncommittedEvents.last() is NovelUnpublished)
    }

    @Test
    @DisplayName("rehydrate should restore full aggregate state from event history")
    fun `should rehydrate novel from events preserving state`() {
        val novelId = UUID.randomUUID().toString()
        val events = listOf(
            NovelCreated(
                aggregateId = novelId,
                version = 1L,
                title = "Epic Saga",
                genre = "Fantasy",
                authorId = "author-1",
            ),
            CharacterAdded(
                aggregateId = novelId,
                version = 2L,
                characterId = "char-a",
                name = "Aragorn",
                traits = listOf("brave", "noble"),
            ),
            CharacterAdded(
                aggregateId = novelId,
                version = 3L,
                characterId = "char-b",
                name = "Gandalf",
                traits = listOf("wise"),
            ),
            ChapterAdded(
                aggregateId = novelId,
                version = 4L,
                chapterId = "ch-1",
                title = "The Beginning",
                orderIndex = 1,
            ),
            ChapterAdded(
                aggregateId = novelId,
                version = 5L,
                chapterId = "ch-2",
                title = "The Journey",
                orderIndex = 2,
            ),
            CharacterKilled(
                aggregateId = novelId,
                version = 6L,
                characterId = "char-a",
                killedInChapterId = "ch-2",
            ),
            NovelPublished(aggregateId = novelId, version = 7L),
        )

        val novel = Novel()
        novel.rehydrate(events)

        assertEquals(novelId, novel.id)
        assertEquals("Epic Saga", novel.title)
        assertEquals("Fantasy", novel.genre)
        assertEquals("author-1", novel.authorId)
        assertEquals(NovelStatus.PUBLISHED, novel.status)
        assertEquals(2, novel.chapterCount)

        val aragorn = novel.getCharacter("char-a")
        assertNotNull(aragorn)
        assertEquals("Aragorn", aragorn.name)
        assertFalse(aragorn.isAlive)
        assertEquals("ch-2", aragorn.killedInChapterId)

        val gandalf = novel.getCharacter("char-b")
        assertNotNull(gandalf)
        assertEquals("Gandalf", gandalf.name)
        assertTrue(gandalf.isAlive)
    }

    @Test
    @DisplayName("addCharacter should reject duplicate character id")
    fun `should reject adding character with duplicate id`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        novel.addCharacter("char-1", "Hero", emptyList(), null, null)
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertThrows<NovelException> {
            novel.addCharacter("char-1", "Impostor", emptyList(), null, null)
        }
    }

    @Test
    @DisplayName("killCharacter should reject non-existent character")
    fun `should reject killing non existent character`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertThrows<NovelException> { novel.killCharacter("no-such-char", null) }
    }

    @Test
    @DisplayName("killCharacter should reject already dead character")
    fun `should reject killing already dead character`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        novel.addCharacter("char-1", "Hero", emptyList(), null, null)
        novel.killCharacter("char-1", null)
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertThrows<NovelException> { novel.killCharacter("char-1", null) }
    }

    @Test
    @DisplayName("addChapter should reject when novel is not in DRAFT status")
    fun `should reject addChapter when not DRAFT`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        novel.addChapter("ch-1", "Chapter 1", 1)
        novel.publish()
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertThrows<NovelException> { novel.addChapter("ch-2", "Chapter 2", 2) }
    }

    @Test
    @DisplayName("unpublish should reject when novel is not PUBLISHED")
    fun `should reject unpublish when not PUBLISHED`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertThrows<NovelException> { novel.unpublish() }
    }

    @Test
    @DisplayName("archive should reject when novel is already ARCHIVED")
    fun `should reject archive when already ARCHIVED`() {
        val novel = Novel.create("Test", "Fantasy", "author-1")
        novel.archive()
        val events = novel.uncommittedEvents.toList()
        novel.markCommitted()
        novel.rehydrate(events)

        assertThrows<NovelException> { novel.archive() }
    }
}
