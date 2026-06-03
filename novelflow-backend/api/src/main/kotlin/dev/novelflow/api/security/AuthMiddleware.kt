package dev.novelflow.api.security

import dev.novelflow.application.auth.JwtService
import dev.novelflow.application.auth.UserPrincipal
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.util.*

/**
 * Ktor authentication plugin that validates JWT bearer tokens via [JwtService]
 * and populates the authenticated [UserPrincipal] into the call context.
 *
 * Usage in Application.module():
 * ```kotlin
 * AuthMiddleware.install(this, jwtService)
 * ```
 *
 * Then in any route handler:
 * ```kotlin
 * val user = call.requireUser()
 * val userId = user.userId
 * ```
 *
 * @see AuthContext for the typed accessor API.
 */
object AuthMiddleware {
    fun install(application: Application, jwtService: JwtService) {
        application.authentication {
            bearer {
                authenticate { tokenCredential ->
                    try {
                        jwtService.validateToken(tokenCredential.token)?.let { user ->
                            setUser(user)
                            AuthPrincipal(user)
                        }
                    } catch (e: Exception) {
                        null
                    }
                }
            }
        }
    }
}

/**
 * Ktor [Principal] wrapper for [UserPrincipal].
 *
 * Required because [UserPrincipal] is a data class in the application layer
 * and cannot extend [Principal] directly. This adapter bridges the two layers
 * while keeping a clean separation of concerns.
 */
class AuthPrincipal(val user: UserPrincipal)

/**
 * Internal attribute key used to store the authenticated [UserPrincipal] in the call context.
 */
private val USER_KEY = AttributeKey<UserPrincipal>("user")

/**
 * Type-safe accessors for the authenticated [UserPrincipal] from an [ApplicationCall].
 *
 * The user is set automatically during bearer token authentication
 * (see [AuthMiddleware.install]) and can be retrieved at any point downstream
 * in the request pipeline.
 *
 * Examples:
 * ```kotlin
 * val user = call.requireUser()       // throws if unauthenticated
 * val user = call.getUser()            // nullable, safe access
 * ```
 */
object AuthContext

/**
 * Store the authenticated [UserPrincipal] in the call attributes.
 *
 * Called by [AuthMiddleware.install] during bearer token validation.
 */
fun ApplicationCall.setUser(user: UserPrincipal) {
    attributes.put(USER_KEY, user)
}

/**
 * Retrieve the authenticated [UserPrincipal] from the call attributes, or null
 * if no user has been authenticated for this request.
 */
fun ApplicationCall.getUser(): UserPrincipal? {
    return attributes.getOrNull(USER_KEY)
}

/**
 * Retrieve the authenticated [UserPrincipal] from the call attributes, or throw
 * [IllegalStateException] if no user has been authenticated.
 */
fun ApplicationCall.requireUser(): UserPrincipal {
    return getUser()
        ?: throw IllegalStateException("No authenticated user in request context")
}
