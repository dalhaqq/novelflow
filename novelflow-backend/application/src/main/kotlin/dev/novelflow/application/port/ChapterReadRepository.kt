package dev.novelflow.application.port

import dev.novelflow.application.readmodel.ChapterReadModel

interface ChapterReadRepository {
    fun findById(chapterId: String): ChapterReadModel?
    fun findByNovelId(novelId: String): List<ChapterReadModel>
}
