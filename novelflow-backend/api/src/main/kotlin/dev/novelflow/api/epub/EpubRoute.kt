package dev.novelflow.api.epub

import dev.novelflow.application.auth.JwtService
import dev.novelflow.application.port.ChapterReadRepository
import dev.novelflow.application.port.NovelReadRepository
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.epubRoute(
    jwtService: JwtService,
    novelRepo: NovelReadRepository,
    chapterRepo: ChapterReadRepository,
) {
    val generator = EpubGenerator()

    get("/api/v1/novels/{novelId}/epub") {
        // -- Auth (header first, query param fallback for <a> downloads)
        val token = call.request.headers["Authorization"]?.removePrefix("Bearer ")
            ?: call.request.queryParameters["token"]
            ?: return@get call.respondText(
                """{"error":"Authentication required"}""",
                ContentType.Application.Json,
                HttpStatusCode.Unauthorized,
            )

        val principal = jwtService.validateToken(token)
            ?: return@get call.respondText(
                """{"error":"Invalid or expired token"}""",
                ContentType.Application.Json,
                HttpStatusCode.Unauthorized,
            )

        val userId = principal.userId

        // -- Fetch novel
        val novelId = call.parameters["novelId"]
            ?: return@get call.respondText(
                """{"error":"Missing novelId"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )

        val novel = novelRepo.findById(novelId)
            ?: return@get call.respondText(
                """{"error":"Novel not found"}""",
                ContentType.Application.Json,
                HttpStatusCode.NotFound,
            )

        if (novel.authorId != userId) {
            return@get call.respondText(
                """{"error":"You do not own this novel"}""",
                ContentType.Application.Json,
                HttpStatusCode.Forbidden,
            )
        }

        if (novel.status != "PUBLISHED") {
            return@get call.respondText(
                """{"error":"Novel must be published to download EPUB"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )
        }

        val chapters = chapterRepo.findByNovelId(novelId)
            .filter { it.content != null }

        if (chapters.isEmpty()) {
            return@get call.respondText(
                """{"error":"No chapters with content found"}""",
                ContentType.Application.Json,
                HttpStatusCode.BadRequest,
            )
        }

        val authorName = principal.email

        val epubBytes = generator.generate(novel, chapters, authorName)

        val filename = novel.title
            .replace(Regex("[^a-zA-Z0-9 _-]"), "")
            .replace(" ", "_")
            .take(80) + ".epub"

        call.response.header(
            HttpHeaders.ContentDisposition,
            ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, filename)
                .toString(),
        )
        call.respondBytes(epubBytes, ContentType("application", "epub+zip"))
    }
}
