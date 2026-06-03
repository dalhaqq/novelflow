package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.json.jsonb
import org.jetbrains.exposed.sql.javatime.datetime

/**
 * Exposed table object mapping to the `events` table in PostgreSQL.
 *
 * Schema (from V1__create_event_store.sql):
 *   id             UUID PRIMARY KEY DEFAULT gen_random_uuid()
 *   aggregate_id   UUID NOT NULL
 *   aggregate_type VARCHAR(50)
 *   event_type     VARCHAR(100)
 *   event_data     JSONB NOT NULL
 *   version        BIGINT NOT NULL
 *   created_at     TIMESTAMPTZ DEFAULT now()
 *
 * UNIQUE (aggregate_id, version)
 *
 * Note: `created_at` is read-only via Exposed (no insert-time value).
 * The DB default (now()) populates it on insert.
 */
object EventsTable : Table("events") {
    val id = uuid("id")
    val aggregateId = uuid("aggregate_id")
    val aggregateType = varchar("aggregate_type", 50).nullable()
    val eventType = varchar("event_type", 100).nullable()
    val eventData = jsonb<String>("event_data", serialize = { it }, deserialize = { it })
    val version = long("version")
    val createdAt = datetime("created_at")

    override val primaryKey = PrimaryKey(id)
}
