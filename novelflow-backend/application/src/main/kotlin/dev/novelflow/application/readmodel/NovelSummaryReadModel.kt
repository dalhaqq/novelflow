package dev.novelflow.application.readmodel

import java.time.Instant

data class NovelSummaryReadModel(
    val id: String,
    val novelId: String,
    val fromChapter: Int,
    val toChapter: Int,
    val summaryText: String,
    val createdAt: Instant,
)