package dev.novelflow.infrastructure.persistence.tables

import org.jetbrains.exposed.sql.Table

/**
 * Exposed table object mapping to the `users` table in PostgreSQL.
 *
 * Schema (from V0__create_users.sql):
 *   id            UUID PRIMARY KEY DEFAULT gen_random_uuid()
 *   email         VARCHAR(255) UNIQUE NOT NULL
 *   password_hash VARCHAR(255) NOT NULL
 */
object UsersTable : Table("users") {
    val id = uuid("id")
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 255)
    override val primaryKey = PrimaryKey(id)
}
