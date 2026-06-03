package dev.novelflow.infrastructure.persistence.tables

import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.json.jsonb

object SnapshotsTable : Table("snapshots") {
    val id = uuid("id")
    val aggregateId = uuid("aggregate_id").uniqueIndex()
    val stateData = jsonb<String>("state_data", Json).nullable()
    val lastEventId = uuid("last_event_id")
    val lastEventVersion = long("last_event_version")
    val updatedAt = datetime("updated_at")

    override val primaryKey = PrimaryKey(id)
}
