package dev.novelflow.application.readmodel

import java.time.Instant

data class ChapterReadModel(
    val id: String,
    val novelId: String,
    val orderIndex: Int,
    val title: String,
    val content: String?,
    val status: String,
    val summary: String?,
    val isSummarized: Boolean,
    val plot: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
)
