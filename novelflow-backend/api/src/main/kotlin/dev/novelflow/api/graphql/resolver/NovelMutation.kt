package dev.novelflow.api.graphql.resolver

import com.expediagroup.graphql.generator.annotations.GraphQLDescription
import com.expediagroup.graphql.server.operations.Mutation
import dev.novelflow.api.graphql.type.AddChapterInput
import dev.novelflow.api.graphql.type.AddCharacterInput
import dev.novelflow.api.graphql.type.ArchiveNovelInput
import dev.novelflow.api.graphql.type.CreateNovelInput
import dev.novelflow.api.graphql.type.GenerateChapterInput
import dev.novelflow.api.graphql.type.KillCharacterInput
import dev.novelflow.api.graphql.type.PublishNovelInput
import dev.novelflow.api.graphql.type.UnpublishNovelInput
import dev.novelflow.application.command.AddChapterCommand
import dev.novelflow.application.command.AddCharacterCommand
import dev.novelflow.application.command.ArchiveNovelCommand
import dev.novelflow.application.command.CreateNovelCommand
import dev.novelflow.application.command.GenerateChapterCommand
import dev.novelflow.application.command.KillCharacterCommand
import dev.novelflow.application.command.PublishNovelCommand
import dev.novelflow.application.command.UnpublishNovelCommand
import dev.novelflow.api.security.CurrentUserHolder
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.query.GetChapterQuery
import dev.novelflow.application.query.GetNovelQuery
import dev.novelflow.application.query.handler.GetChapterHandler
import dev.novelflow.application.query.handler.GetNovelHandler
import dev.novelflow.application.readmodel.ChapterReadModel
import dev.novelflow.application.readmodel.CharacterReadModel
import dev.novelflow.application.readmodel.NovelReadModel
import dev.novelflow.es.CommandBus
import dev.novelflow.es.EventStore
import dev.novelflow.infrastructure.projection.NovelProjector
import graphql.schema.DataFetchingEnvironment

/**
 * GraphQL mutation resolver for all novel-writing operations.
 *
 * Every mutation requires authentication — the userId is extracted from
 * the [DataFetchingEnvironment]'s graphQL context (set by [NovelFlowContextFactory]
 * during JWT validation).
 *
 * After storing domain events, the projector is flushed synchronously so the
 * read model is immediately available for the subsequent query (avoids the
 * ~5s CQRS lag from the polling projector).
 */
class NovelMutation(
    private val commandBus: CommandBus,
    private val getNovelHandler: GetNovelHandler,
    private val getChapterHandler: GetChapterHandler,
    private val projector: NovelProjector,
    private val eventStore: EventStore,
    private val novelRepo: NovelReadRepository,
    private val chapterRepo: ChapterReadRepository,
) : Mutation {

    @GraphQLDescription("Creates a new novel")
    suspend fun createNovel(
        input: CreateNovelInput,
        dfe: DataFetchingEnvironment,
    ): NovelReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        CurrentUserHolder.userId = userId // thread-local for command handlers
        val novelId = commandBus.send(CreateNovelCommand(input.title, input.genre)) as String
        projector.processEvents(eventStore) // flush projector so view is available
        return getNovelHandler.handle(GetNovelQuery(novelId, userId))
            ?: throw RuntimeException("Novel was not created")
    }

    @GraphQLDescription("Adds a character to a novel")
    suspend fun addCharacter(
        input: AddCharacterInput,
        dfe: DataFetchingEnvironment,
    ): CharacterReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        CurrentUserHolder.userId = userId
        val characterId = commandBus.send(
            AddCharacterCommand(
                novelId = input.novelId,
                name = input.name,
                traits = input.traits,
                backstory = input.backstory,
                speechStyle = input.speechStyle,
            ),
        ) as String
        projector.processEvents(eventStore) // flush projector so view is available
        return novelRepo.findCharacterById(characterId)
            ?: throw RuntimeException("Character not found")
    }

    @GraphQLDescription("Kills a character in a novel")
    suspend fun killCharacter(
        input: KillCharacterInput,
        dfe: DataFetchingEnvironment,
    ): NovelReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        CurrentUserHolder.userId = userId
        commandBus.send(
            KillCharacterCommand(
                novelId = input.novelId,
                characterId = input.characterId,
                killedInChapterId = input.killedInChapterId,
            ),
        )
        projector.processEvents(eventStore) // flush projector so view is available
        return getNovelHandler.handle(GetNovelQuery(input.novelId, userId))
            ?: throw RuntimeException("Novel not found")
    }

    @GraphQLDescription("Adds a chapter to a novel")
    suspend fun addChapter(
        input: AddChapterInput,
        dfe: DataFetchingEnvironment,
    ): ChapterReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        CurrentUserHolder.userId = userId
        val chapterId = commandBus.send(
            AddChapterCommand(
                novelId = input.novelId,
                title = input.title,
                characterIds = input.characterIds,
                flashbackCharacterIds = input.flashbackCharacterIds ?: emptyList(),
                plot = input.plot,
            ),
        ) as String
        projector.processEvents(eventStore) // flush projector so view is available
        return chapterRepo.findById(chapterId)
            ?: throw RuntimeException("Chapter was not created")
    }

    @GraphQLDescription("Publishes a novel")
    suspend fun publishNovel(
        input: PublishNovelInput,
        dfe: DataFetchingEnvironment,
    ): NovelReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        commandBus.send(PublishNovelCommand(input.novelId))
        projector.processEvents(eventStore) // flush projector so view is available
        return getNovelHandler.handle(GetNovelQuery(input.novelId, userId))
            ?: throw RuntimeException("Novel not found")
    }

    @GraphQLDescription("Unpublishes a novel (returns to DRAFT)")
    suspend fun unpublishNovel(
        input: UnpublishNovelInput,
        dfe: DataFetchingEnvironment,
    ): NovelReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        CurrentUserHolder.userId = userId
        commandBus.send(UnpublishNovelCommand(input.novelId))
        projector.processEvents(eventStore)
        return getNovelHandler.handle(GetNovelQuery(input.novelId, userId))
            ?: throw RuntimeException("Novel not found")
    }

    @GraphQLDescription("Starts AI generation for a chapter")
    suspend fun generateChapter(
        input: GenerateChapterInput,
        dfe: DataFetchingEnvironment,
    ): ChapterReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        CurrentUserHolder.userId = userId
        commandBus.send(
            GenerateChapterCommand(
                novelId = input.novelId,
                chapterId = input.chapterId,
                instruction = input.instruction,
            ),
        )
        projector.processEvents(eventStore)
        return getChapterHandler.handle(
            GetChapterQuery(
                chapterId = input.chapterId,
                requestedBy = userId,
            ),
        ) ?: throw RuntimeException("Chapter not found after generation start")
    }

    @GraphQLDescription("Archives a novel")
    suspend fun archiveNovel(
        input: ArchiveNovelInput,
        dfe: DataFetchingEnvironment,
    ): NovelReadModel {
        val ctx = dfe.getGraphQlContext()
        val userId = if (ctx.hasKey("userId")) ctx.get<String>("userId")
        else throw RuntimeException("Authentication required")
        commandBus.send(ArchiveNovelCommand(input.novelId))
        projector.processEvents(eventStore) // flush projector so view is available
        return getNovelHandler.handle(GetNovelQuery(input.novelId, userId))
            ?: throw RuntimeException("Novel not found")
    }
}
