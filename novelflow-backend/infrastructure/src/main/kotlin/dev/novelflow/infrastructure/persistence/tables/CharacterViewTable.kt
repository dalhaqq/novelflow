package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime

/**
 * Exposed table object mapping to the `character_view` read model table.
 *
 * Schema:
 *   id            UUID PRIMARY KEY
 *   novel_id      UUID         NOT NULL REFERENCES novel_view(id)
 *   name          VARCHAR(255) NOT NULL
 *   traits        TEXT         NOT NULL (JSON array of trait strings)
 *   backstory     TEXT         NULLABLE
 *   speech_style  VARCHAR(255) NULLABLE
 *   is_alive      BOOLEAN      NOT NULL DEFAULT TRUE
 *   created_at    BIGINT       NOT NULL
 */
object CharacterViewTable : Table("character_view") {
    val id = uuid("id")
    val novelId = uuid("novel_id")
    val name = varchar("name", 255)
    val traits = text("traits")
    val backstory = text("backstory").nullable()
    val speechStyle = varchar("speech_style", 255).nullable()
    val isAlive = bool("is_alive").default(true)
    val createdAt = datetime("created_at")
    override val primaryKey = PrimaryKey(id)
}
