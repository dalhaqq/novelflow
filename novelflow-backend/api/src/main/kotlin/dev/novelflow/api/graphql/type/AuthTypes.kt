package dev.novelflow.api.graphql.type

/**
 * Input for the register mutation.
 */
data class RegisterInput(
    val email: String,
    val password: String
)

/**
 * Input for the login mutation.
 */
data class LoginInput(
    val email: String,
    val password: String
)

/**
 * Payload returned by register and login mutations.
 */
data class AuthPayload(
    val token: String,
    val user: UserDto
)

/**
 * Public user representation exposed via GraphQL.
 * Password hash is never included.
 */
data class UserDto(
    val id: String,
    val email: String
)
