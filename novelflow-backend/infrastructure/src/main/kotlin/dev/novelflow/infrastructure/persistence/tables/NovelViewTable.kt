package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime

/**
 * Exposed table object mapping to the `novel_view` read model table.
 *
 * Schema:
 *   id            UUID PRIMARY KEY
 *   title         VARCHAR(255) NOT NULL
 *   genre         VARCHAR(100) NOT NULL
 *   author_id     UUID NOT NULL
 *   status        VARCHAR(50)  NOT NULL DEFAULT 'DRAFT'
 *   chapter_count INT          NOT NULL DEFAULT 0
 *   created_at    BIGINT       NOT NULL
 *   updated_at    BIGINT       NOT NULL
 */
object NovelViewTable : Table("novel_view") {
    val id = uuid("id")
    val title = varchar("title", 255)
    val genre = varchar("genre", 100)
    val authorId = uuid("author_id")
    val status = varchar("status", 50).default("DRAFT")
    val chapterCount = integer("chapter_count").default(0)
    val createdAt = datetime("created_at")
    val updatedAt = datetime("updated_at")
    override val primaryKey = PrimaryKey(id)
}
