package dev.novelflow.es

interface CommandBus {
    suspend fun <C : Any> send(command: C): Any?

    fun <C : Any> registerHandler(commandType: Class<C>, handler: CommandHandler<C>)
}
