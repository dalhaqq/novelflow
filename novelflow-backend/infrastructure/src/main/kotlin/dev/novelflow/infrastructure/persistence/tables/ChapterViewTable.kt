package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime

/**
 * Exposed table object mapping to the `chapter_view` read model table.
 *
 * Schema:
 *   id             UUID PRIMARY KEY
 *   novel_id       UUID         NOT NULL REFERENCES novel_view(id)
 *   order_index    INT          NOT NULL
 *   title          VARCHAR(255) NOT NULL
 *   content        TEXT         NULLABLE
 *   status         VARCHAR(50)  NOT NULL
 *   summary        TEXT         NULLABLE
 *   is_summarized  BOOLEAN      NOT NULL DEFAULT FALSE
 *   created_at     BIGINT       NOT NULL
 *   updated_at     BIGINT       NOT NULL
 */
object ChapterViewTable : Table("chapter_view") {
    val id = uuid("id")
    val novelId = uuid("novel_id")
    val orderIndex = integer("order_index")
    val title = varchar("title", 255)
    val content = text("content").nullable()
    val status = varchar("status", 50)
    val summary = text("summary").nullable()
    val isSummarized = bool("is_summarized").default(false)
    val plot = text("plot").nullable()
    val createdAt = datetime("created_at")
    val updatedAt = datetime("updated_at")
    override val primaryKey = PrimaryKey(id)
}
