package dev.novelflow.application.readmodel

import java.time.Instant

data class NovelReadModel(
    val id: String,
    val title: String,
    val genre: String,
    val authorId: String,
    val status: String,
    val chapterCount: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
)
