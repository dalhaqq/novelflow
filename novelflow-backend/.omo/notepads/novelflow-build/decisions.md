# es-core Decisions

## Wave 1 - Foundation Classes

### Decision: Covariant type parameter on Aggregate
- abstract class Aggregate<out E : Event> uses out for covariance
- Rationale: allows Aggregate<out Event> to be passed where a specific event subtype is not needed
- Trade-off: applyChange() and rehydrate() are restricted to E type

### Decision: No snapshot support in Aggregate base
- Snapshotting is an infrastructure concern, not core domain
- Will be added at repository level if needed
- Keeps Aggregate base class simple and focused

### Decision: markCommitted() clears uncommitted events
- Called after successful persistence to event store
- Allows retry on ConcurrencyException without double-applying events
- Events are preserved in-memory until explicitly committed

### Decision: rehydrate() resets version
- Enables safe re-rehydration of the same aggregate instance
- Prevents version drift if called multiple times