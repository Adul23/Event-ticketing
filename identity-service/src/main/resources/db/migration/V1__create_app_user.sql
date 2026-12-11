-- AppUser aggregate root. id is a free-form string, not a generated UUID: the demo booking seed
-- in booking-service (V3) references a readable id 'customer-demo-id' as its buyer_id / JWT
-- "sub", so ids here must hold that literal value as well as a random UUID string (what
-- AuthService.register() generates for a real sign-up).
CREATE TABLE app_user (
    id            VARCHAR(64)  PRIMARY KEY,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,       -- DelegatingPasswordEncoder format: "{bcrypt}$2a$..."
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_app_user_email UNIQUE (email)
);

-- GET /users?email= (ADMIN): case-insensitive substring search
CREATE INDEX ix_app_user_email_lower ON app_user (lower(email));
