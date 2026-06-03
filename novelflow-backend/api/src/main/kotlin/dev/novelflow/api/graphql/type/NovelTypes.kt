package dev.novelflow.api.graphql.type

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.createNovel] mutation.
 */
data class CreateNovelInput(
    val title: String,
    val genre: String,
)

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.addCharacter] mutation.
 */
data class AddCharacterInput(
    val novelId: String,
    val name: String,
    val traits: List<String>,
    val backstory: String? = null,
    val speechStyle: String? = null,
)

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.killCharacter] mutation.
 */
data class KillCharacterInput(
    val novelId: String,
    val characterId: String,
    val killedInChapterId: String? = null,
)

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.addChapter] mutation.
 */
data class AddChapterInput(
    val novelId: String,
    val title: String,
    val orderIndex: Int? = null,
    val characterIds: List<String>,
    val flashbackCharacterIds: List<String>? = null,
    val plot: String? = null,
)

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.publishNovel] mutation.
 */
data class PublishNovelInput(
    val novelId: String,
)

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.archiveNovel] mutation.
 */
data class ArchiveNovelInput(
    val novelId: String,
)

/**
 * Input for the [dev.novelflow.api.graphql.resolver.NovelResolver.unpublishNovel] mutation.
 */
data class UnpublishNovelInput(
    val novelId: String,
)


