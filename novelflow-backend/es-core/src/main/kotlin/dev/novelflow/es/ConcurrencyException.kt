package dev.novelflow.es

class ConcurrencyException(
    aggregateId: String,
    expectedVersion: Long,
    actualVersion: Long
) : RuntimeException(
    "Concurrency conflict on aggregate $aggregateId: expected version $expectedVersion but was $actualVersion"
)
