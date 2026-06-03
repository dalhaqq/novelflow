package dev.novelflow.domain.aggregate

import dev.novelflow.domain.event.*
import dev.novelflow.es.Aggregate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class NovelException(message: String) : RuntimeException(message)

@Serializable
enum class NovelStatus {
    DRAFT, PUBLISHED, ARCHIVED
}

@Serializable
data class CharacterEntry(
    val id: String,
    val name: String,
    val traits: List<String> = emptyList(),
    val backstory: String? = null,
    val speechStyle: String? = null,
    val isAlive: Boolean = true,
    val killedInChapterId: String? = null
)

/**
 * Serializable state snapshot for faster aggregate rehydration.
 * Captures every field needed to restore a Novel without replaying events.
 */
@Serializable
data class NovelState(
    val id: String,
    val title: String,
    val genre: String,
    val authorId: String,
    val status: NovelStatus,
    val characters: Map<String, CharacterEntry>,
    val chapterOrder: List<String>,
    val chapterCount: Int,
    val version: Long
)

class Novel : Aggregate<NovelEvent>() {
    override lateinit var id: String
    override val aggregateType: String get() = "Novel"

    lateinit var title: String
        private set
    lateinit var genre: String
        private set
    lateinit var authorId: String
        private set
    var status: NovelStatus = NovelStatus.DRAFT
        private set

    private val characters: MutableMap<String, CharacterEntry> = mutableMapOf()
    private val chapterOrder: MutableList<String> = mutableListOf()

    fun getCharacter(characterId: String): CharacterEntry? = characters[characterId]
    var chapterCount: Int = 0
        private set

    companion object {
        fun create(title: String, genre: String, authorId: String): Novel {
            val novel = Novel()
            val id = java.util.UUID.randomUUID().toString()
            val event = NovelCreated(
                aggregateId = id,
                version = 1L,
                title = title,
                genre = genre,
                authorId = authorId
            )
            novel.applyChange(event)
            return novel
        }
    }

    fun addCharacter(id: String, name: String, traits: List<String>, backstory: String?, speechStyle: String?) {
        if (characters.containsKey(id)) {
            throw NovelException("Character with id $id already exists")
        }
        val event = CharacterAdded(
            aggregateId = this.id,
            version = version + 1,
            characterId = id,
            name = name,
            traits = traits,
            backstory = backstory,
            speechStyle = speechStyle
        )
        applyChange(event)
    }

    fun killCharacter(characterId: String, killedInChapterId: String?) {
        val character = characters[characterId]
            ?: throw NovelException("Character with id $characterId not found")
        if (!character.isAlive) {
            throw NovelException("Character with id $characterId is already dead")
        }
        val event = CharacterKilled(
            aggregateId = this.id,
            version = version + 1,
            characterId = characterId,
            killedInChapterId = killedInChapterId
        )
        applyChange(event)
    }

    fun addChapter(
        chapterId: String,
        title: String,
        orderIndex: Int,
        characterIds: List<String> = emptyList(),
        flashbackCharacterIds: List<String> = emptyList(),
        plot: String? = null,
    ) {
        if (status != NovelStatus.DRAFT) {
            throw NovelException("Cannot add chapter in $status status")
        }
        val event = ChapterAdded(
            aggregateId = this.id,
            version = version + 1,
            chapterId = chapterId,
            title = title,
            orderIndex = orderIndex,
            characterIds = characterIds,
            flashbackCharacterIds = flashbackCharacterIds,
            plot = plot,
        )
        applyChange(event)
    }

    fun publish() {
        if (status != NovelStatus.DRAFT) {
            throw NovelException("Cannot publish novel in $status status")
        }
        if (chapterCount < 1) {
            throw NovelException("Cannot publish novel with no chapters")
        }
        val event = NovelPublished(
            aggregateId = this.id,
            version = version + 1
        )
        applyChange(event)
    }

    fun unpublish() {
        if (status != NovelStatus.PUBLISHED) {
            throw NovelException("Cannot unpublish novel in $status status")
        }
        val event = NovelUnpublished(
            aggregateId = this.id,
            version = version + 1
        )
        applyChange(event)
    }

    fun archive() {
        if (status == NovelStatus.ARCHIVED) {
            throw NovelException("Novel is already archived")
        }
        val event = NovelArchived(
            aggregateId = this.id,
            version = version + 1
        )
        applyChange(event)
    }

    override fun apply(event: NovelEvent) {
        when (event) {
            is NovelCreated -> {
                id = event.aggregateId
                title = event.title
                genre = event.genre
                authorId = event.authorId
                status = NovelStatus.DRAFT
            }
            is CharacterAdded -> {
                characters[event.characterId] = CharacterEntry(
                    id = event.characterId,
                    name = event.name,
                    traits = event.traits,
                    backstory = event.backstory,
                    speechStyle = event.speechStyle
                )
            }
            is CharacterKilled -> {
                val existing = characters[event.characterId]!!
                characters[event.characterId] = existing.copy(
                    isAlive = false,
                    killedInChapterId = event.killedInChapterId
                )
            }
            is ChapterAdded -> {
                chapterOrder.add(event.chapterId)
                chapterCount++
            }
            is NovelPublished -> {
                status = NovelStatus.PUBLISHED
            }
            is NovelUnpublished -> {
                status = NovelStatus.DRAFT
            }
            is NovelArchived -> {
                status = NovelStatus.ARCHIVED
            }
        }
    }

    private val json = Json { encodeDefaults = true }

    fun snapshotState(): NovelState = NovelState(
        id = id,
        title = title,
        genre = genre,
        authorId = authorId,
        status = status,
        characters = characters.toMap(),
        chapterOrder = chapterOrder.toList(),
        chapterCount = chapterCount,
        version = version
    )

    fun toSnapshotJson(): String = json.encodeToString(snapshotState())

    fun restoreSnapshot(jsonString: String) {
        val state = json.decodeFromString<NovelState>(jsonString)
        id = state.id
        title = state.title
        genre = state.genre
        authorId = state.authorId
        status = state.status
        characters.clear()
        characters.putAll(state.characters)
        chapterOrder.clear()
        chapterOrder.addAll(state.chapterOrder)
        chapterCount = state.chapterCount
    }
}
