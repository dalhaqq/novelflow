package dev.novelflow.api.epub

import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.http.*
import dev.novelflow.application.auth.JwtService
import dev.novelflow.application.port.AIClient
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository

/**
 * POST /api/v1/novels/{novelId}/suggest-plot
 *
 * Auth: JWT (Bearer token in Authorization header or ?token= query param)
 * Ownership: checks novel.authorId == token userId
 * Body: optional { "instruction": "custom guidance for the AI" }
 *
 * Builds a prompt from existing chapters and characters, calls AIClient
 * for a one-shot plot suggestion, and returns { plot: "..." }.
 */
fun Route.suggestPlotRoute(
    jwtService: JwtService,
    novelRepo: NovelReadRepository,
    chapterRepo: ChapterReadRepository,
    aiClient: AIClient,
) {
    post("/api/v1/novels/{novelId}/suggest-plot") {
        // -- Auth (same pattern as epub route)
        val token = call.request.headers["Authorization"]?.removePrefix("Bearer ")
            ?: call.request.queryParameters["token"]
            ?: return@post call.respondText(
                """{"error":"Authentication required"}""",
                ContentType.Application.Json,
                HttpStatusCode.Unauthorized,
            )

        val principal = jwtService.validateToken(token)
            ?: return@post call.respondText(
                """{"error":"Invalid or expired token"}""",
                ContentType.Application.Json,
                HttpStatusCode.Unauthorized,
            )

        val userId = principal.userId
        val novelId = call.parameters["novelId"]
            ?: return@post call.respondText(
                """{"error":"Missing novelId"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )

        // -- Ownership check
        val novel = novelRepo.findById(novelId)
            ?: return@post call.respondText(
                """{"error":"Novel not found"}""",
                ContentType.Application.Json,
                HttpStatusCode.NotFound,
            )

        if (novel.authorId != userId) {
            return@post call.respondText(
                """{"error":"Not authorized"}""",
                ContentType.Application.Json,
                HttpStatusCode.Forbidden,
            )
        }

        // -- Optional instruction from request body
        val body = try {
            kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                .decodeFromString<SuggestPlotRequest>(call.receiveText())
        } catch (_: Exception) {
            SuggestPlotRequest()
        }

        // -- Build prompt
        val chapters = chapterRepo.findByNovelId(novelId)
            .filter { it.title.isNotBlank() }
            .sortedBy { it.orderIndex }
            .takeLast(10) // last 10 chapters for context

        val novelCharacters = novelRepo.findCharactersByNovelId(novelId)
        val selectedCharacters = novelCharacters.filter { it.id in body.selectedCharacterIds }
        val hasChapters = chapters.isNotEmpty()
        val hasTitle = body.title.isNotBlank()

        val prompt = buildString {
            appendLine("You are a creative writing assistant for a novel writing app.")
            appendLine()
            appendLine("Novel title: \"${novel.title}\"")
            appendLine("Genre: ${novel.genre}")
            appendLine()

            if (hasTitle) {
                appendLine("The user is planning a chapter titled: \"${body.title}\"")
                appendLine()
            }

            if (selectedCharacters.isNotEmpty()) {
                appendLine("Characters appearing in this chapter:")
                selectedCharacters.forEach { char ->
                    val status = if (char.isAlive) "Alive" else "Dead (flashback only)"
                    append("- ${char.name} [$status]")
                    if (char.traits.isNotEmpty()) {
                        append(" — ${char.traits.joinToString(", ")}")
                    }
                    appendLine()
                    if (!char.backstory.isNullOrBlank()) {
                        appendLine("  Backstory: ${char.backstory}")
                    }
                }
                appendLine()
            }

            if (hasChapters) {
                appendLine("Existing chapters (for context):")
                chapters.forEach { ch ->
                    appendLine()
                    appendLine("--- Chapter ${ch.orderIndex}: ${ch.title} ---")
                    // include first 300 chars of content as flavor
                    val snippet = ch.content
                        ?.take(300)
                        ?.replace('\n', ' ')
                        ?: "(no content yet)"
                    appendLine(snippet)
                }
            } else {
                appendLine("This novel has no chapters yet.")
            }
            appendLine()
            appendLine("The user wants a plot suggestion for the NEXT chapter.")
            if (body.instruction.isNotBlank()) {
                appendLine("Additional instruction: ${body.instruction}")
            }
            appendLine()
            appendLine("Write a concise, creative plot summary (3-5 sentences) for the upcoming chapter.")
            appendLine("Make sure the plot focuses on the characters listed above and continues naturally from the existing story.")
            appendLine("Output ONLY the plot text. Do NOT include labels, markdown headers, or meta commentary.")
        }

        // -- Call AI
        val plot = buildString {
            aiClient.generateContent(prompt).collect { chunk ->
                append(chunk)
            }
        }

        call.respondText(
            """{"plot":"${plot.trim().replace("\\", "\\\\").replace("\"", "\\\"")}"}""",
            ContentType.Application.Json,
            HttpStatusCode.OK,
        )
    }
}

@kotlinx.serialization.Serializable
private data class SuggestPlotRequest(
    val instruction: String = "",
    val title: String = "",
    val selectedCharacterIds: List<String> = emptyList(),
)
