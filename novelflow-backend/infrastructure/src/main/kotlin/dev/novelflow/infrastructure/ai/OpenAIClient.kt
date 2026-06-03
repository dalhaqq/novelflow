package dev.novelflow.infrastructure.ai

import dev.novelflow.application.port.AIClient
import dev.novelflow.application.port.AIConfig
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.utils.io.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.*

class OpenAIClient(private val config: AIConfig) : AIClient {

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 60_000
        }
    }

    override suspend fun generateContent(prompt: String): Flow<String> = flow {
        val url = "${config.baseUrl}/chat/completions"
        val requestBody = buildJsonObject {
            put("model", config.modelName)
            put("messages", buildJsonArray {
                addJsonObject {
                    put("role", "user")
                    put("content", prompt)
                }
            })
            put("max_tokens", config.maxTokens)
            put("temperature", config.temperature)
            put("stream", true)
        }

        client.preparePost(url) {
            setBody(requestBody.toString())
            headers {
                append(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
                append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            }
        }.execute { response ->
            if (response.status.value != 200) {
                val errorBody = response.bodyAsText()
                throw RuntimeException(
                    "OpenAI API error [${response.status}]: $errorBody"
                )
            }

            val channel: ByteReadChannel = response.bodyAsChannel()
            while (!channel.isClosedForRead) {
                val line = channel.readUTF8Line() ?: break
                if (line.startsWith("data: ")) {
                    val data = line.removePrefix("data: ")
                    if (data == "[DONE]") break
                    val jsonChunk = Json.decodeFromString<JsonObject>(data)
                    val content = jsonChunk["choices"]
                        ?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("delta")
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    if (content != null) emit(content)
                }
            }
        }
    }
}
