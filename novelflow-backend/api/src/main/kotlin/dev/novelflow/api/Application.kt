package dev.novelflow.api

import com.expediagroup.graphql.server.ktor.GraphQL
import com.expediagroup.graphql.server.ktor.graphQLSubscriptionsRoute
import com.expediagroup.graphql.server.ktor.graphiQLRoute
import dev.novelflow.api.graphql.NovelFlowContextFactory
import dev.novelflow.api.graphql.NovelFlowSubscriptionContextFactory
import dev.novelflow.api.epub.epubRoute
import dev.novelflow.api.epub.suggestPlotRoute
import dev.novelflow.api.security.AuthMiddleware
import dev.novelflow.application.port.AppConfig
import dev.novelflow.domain.exception.ChapterException
import dev.novelflow.domain.exception.CharacterException
import dev.novelflow.domain.exception.NovelException
import dev.novelflow.es.AggregateNotFoundException
import dev.novelflow.es.ConcurrencyException
import com.expediagroup.graphql.generator.hooks.FlowSubscriptionSchemaGeneratorHooks
import graphql.language.IntValue
import graphql.language.StringValue
import graphql.schema.Coercing
import graphql.schema.CoercingParseLiteralException
import graphql.schema.CoercingParseValueException
import graphql.schema.CoercingSerializeException
import graphql.schema.GraphQLScalarType
import io.ktor.http.*
import io.ktor.serialization.jackson.jackson
import io.ktor.server.auth.*
import io.ktor.server.application.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import org.slf4j.LoggerFactory
import java.time.Instant

private object InstantCoercing : Coercing<Instant, String> {
    override fun serialize(input: Any): String {
        val instant = input as? Instant
            ?: throw CoercingSerializeException("Expected Instant but got ${input::class.simpleName}")
        return instant.toString()
    }

    override fun parseValue(input: Any): Instant {
        val value = input as? String
            ?: throw CoercingParseValueException("Expected String but got ${input::class.simpleName}")
        return Instant.parse(value)
    }

    override fun parseLiteral(input: Any): Instant {
        val value = (input as? StringValue)?.value
            ?: throw CoercingParseLiteralException("Expected StringValue but got ${input::class.simpleName}")
        return Instant.parse(value)
    }
}

@Suppress("UNCHECKED_CAST")
private object MapJsonCoercing : Coercing<Map<String, Any?>, String> {
    override fun serialize(input: Any): String {
        val map = input as? Map<String, Any?>
            ?: throw CoercingSerializeException("Expected Map but got ${input::class.simpleName}")
        return serializeMap(map)
    }

    override fun parseValue(input: Any): Map<String, Any?> {
        throw CoercingParseValueException("JSON scalar does not support input")
    }

    override fun parseLiteral(input: Any): Map<String, Any?> {
        throw CoercingParseLiteralException("JSON scalar does not support input")
    }

    private fun serializeMap(map: Map<String, Any?>): String {
        val sb = StringBuilder("{")
        var first = true
        for ((key, value) in map) {
            if (!first) sb.append(",")
            first = false
            sb.append("\"${escapeJson(key)}\":")
            sb.append(serializeValue(value))
        }
        sb.append("}")
        return sb.toString()
    }

    private fun serializeValue(value: Any?): String = when (value) {
        null -> "null"
        is String -> "\"${escapeJson(value)}\""
        is Number -> value.toString()
        is Boolean -> value.toString()
        is List<*> -> value.joinToString(",", "[", "]") { serializeValue(it) }
        is Map<*, *> -> serializeMap(value as Map<String, Any?>)
        else -> "\"${escapeJson(value.toString())}\""
    }

    private fun escapeJson(s: String): String = s
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t")
}

private val InstantScalar: GraphQLScalarType = GraphQLScalarType.newScalar()
    .name("Instant")
    .description("java.time.Instant as ISO-8601 string")
    .coercing(InstantCoercing)
    .build()

private val JsonScalar: GraphQLScalarType = GraphQLScalarType.newScalar()
    .name("JSON")
    .description("Arbitrary JSON data serialized as string")
    .coercing(MapJsonCoercing)
    .build()

