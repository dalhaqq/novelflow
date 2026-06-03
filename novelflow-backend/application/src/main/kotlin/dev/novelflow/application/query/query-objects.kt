package dev.novelflow.application.query

import java.time.Instant

data class PaginatedResult<T>(
    val items: List<T>,
    val hasMore: Boolean,
    val endCursor: String?,
    val totalCount: Int = 0,
)

data class GetNovelQuery(
    val novelId: String,
    val requestedBy: String,
)

data class ListNovelsQuery(
    val requestedBy: String,
    val first: Int = 20,
    val after: String? = null,
)

data class GetChapterQuery(
    val chapterId: String,
    val requestedBy: String,
)

data class GetEventLogQuery(
    val aggregateId: String,
    val requestedBy: String,
    val first: Int = 50,
    val after: String? = null,
)

data class EventLogEntry(
    val eventId: String,
    val aggregateId: String,
    val eventType: String,
    val data: Map<String, Any?>,
    val version: Long,
    val createdAt: Instant,
)
