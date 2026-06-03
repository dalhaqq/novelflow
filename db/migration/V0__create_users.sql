-- V0__create_users.sql
-- Auth foundation: users table for JWT-based authentication.
-- Runs before V1 (event store) since users are independent of domain events.

CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMPTZ DEFAULT now()
);

-- Index on email for fast lookups during login
CREATE INDEX idx_users_email ON users (email);
