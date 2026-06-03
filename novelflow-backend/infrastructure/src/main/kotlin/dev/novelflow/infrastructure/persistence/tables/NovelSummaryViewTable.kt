package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime

/**
 * Exposed table object mapping to the `novel_summary_view` read model table.
 *
 * Schema:
 *   id             UUID PRIMARY KEY
 *   novel_id       UUID         NOT NULL REFERENCES novel_view(id)
 *   from_chapter   INT          NOT NULL
 *   to_chapter     INT          NOT NULL
 *   summary_text   TEXT         NOT NULL
 *   created_at     BIGINT       NOT NULL
 */
object NovelSummaryViewTable : Table("novel_summary_view") {
    val id = uuid("id")
    val novelId = uuid("novel_id")
    val fromChapter = integer("from_chapter")
    val toChapter = integer("to_chapter")
    val summaryText = text("summary_text")
    val createdAt = datetime("created_at")
    override val primaryKey = PrimaryKey(id)
}
