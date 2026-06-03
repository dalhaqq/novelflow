package dev.novelflow.es

import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory [CommandBus] that dispatches commands to registered handlers
 * by matching on the command's Java class.
 *
 * Thread-safe via [ConcurrentHashMap]. Handlers are registered eagerly
 * during application startup and never mutated after that point.
 */
class InMemoryCommandBus : CommandBus {

    private val handlers = ConcurrentHashMap<Class<*>, CommandHandler<*>>()

    override fun <C : Any> registerHandler(commandType: Class<C>, handler: CommandHandler<C>) {
        handlers[commandType] = handler
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun <C : Any> send(command: C): Any? {
        val commandType = command!!::class.java
        val handler = handlers[commandType]
            ?: throw IllegalArgumentException("No handler registered for ${commandType.simpleName}")
        return (handler as CommandHandler<C>).handle(command)
    }
}
