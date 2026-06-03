package dev.novelflow.es

interface CommandHandler<in C : Any> {
    suspend fun handle(command: C): Any?
}
