package dev.novelflow.es

import java.time.Instant

interface Event {
    val eventId: String
    val aggregateId: String
    val aggregateType: String
    val eventType: String
    val version: Long
    val timestamp: Instant
}
