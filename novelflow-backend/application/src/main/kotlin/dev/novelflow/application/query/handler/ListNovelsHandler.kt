package dev.novelflow.application.query.handler

import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.query.ListNovelsQuery
import dev.novelflow.application.query.PaginatedResult
import dev.novelflow.application.readmodel.NovelReadModel

class ListNovelsHandler(
    private val novelReadRepository: NovelReadRepository,
) {
    suspend fun handle(query: ListNovelsQuery): PaginatedResult<NovelReadModel> {
        val (novels, hasMore, totalCount) = novelReadRepository.findByAuthorId(
            authorId = query.requestedBy,
            limit = query.first,
            after = query.after,
        )
        val endCursor = novels.lastOrNull()?.createdAt?.toString()
        return PaginatedResult(items = novels, hasMore = hasMore, endCursor = endCursor, totalCount = totalCount)
    }
}
