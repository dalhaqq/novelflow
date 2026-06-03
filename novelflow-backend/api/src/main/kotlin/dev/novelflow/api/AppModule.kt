package dev.novelflow.api

import com.expediagroup.graphql.generator.SchemaGeneratorConfig
import com.expediagroup.graphql.generator.TopLevelObject
import com.expediagroup.graphql.generator.toSchema
import dev.novelflow.api.graphql.resolver.AuthMutation
import dev.novelflow.api.graphql.resolver.ChapterResolver
import dev.novelflow.api.graphql.resolver.NovelMutation
import dev.novelflow.api.graphql.resolver.NovelResolver

import dev.novelflow.api.graphql.resolver.SubscriptionResolver
import dev.novelflow.api.security.CurrentUserHolder
import dev.novelflow.application.ai.AIGenerationPipeline
import dev.novelflow.application.ai.ContextBuilder
import dev.novelflow.application.ai.SummarizationJob
import dev.novelflow.application.auth.JwtService
import dev.novelflow.application.auth.PasswordHasher
import dev.novelflow.application.command.AddChapterCommand
import dev.novelflow.application.command.AddCharacterCommand
import dev.novelflow.application.command.ArchiveNovelCommand
import dev.novelflow.application.command.CreateNovelCommand
import dev.novelflow.application.command.GenerateChapterCommand
import dev.novelflow.application.command.KillCharacterCommand
import dev.novelflow.application.command.PublishNovelCommand
import dev.novelflow.application.command.UnpublishNovelCommand
import dev.novelflow.application.command.handler.AddChapterHandler
import dev.novelflow.application.command.handler.AddCharacterHandler
import dev.novelflow.application.command.handler.ArchiveNovelHandler
import dev.novelflow.application.command.handler.CreateNovelHandler
import dev.novelflow.application.command.handler.GenerateChapterHandler
import dev.novelflow.application.command.handler.KillCharacterHandler
import dev.novelflow.application.command.handler.PublishNovelHandler
import dev.novelflow.application.command.handler.UnpublishNovelHandler
import dev.novelflow.application.port.AppConfig
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import dev.novelflow.application.query.handler.GetChapterHandler
import dev.novelflow.application.query.handler.GetEventLogHandler
import dev.novelflow.application.query.handler.GetNovelHandler
import dev.novelflow.application.query.handler.ListNovelsHandler
import dev.novelflow.es.CommandBus
import dev.novelflow.es.EventStore
import dev.novelflow.es.InMemoryCommandBus
import dev.novelflow.infrastructure.ai.OpenAIClient
import dev.novelflow.infrastructure.config.DatabaseConfig
import dev.novelflow.infrastructure.config.MigrationRunner
import dev.novelflow.infrastructure.event.InMemoryEventPublisher
import dev.novelflow.infrastructure.persistence.AuthRepository
import dev.novelflow.infrastructure.persistence.PostgresChapterReadRepository
import dev.novelflow.infrastructure.persistence.PostgresEventStore
import dev.novelflow.infrastructure.persistence.PostgresNovelReadRepository
import dev.novelflow.infrastructure.projection.NovelProjector
import graphql.schema.GraphQLSchema
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.exposed.sql.Database
import javax.sql.DataSource

class AppModule(appConfig: AppConfig) {

    // ── Infrastructure layer ──────────────────────────────────────────────

    val dataSource: DataSource = DatabaseConfig.createDataSource(appConfig.db)
    val db: Database = DatabaseConfig.connect(dataSource)
    val eventStore: EventStore = PostgresEventStore(dataSource)
    val eventPublisher = InMemoryEventPublisher()
    val novelRepo: NovelReadRepository = PostgresNovelReadRepository(dataSource)
    val chapterRepo: ChapterReadRepository = PostgresChapterReadRepository(dataSource)
    val aiClient = OpenAIClient(appConfig.ai)

    // ── Auth services ─────────────────────────────────────────────────────

    val jwtService = JwtService(appConfig.auth)
    val passwordHasher = PasswordHasher
    val authRepo = AuthRepository()

    // ── Application layer ─────────────────────────────────────────────────

    val contextBuilder = ContextBuilder(novelRepo, chapterRepo)
    val summarizationJob = SummarizationJob(chapterRepo, novelRepo, aiClient, eventStore, eventPublisher)

    // ── Projector (must exist before aiPipeline for synchronous flush) ─────

    val projector = NovelProjector(eventStore, dataSource, appConfig.projector.pollIntervalMs)
    private val projectorScope = CoroutineScope(SupervisorJob())

    val aiPipeline = AIGenerationPipeline(contextBuilder, aiClient, eventStore, eventPublisher, summarizationJob, projector)

    // ── Command bus with all registered handlers ──────────────────────────

    val commandBus: CommandBus = InMemoryCommandBus().apply {
        registerHandler(
            CreateNovelCommand::class.java,
            CreateNovelHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
        registerHandler(
            AddCharacterCommand::class.java,
            AddCharacterHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
        registerHandler(
            KillCharacterCommand::class.java,
            KillCharacterHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
        registerHandler(
            AddChapterCommand::class.java,
            AddChapterHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
        registerHandler(
            GenerateChapterCommand::class.java,
            GenerateChapterHandler(
                eventStore,
                eventPublisher,
                ::getCurrentUserId,
            ) { chapterId, prompt ->
                aiPipeline.generate(chapterId, prompt)
            },
        )
        registerHandler(
            PublishNovelCommand::class.java,
            PublishNovelHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
        registerHandler(
            ArchiveNovelCommand::class.java,
            ArchiveNovelHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
        registerHandler(
            UnpublishNovelCommand::class.java,
            UnpublishNovelHandler(eventStore, eventPublisher, ::getCurrentUserId),
        )
    }

    // ── Query handlers ────────────────────────────────────────────────────

    val getNovelHandler = GetNovelHandler(novelRepo)
    val listNovelsHandler = ListNovelsHandler(novelRepo)
    val getChapterHandler = GetChapterHandler(chapterRepo)
    val getEventLogHandler = GetEventLogHandler(eventStore)

    // ── GraphQL resolvers ─────────────────────────────────────────────────

    val novelResolver = NovelResolver(getNovelHandler, listNovelsHandler, getEventLogHandler, novelRepo, chapterRepo)
    val novelMutation = NovelMutation(commandBus, getNovelHandler, getChapterHandler, projector, eventStore, novelRepo, chapterRepo)
    val chapterResolver = ChapterResolver(getChapterHandler, chapterRepo, novelRepo)
    val subscriptionResolver = SubscriptionResolver(eventPublisher, chapterRepo, novelRepo)
    val authMutation = AuthMutation(jwtService, passwordHasher, authRepo)

    fun startProjector() {
        projector.startPolling(projectorScope)
    }

    fun runMigrations() = MigrationRunner.migrate(dataSource)

    fun getSchema(): GraphQLSchema {
        val config = SchemaGeneratorConfig(
            supportedPackages = listOf("dev.novelflow.api.graphql.resolver"),
        )
        return toSchema(
            config = config,
            queries = listOf(TopLevelObject(novelResolver), TopLevelObject(chapterResolver)),
            mutations = listOf(TopLevelObject(authMutation), TopLevelObject(novelMutation)),
            subscriptions = listOf(TopLevelObject(subscriptionResolver)),
        )
    }

    private suspend fun getCurrentUserId(): String =
        CurrentUserHolder.userId
            ?: throw IllegalStateException("No authenticated user in request context")
}
