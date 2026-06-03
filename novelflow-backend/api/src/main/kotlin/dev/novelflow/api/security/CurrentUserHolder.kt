package dev.novelflow.api.security

/**
 * Thread-local holder for the current authenticated user's ID.
 *
 * Set by the GraphQL context factory (wired via [AuthMiddleware]) at the
 * start of each request and cleared afterward. Read by command handlers
 * that need the caller's identity for authorization (e.g. publish, archive).
 *
 * Using [ThreadLocal] is acceptable here because Ktor with the Netty engine
 * processes each HTTP request on a single worker thread, and the command
 * handlers execute within the same coroutine / thread context as the resolver.
 */
object CurrentUserHolder {
    private val holder = ThreadLocal<String>()

    /** The ID of the currently authenticated user, or null if not set. */
    var userId: String?
        get() = holder.get()
        set(value) {
            if (value != null) holder.set(value) else holder.remove()
        }
}
