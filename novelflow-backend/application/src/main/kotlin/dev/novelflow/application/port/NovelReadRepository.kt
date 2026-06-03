package dev.novelflow.application.port

import dev.novelflow.application.readmodel.CharacterReadModel
import dev.novelflow.application.readmodel.NovelReadModel
import dev.novelflow.application.readmodel.NovelSummaryReadModel

interface NovelReadRepository {
    fun findById(novelId: String): NovelReadModel?
    fun findByAuthorId(authorId: String, limit: Int, after: String?): Triple<List<NovelReadModel>, Boolean, Int>
    fun findCharactersByNovelId(novelId: String): List<CharacterReadModel>
    fun findCharactersByChapterId(chapterId: String): List<CharacterReadModel>
    fun findCharacterById(characterId: String): CharacterReadModel?
    fun findSummariesByNovelId(novelId: String): List<NovelSummaryReadModel>
    suspend fun saveSummary(summary: NovelSummaryReadModel)
}
