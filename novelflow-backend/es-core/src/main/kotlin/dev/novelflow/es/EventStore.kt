package dev.novelflow.es

interface EventStore {
    suspend fun saveEvents(aggregateId: String, events: List<Event>, expectedVersion: Long)

    suspend fun getEvents(aggregateId: String): List<Event>

    suspend fun getEventsSince(eventId: String?, limit: Int = 100): List<Event>

    /**
     * Returns events for an aggregate with version strictly greater than [afterVersion].
     * Used with snapshot-based rehydration to avoid replaying old events.
     */
    suspend fun getEventsAfterVersion(aggregateId: String, afterVersion: Long): List<Event>

    /**
     * Persists a snapshot checkpoint so the aggregate can resume from this version.
     * [stateJson] is the serialized aggregate state — if provided, future rehydrations
     * can restore this state directly without replaying events before this version.
     */
    suspend fun saveSnapshot(
        aggregateId: String,
        lastEventId: String,
        lastEventVersion: Long,
        stateJson: String? = null
    )

    /**
     * Returns the latest snapshot version for the given aggregate, or null if none exists.
     */
    suspend fun getLatestSnapshotVersion(aggregateId: String): Long?

    /**
     * Returns the serialized aggregate state from the latest snapshot, or null.
     */
    suspend fun loadSnapshotState(aggregateId: String): String?
}
