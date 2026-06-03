package dev.novelflow.application.query.handler

import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.query.GetChapterQuery
import dev.novelflow.application.readmodel.ChapterReadModel

class GetChapterHandler(
    private val chapterReadRepository: ChapterReadRepository,
) {
    suspend fun handle(query: GetChapterQuery): ChapterReadModel? {
        return chapterReadRepository.findById(query.chapterId)
    }
}
