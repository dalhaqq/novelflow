package dev.novelflow.api.graphql.resolver

import com.expediagroup.graphql.server.operations.Mutation
import dev.novelflow.api.graphql.type.AuthPayload
import dev.novelflow.api.graphql.type.LoginInput
import dev.novelflow.api.graphql.type.RegisterInput
import dev.novelflow.api.graphql.type.UserDto
import dev.novelflow.application.auth.JwtService
import dev.novelflow.application.auth.PasswordHasher
import dev.novelflow.application.auth.UserPrincipal
import dev.novelflow.infrastructure.persistence.AuthRepository

/**
 * GraphQL mutation resolver for authentication operations.
 *
 * Provides register and login mutations that return a signed JWT
 * along with the user's public profile ([UserDto]).
 *
 * Database operations are delegated to [AuthRepository] which wraps
 * Exposed queries against the `users` table.
 *
 * @param jwtService      JWT token generation and validation
 * @param passwordHasher  Password hashing and verification
 * @param authRepository  User persistence operations
 */
class AuthMutation(
    private val jwtService: JwtService,
    private val passwordHasher: PasswordHasher,
    private val authRepository: AuthRepository
) : Mutation {

    /**
     * Register a new user account.
     *
     * 1. Check email uniqueness → throw if duplicate
     * 2. Hash the password
     * 3. Persist the new user
     * 4. Generate a signed JWT
     * 5. Return [AuthPayload] with token and user info
     */
    fun register(input: RegisterInput): AuthPayload {
        val email = input.email

        if (authRepository.emailExists(email)) {
            throw RuntimeException("Email already registered")
        }

        val passwordHash = passwordHasher.hash(input.password)
        val userId = authRepository.createUser(email, passwordHash)

        val token = jwtService.generateToken(
            UserPrincipal(userId = userId, email = email)
        )

        return AuthPayload(
            token = token,
            user = UserDto(
                id = userId,
                email = email
            )
        )
    }

    /**
     * Authenticate an existing user.
     *
     * 1. Look up user by email → throw if not found
     * 2. Verify password hash → throw if mismatch
     * 3. Generate a signed JWT
     * 4. Return [AuthPayload] with token and user info
     */
    fun login(input: LoginInput): AuthPayload {
        val email = input.email

        val row = authRepository.findByEmail(email)
            ?: throw RuntimeException("Invalid credentials")

        val result = passwordHasher.verify(input.password, row.passwordHash)

        if (!result.matches) {
            throw RuntimeException("Invalid credentials")
        }

        // Transparently upgrade legacy SHA-256 hashes to bcrypt
        val upgraded = result.upgradedHash
        if (upgraded != null) {
            authRepository.updatePassword(row.id, upgraded)
        }

        val token = jwtService.generateToken(
            UserPrincipal(userId = row.id, email = email)
        )

        return AuthPayload(
            token = token,
            user = UserDto(
                id = row.id,
                email = email
            )
        )
    }
}
