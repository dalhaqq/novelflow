package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime

/**
 * Exposed table object mapping to the `projector_offsets` table.
 *
 * Tracks the last processed event ID for each projector.
 * Used by the polling-based NovelProjector to resume from
 * the correct offset after restarts.
 *
 * Schema:
 *   projector_name VARCHAR(100) PRIMARY KEY
 *   last_event_id  UUID
 *   updated_at     TIMESTAMPTZ
 */
object ProjectorOffsetsTable : Table("projector_offsets") {
    val projectorName = varchar("projector_name", 100)
    val lastEventId = uuid("last_event_id").nullable()
    val updatedAt = datetime("updated_at").nullable()

    override val primaryKey = PrimaryKey(projectorName)
}
