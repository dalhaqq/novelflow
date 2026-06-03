package dev.novelflow.es

abstract class Aggregate<E : Event> {
    abstract val id: String
    abstract val aggregateType: String

    private var _version: Long = 0
    val version: Long get() = _version

    private val _uncommittedEvents: MutableList<E> = mutableListOf()
    val uncommittedEvents: List<E> get() = _uncommittedEvents.toList()

    protected fun applyChange(event: E) {
        _uncommittedEvents.add(event)
        apply(event)
    }

    protected abstract fun apply(event: E)

    fun markCommitted() {
        _uncommittedEvents.clear()
    }

    fun rehydrate(events: List<E>, fromVersion: Long = 0) {
        _version = fromVersion
        _uncommittedEvents.clear()
        events.forEach {
            _version = it.version
            apply(it)
        }
    }
}
