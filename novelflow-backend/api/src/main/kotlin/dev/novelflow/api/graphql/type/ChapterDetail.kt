package dev.novelflow.api.graphql.type

import dev.novelflow.application.readmodel.CharacterReadModel
import java.time.Instant

/**
 * GraphQL type returned by the [chapter] query.
 * Extends the base read-model with eagerly loaded character associations
 * so the frontend can request [characters] in a single query.
 */
data class ChapterDetail(
    val id: String,
    val novelId: String,
    val orderIndex: Int,
    val title: String,
    val content: String?,
    val status: String,
    val summary: String?,
    val isSummarized: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    val characters: List<CharacterReadModel>,
)
