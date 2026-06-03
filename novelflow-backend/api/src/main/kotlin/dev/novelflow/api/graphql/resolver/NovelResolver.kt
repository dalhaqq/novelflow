package dev.novelflow.api.graphql.resolver

import com.expediagroup.graphql.generator.annotations.GraphQLDescription
import com.expediagroup.graphql.server.operations.Query
import dev.novelflow.api.graphql.type.EventLogConnection
import dev.novelflow.api.graphql.type.EventLogEdge
import dev.novelflow.api.graphql.type.NovelConnection
import dev.novelflow.api.graphql.type.NovelDetail
import dev.novelflow.api.graphql.type.NovelEdge
import dev.novelflow.api.graphql.type.PageInfo
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.query.GetEventLogQuery
import dev.novelflow.application.query.GetNovelQuery
import dev.novelflow.application.query.ListNovelsQuery
import dev.novelflow.application.query.handler.GetEventLogHandler
import dev.novelflow.application.query.handler.GetNovelHandler
import dev.novelflow.application.query.handler.ListNovelsHandler
import dev.novelflow.application.readmodel.NovelReadModel
import graphql.schema.DataFetchingEnvironment

/**
 * GraphQL query resolver for novel read operations.
 *
 * Queries delegate directly to their respective query handlers.
 * Mutations are defined in [NovelMutation].
 *
 * Every operation enforces authentication through the [DataFetchingEnvironment] which
 * is injected by the graphql-kotlin framework from the Ktor bearer-token
 * principal (see [dev.novelflow.api.security.AuthMiddleware]).
 *
 * @param getNovelHandler    Handler for fetching a single novel read-model
 * @param listNovelsHandler  Handler for paginated novel listing
 * @param getEventLogHandler Handler for fetching event-log entries
 */
class NovelResolver(
    private val getNovelHandler: GetNovelHandler,
    private val listNovelsHandler: ListNovelsHandler,
    private val getEventLogHandler: GetEventLogHandler,
    private val novelRepo: NovelReadRepository,
    private val chapterRepo: ChapterReadRepository,
) : Query {

    /**
     * Returns a single novel by its aggregate ID.
     * Returns null when the novel does not exist or the caller is not the author.
     */
    @GraphQLDescription("Returns a single novel by ID")
    suspend fun novel(
        id: String,
        dfe: DataFetchingEnvironment,
    ): NovelDetail? {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        val readModel = getNovelHandler.handle(GetNovelQuery(id, userId))
            ?: return null
        return NovelDetail(
            id = readModel.id,
            title = readModel.title,
            genre = readModel.genre,
            authorId = readModel.authorId,
            status = readModel.status,
            chapterCount = readModel.chapterCount,
            createdAt = readModel.createdAt,
            updatedAt = readModel.updatedAt,
            characters = novelRepo.findCharactersByNovelId(readModel.id),
            chapters = chapterRepo.findByNovelId(readModel.id),
        )
    }

    /**
     * Returns a paginated list of novels owned by the authenticated user.
     *
     * @param first  Maximum number of novels to return (default 20)
     * @param after  Opaque cursor for cursor-based pagination
     */
    @GraphQLDescription("Lists novels for the authenticated user")
    suspend fun novels(
        first: Int? = 20,
        after: String? = null,
        dfe: DataFetchingEnvironment,
    ): NovelConnection {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        val limit = first ?: 20
        val result = listNovelsHandler.handle(ListNovelsQuery(userId, limit, after))
        return NovelConnection(
            edges = result.items.map { NovelEdge(cursor = it.createdAt.toString(), node = it) },
            pageInfo = PageInfo(
                hasNextPage = result.hasMore,
                startCursor = result.items.firstOrNull()?.id,
                endCursor = result.items.lastOrNull()?.id,
            ),
            totalCount = result.totalCount,
        )
    }

    /**
     * Returns a paginated event log for a given aggregate (novel, chapter, etc.).
     *
     * @param aggregateId  ID of the aggregate whose event log to retrieve
     * @param first        Maximum number of events to return (default 50)
     * @param after        Opaque cursor for cursor-based pagination
     */
    @GraphQLDescription("Returns the event log for a given aggregate")
    suspend fun eventLog(
        aggregateId: String,
        first: Int = 50,
        after: String? = null,
        dfe: DataFetchingEnvironment,
    ): EventLogConnection {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        val result = getEventLogHandler.handle(
            GetEventLogQuery(aggregateId, userId, first, after),
        )
        return EventLogConnection(
            edges = result.items.map { EventLogEdge(cursor = it.eventId, node = it) },
            pageInfo = PageInfo(
                hasNextPage = result.hasMore,
                startCursor = result.items.firstOrNull()?.eventId,
                endCursor = result.items.lastOrNull()?.eventId,
            ),
            totalCount = result.totalCount,
        )
    }
}