private val LongScalar = GraphQLScalarType.newScalar()
    .name("Long")
    .description("64-bit integer")
    .coercing(object : Coercing<Long, Long> {
        override fun serialize(input: Any): Long = when (input) {
            is Long -> input
            is Int -> input.toLong()
            is Number -> input.toLong()
            else -> throw CoercingSerializeException("Expected Long but got ${input::class.simpleName}")
        }

        override fun parseValue(input: Any): Long = when (input) {
            is Long -> input
            is Int -> input.toLong()
            is Number -> input.toLong()
            is String -> input.toLong()
            else -> throw CoercingParseValueException("Expected Long but got ${input::class.simpleName}")
        }

        override fun parseLiteral(input: Any): Long = when (input) {
            is IntValue -> input.value.toLong()
            is StringValue -> input.value.toLong()
            else -> throw CoercingParseLiteralException("Expected IntValue but got ${input::class.simpleName}")
        }
    })
    .build()

fun Application.module(appConfig: AppConfig, appModule: AppModule) {

    install(ContentNegotiation) {
        jackson {
            configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        }
    }

    install(GraphQL) {
        schema {
            packages = listOf("dev.novelflow")
            queries = listOf(appModule.novelResolver, appModule.chapterResolver)
            mutations = listOf(appModule.authMutation, appModule.novelMutation)
            subscriptions = listOf(appModule.subscriptionResolver)
            hooks = object : FlowSubscriptionSchemaGeneratorHooks() {
                override fun willGenerateGraphQLType(type: kotlin.reflect.KType): graphql.schema.GraphQLType? {
                    if (type.classifier == Long::class) {
                        return LongScalar
                    }
                    if (type.classifier == Instant::class) {
                        return InstantScalar
                    }
                    if (type.classifier == Map::class) {
                        return JsonScalar
                    }
                    return null
                }
            }
        }
        server {
            contextFactory = NovelFlowContextFactory(appModule)
            subscriptions {
                contextFactory = NovelFlowSubscriptionContextFactory(appModule)
            }
        }
    }

    AuthMiddleware.install(this, appModule.jwtService)

    install(WebSockets)

    install(CORS) {
        allowHost("localhost:3000", schemes = listOf("http", "https"))
        allowHost("127.0.0.1:3000")
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Get)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowCredentials = true
    }

    routing {
        get("/health") {
            call.respondText("""{"status":"ok"}""", ContentType.Application.Json)
        }
        val graphQLPlugin = application.plugin(GraphQL)
        post("/graphql") {
            val response = graphQLPlugin.server.execute(call.request)
            response?.let { call.respond(it) } ?: call.respondText(
                """{"error":"Bad Request"}""", ContentType.Application.Json, HttpStatusCode.BadRequest
            )
        }
        get("/graphql") {
            val response = graphQLPlugin.server.execute(call.request)
            response?.let { call.respond(it) } ?: call.respondText(
                """{"error":"Bad Request"}""", ContentType.Application.Json, HttpStatusCode.BadRequest
            )
        }
        options("/graphql") {
            call.respond(HttpStatusCode.OK)
        }
        graphQLSubscriptionsRoute(endpoint = "graphql")
        graphiQLRoute()

        epubRoute(
            jwtService = appModule.jwtService,
            novelRepo = appModule.novelRepo,
            chapterRepo = appModule.chapterRepo,
        )
        suggestPlotRoute(
            jwtService = appModule.jwtService,
            novelRepo = appModule.novelRepo,
            chapterRepo = appModule.chapterRepo,
            aiClient = appModule.aiClient,
        )
    }

    install(StatusPages) {
        exception<ConcurrencyException> { call, cause ->
            call.respondText(
                """{"error":"Conflict","message":"${cause.message}"}""",
                ContentType.Application.Json,
                HttpStatusCode.Conflict,
            )
        }
        exception<AggregateNotFoundException> { call, cause ->
            call.respondText(
                """{"error":"Not Found","message":"${cause.message}"}""",
                ContentType.Application.Json,
                HttpStatusCode.NotFound,
            )
        }
        exception<NovelException> { call, cause ->
            call.respondText(
                """{"error":"Bad Request","message":"${cause.message}"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )
        }
        exception<ChapterException> { call, cause ->
            call.respondText(
                """{"error":"Bad Request","message":"${cause.message}"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )
        }
        exception<CharacterException> { call, cause ->
            call.respondText(
                """{"error":"Bad Request","message":"${cause.message}"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )
        }
        exception<Throwable> { call, cause ->
            val logger = LoggerFactory.getLogger("dev.novelflow.api.Application")
            logger.error("Unhandled exception", cause)
            call.respondText(
                """{"error":"Internal Server Error"}""",
                ContentType.Application.Json,
                HttpStatusCode.InternalServerError,
            )
        }
    }

    appModule.startProjector()
}
