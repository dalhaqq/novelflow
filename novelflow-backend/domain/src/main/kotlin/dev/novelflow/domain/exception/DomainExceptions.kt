package dev.novelflow.domain.exception

/** Base exception for all domain invariant violations */
open class DomainException(message: String) : RuntimeException(message)

/** Thrown when a novel operation violates state constraints */
class NovelException(message: String) : DomainException(message)

/** Thrown when a chapter operation violates state constraints */
class ChapterException(message: String) : DomainException(message)

/** Thrown when a character operation violates constraints */
class CharacterException(message: String) : DomainException(message)
