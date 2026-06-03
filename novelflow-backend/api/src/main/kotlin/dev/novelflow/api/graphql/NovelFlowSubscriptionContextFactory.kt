package dev.novelflow.api.graphql

import com.expediagroup.graphql.server.ktor.subscriptions.KtorGraphQLSubscriptionContextFactory
import dev.novelflow.api.AppModule
import graphql.GraphQLContext
import io.ktor.server.websocket.WebSocketServerSession

/**
 * GraphQL context factory for WebSocket subscriptions.
 *
 * For HTTP queries/mutations, context is built by [NovelFlowContextFactory] from
 * the `Authorization` HTTP header. For WebSocket subscriptions, the
 * graphql-ws protocol sends credentials in the `connection_init` payload's
 * `connectionParams`, which arrives as `params: Any?` here.
 *
 * The [SubscriptionResolver] reads `userId` from `GraphQLContext` — this
 * factory puts it there so the auth check works for subscriptions.
 */
class NovelFlowSubscriptionContextFactory(
    private val appModule: AppModule,
) : KtorGraphQLSubscriptionContextFactory {

    override suspend fun generateContext(
        session: WebSocketServerSession,
        params: Any?,
    ): GraphQLContext {
        val builder = GraphQLContext.newContext()

        // connectionParams from Apollo Client: { Authorization: "Bearer <token>" }
        val authHeader =
            (params as? Map<*, *>)?.get("Authorization") as? String
                ?: (params as? Map<*, *>)?.get("authorization") as? String

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            val token = authHeader.removePrefix("Bearer ")
            try {
                val user = appModule.jwtService.validateToken(token)
                if (user != null) {
                    builder.of("userId", user.userId)
                }
            } catch (_: Exception) {
                // Token invalid — context won't have userId,
                // SubscriptionResolver will throw "Authentication required"
            }
        }

        return builder.build()
    }
}
