package dev.novelflow.api.graphql.resolver

import com.expediagroup.graphql.server.operations.Query
import dev.novelflow.api.graphql.type.ChapterDetail
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.query.GetChapterQuery
import dev.novelflow.application.query.handler.GetChapterHandler
import dev.novelflow.application.readmodel.ChapterReadModel
import graphql.schema.DataFetchingEnvironment

/**
 * GraphQL resolver for chapter queries.
 *
 * ## Queries
 * - `chapter(id)` — returns a single chapter by ID
 * - `chapters(novelId)` — returns all chapters for a novel ordered by [ChapterReadModel.orderIndex]
 *
 * The authenticated user's identity is obtained from the [DataFetchingEnvironment] parameter,
 * which is injected automatically by the graphql-kotlin framework.
 *
 * @param getChapterHandler      Handler for single-chapter queries.
 * @param chapterReadRepository  Read repository for multi-chapter queries.
 */
class ChapterResolver(
    private val getChapterHandler: GetChapterHandler,
    private val chapterReadRepository: ChapterReadRepository,
    private val novelReadRepository: NovelReadRepository,
) : Query {

    /**
     * Look up a single chapter by its aggregate ID.
     *
     * Returns `null` when no chapter exists for the given ID.
     */
    suspend fun chapter(
        id: String,
        dfe: DataFetchingEnvironment,
    ): ChapterDetail? {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        val readModel = getChapterHandler.handle(
            GetChapterQuery(
                chapterId = id,
                requestedBy = userId,
            ),
        ) ?: return null
        return ChapterDetail(
            id = readModel.id,
            novelId = readModel.novelId,
            orderIndex = readModel.orderIndex,
            title = readModel.title,
            content = readModel.content,
            status = readModel.status,
            summary = readModel.summary,
            isSummarized = readModel.isSummarized,
            createdAt = readModel.createdAt,
            updatedAt = readModel.updatedAt,
            characters = novelReadRepository.findCharactersByChapterId(readModel.id),
        )
    }

    /**
     * List all chapters belonging to a novel, ordered by [ChapterReadModel.orderIndex].
     *
     * Returns an empty list when the novel has no chapters or does not exist.
     */
    suspend fun chapters(
        novelId: String,
        dfe: DataFetchingEnvironment,
    ): List<ChapterReadModel> {
        return chapterReadRepository.findByNovelId(novelId)
    }
}
