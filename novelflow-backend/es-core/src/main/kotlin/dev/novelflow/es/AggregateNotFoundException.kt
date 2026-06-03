package dev.novelflow.es

class AggregateNotFoundException(
    aggregateId: String,
    aggregateType: String
) : RuntimeException("$aggregateType with id $aggregateId not found")
