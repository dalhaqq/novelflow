package dev.novelflow.application.port

import kotlinx.coroutines.flow.Flow

interface AIClient {
    suspend fun generateContent(prompt: String): Flow<String>
}