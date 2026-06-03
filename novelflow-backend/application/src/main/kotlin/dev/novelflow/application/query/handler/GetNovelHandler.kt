package dev.novelflow.application.query.handler

import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.query.GetNovelQuery
import dev.novelflow.application.readmodel.NovelReadModel

class GetNovelHandler(
    private val novelReadRepository: NovelReadRepository,
) {
    suspend fun handle(query: GetNovelQuery): NovelReadModel? {
        val novel = novelReadRepository.findById(query.novelId) ?: return null
        if (novel.authorId != query.requestedBy) return null
        return novel
    }
}
