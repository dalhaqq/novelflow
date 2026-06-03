package dev.novelflow.api.graphql.type

import dev.novelflow.application.readmodel.ChapterReadModel
import dev.novelflow.application.readmodel.CharacterReadModel
import java.time.Instant

/**
 * GraphQL type returned by the [novel] query.
 * Extends the base read-model with eagerly loaded child collections
 * so the frontend can request [characters] and [chapters] in a single query.
 */
data class NovelDetail(
    val id: String,
    val title: String,
    val genre: String,
    val authorId: String,
    val status: String,
    val chapterCount: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
    val characters: List<CharacterReadModel>,
    val chapters: List<ChapterReadModel>,
)
