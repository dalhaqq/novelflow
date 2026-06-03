package dev.novelflow.api.graphql.type

import dev.novelflow.application.query.EventLogEntry
import dev.novelflow.application.readmodel.NovelReadModel

/**
 * GraphQL representation of novel status.
 * Mirrors the domain [dev.novelflow.domain.aggregate.NovelStatus].
 */
enum class GraphQLNovelStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED
}

/**
 * GraphQL representation of chapter status.
 * Mirrors the domain [dev.novelflow.domain.aggregate.ChapterStatus].
 */
enum class GraphQLChapterStatus {
    PENDING,
    GENERATING,
    COMPLETED,
    FAILED
}

data class NovelEdge(
    val cursor: String,
    val node: NovelReadModel,
)

data class NovelConnection(
    val edges: List<NovelEdge>,
    val pageInfo: PageInfo,
    val totalCount: Int,
)

data class EventLogEdge(
    val cursor: String,
    val node: EventLogEntry,
)

data class EventLogConnection(
    val edges: List<EventLogEdge>,
    val pageInfo: PageInfo,
    val totalCount: Int,
)

data class PageInfo(
    val hasNextPage: Boolean,
    val hasPreviousPage: Boolean = false,
    val startCursor: String? = null,
    val endCursor: String? = null,
)
