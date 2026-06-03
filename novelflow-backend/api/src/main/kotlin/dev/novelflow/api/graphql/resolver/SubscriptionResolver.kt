package dev.novelflow.api.graphql.resolver

import com.expediagroup.graphql.server.operations.Subscription
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.domain.event.ChapterContentStreamed
import dev.novelflow.domain.event.ChapterEvent
import dev.novelflow.infrastructure.event.InMemoryEventPublisher
import graphql.schema.DataFetchingEnvironment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map

/**
 * Status update emitted by the [SubscriptionResolver.chapterStatusChanged] subscription.
 *
 * @property chapterId  The aggregate ID of the chapter that changed.
 * @property status     The event type describing what changed (e.g. `ChapterGenerationStarted`,
 *                      `ChapterContentStreamed`, `ChapterGenerationCompleted`, `ChapterGenerationFailed`).
 */
data class ChapterStatusUpdate(
    val chapterId: String,
    val status: String,
)

/**
 * GraphQL subscription resolver for real-time chapter generation updates.
 *
 * Provides two scoped subscriptions that allow clients to receive push notifications
 * during AI-assisted chapter writing:
 *
 *  1. **chapterTextStream** — emits content chunks as the AI generates them.
 *  2. **chapterStatusChanged** — emits lifecycle events (started / streamed / completed / failed).
 *
 * Both subscriptions validate that the requesting user owns the novel that owns the
 * requested chapter. The auth check runs once at subscription time; events are then
 * pushed in real time from the [InMemoryEventPublisher]'s shared event flow.
 *
 * ## Architecture
 *
 * Subscriptions are Flow-based: graphql-kotlin's [com.expediagroup.graphql.server.operations.Subscription]
 * marker interface signals to the schema generator that this class defines subscription fields.
 * Methods returning `Flow<T>` are automatically wired as GraphQL subscription resolvers.
 * The [InMemoryEventPublisher.subscribe] call scopes events to the chapter's aggregate ID,
 * so no polling or buffering is involved — events arrive as they are published.
 *
 * @param eventPublisher         In-memory event bus that relays [dev.novelflow.es.Event] instances.
 * @param chapterReadRepository  Read-model lookup for chapter metadata (used in auth check).
 * @param novelReadRepository    Read-model lookup for novel ownership (used in auth check).
 */
class SubscriptionResolver(
    private val eventPublisher: InMemoryEventPublisher,
    private val chapterReadRepository: ChapterReadRepository,
    private val novelReadRepository: NovelReadRepository,
) : Subscription {

    /**
     * Real-time content stream for a single chapter's AI generation.
     *
     * Emits each text chunk as the AI produces it. The stream completes when
     * the generation finishes or fails.
     *
     * ### Auth
     *
     * Before returning the event flow the resolver looks up the chapter,
     * resolves its parent novel, and verifies that the userId from the DFE matches
     * the novel's [dev.novelflow.application.readmodel.NovelReadModel.authorId].
     *
     * ### Schema
     *
     * ```graphql
     * type Subscription {
     *   chapterTextStream(chapterId: String!): String!
     * }
     * ```
     *
     * @param chapterId  The aggregate ID of the chapter being generated.
     * @param dfe        Injected GraphQL context carrying the authenticated user's identity.
     * @return A cold [Flow] that emits content chunks as [ChapterContentStreamed] events arrive.
     */
    fun chapterTextStream(
        chapterId: String,
        dfe: DataFetchingEnvironment,
    ): Flow<String> {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        val chapter = chapterReadRepository.findById(chapterId)
            ?: throw RuntimeException("Chapter not found")
        val novel = novelReadRepository.findById(chapter.novelId)
            ?: throw RuntimeException("Novel not found")
        require(novel.authorId == userId) { "Not authorized" }

        return eventPublisher.subscribe(chapterId)
            .filterIsInstance<ChapterContentStreamed>()
            .map { it.chunk }
    }

    /**
     * Real-time status change stream for a single chapter.
     *
     * Emits a [ChapterStatusUpdate] for every [ChapterEvent] published for this
     * chapter, including `ChapterGenerationStarted`, `ChapterContentStreamed`,
     * `ChapterGenerationCompleted`, and `ChapterGenerationFailed`.
     *
     * ### Auth
     *
     * Same ownership check as [chapterTextStream].
     *
     * ### Schema
     *
     * ```graphql
     * type Subscription {
     *   chapterStatusChanged(chapterId: String!): ChapterStatusUpdate!
     * }
     * ```
     *
     * @param chapterId  The aggregate ID of the chapter to watch.
     * @param dfe        Injected GraphQL context carrying the authenticated user's identity.
     * @return A cold [Flow] that emits [ChapterStatusUpdate] as chapter events arrive.
     */
    fun chapterStatusChanged(
        chapterId: String,
        dfe: DataFetchingEnvironment,
    ): Flow<ChapterStatusUpdate> {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        val chapter = chapterReadRepository.findById(chapterId)
            ?: throw RuntimeException("Chapter not found")
        val novel = novelReadRepository.findById(chapter.novelId)
            ?: throw RuntimeException("Novel not found")
        require(novel.authorId == userId) { "Not authorized" }

        return eventPublisher.subscribe(chapterId)
            .filterIsInstance<ChapterEvent>()
            .map { event ->
                val status = when (event) {
                    is dev.novelflow.domain.event.ChapterGenerationStarted -> "GENERATING"
                    is ChapterContentStreamed -> "GENERATING"
                    is dev.novelflow.domain.event.ChapterGenerationCompleted -> "COMPLETED"
                    is dev.novelflow.domain.event.ChapterGenerationFailed -> "FAILED"
                    else -> event.eventType
                }
                ChapterStatusUpdate(chapterId = chapterId, status = status)
            }
    }
}
