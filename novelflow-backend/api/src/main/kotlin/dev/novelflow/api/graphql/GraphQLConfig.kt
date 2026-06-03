package dev.novelflow.api.graphql

import com.expediagroup.graphql.server.ktor.KtorGraphQLContextFactory
import dev.novelflow.api.AppModule
import dev.novelflow.api.security.CurrentUserHolder
import graphql.GraphQLContext
import io.ktor.server.request.*

class NovelFlowContextFactory(
    private val appModule: AppModule,
) : KtorGraphQLContextFactory() {

    override suspend fun generateContext(request: ApplicationRequest): GraphQLContext {
        CurrentUserHolder.userId = null  // clear from previous request (prevents thread reuse leak)
        val builder = GraphQLContext.newContext()

        var authHeader = request.headers["Authorization"]
        if (authHeader == null) {
            val tokenParam = request.queryParameters["token"]
            if (tokenParam != null) {
                authHeader = "Bearer $tokenParam"
            }
        }

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            val token = authHeader.removePrefix("Bearer ")
            println("[GQLCTX] Token parts: ${token.split(".").size}")
            println("[GQLCTX] Token len: ${token.length}")
            try {
                val user = appModule.jwtService.validateToken(token)
                println("[GQLCTX] validateToken result: ${user != null}, userId: ${user?.userId}")
                if (user != null) {
                    builder.of("userId", user.userId)
                    CurrentUserHolder.userId = user.userId
                }
            } catch (e: Exception) {
                println("[GQLCTX] validateToken threw: ${e::class.simpleName}: ${e.message}")
            }
        }

        return builder.build()
    }
}
