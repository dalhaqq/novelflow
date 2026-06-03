package dev.novelflow.infrastructure.persistence

import dev.novelflow.infrastructure.persistence.tables.UsersTable
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

/**
 * Repository for user authentication persistence.
 *
 * Wraps Exposed queries against [UsersTable] so that callers
 * (e.g. GraphQL resolvers) do not need direct access to Exposed APIs.
 */
class AuthRepository {

    /**
     * Insert a new user row and return the generated UUID as a string.
     */
    fun createUser(email: String, passwordHash: String): String = transaction {
        val userId = UUID.randomUUID()
        UsersTable.insert {
            it[UsersTable.id] = userId
            it[UsersTable.email] = email
            it[UsersTable.passwordHash] = passwordHash
        }
        userId.toString()
    }

    /**
     * Look up a user by email. Returns null if not found.
     */
    fun findByEmail(email: String): UserRow? = transaction {
        UsersTable.selectAll()
            .where { UsersTable.email eq email }
            .singleOrNull()
            ?.let { row ->
                UserRow(
                    id = row[UsersTable.id].toString(),
                    email = row[UsersTable.email],
                    passwordHash = row[UsersTable.passwordHash]
                )
            }
    }

    /**
     * Check whether an email is already registered.
     */
    fun emailExists(email: String): Boolean = transaction {
        UsersTable.selectAll()
            .where { UsersTable.email eq email }
            .count() > 0
    }

    /**
     * Update a user's password hash (e.g. during hash algorithm migration).
     */
    fun updatePassword(userId: String, passwordHash: String): Unit = transaction {
        UsersTable.update(
            where = { UsersTable.id eq UUID.fromString(userId) }
        ) {
            it[UsersTable.passwordHash] = passwordHash
        }
    }
}

/**
 * Read-only projection of a users row.
 * Contains no Exposed types so it is safe to expose across module boundaries.
 */
data class UserRow(
    val id: String,
    val email: String,
    val passwordHash: String
)
