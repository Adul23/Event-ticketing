-- AppUser (1) -> UserRole (N): a user can hold several of CUSTOMER / ORGANIZER / ADMIN.
CREATE TABLE user_role (
    id      BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL REFERENCES app_user (id),
    role    VARCHAR(20) NOT NULL,
    CONSTRAINT ck_user_role_role CHECK (role IN ('CUSTOMER', 'ORGANIZER', 'ADMIN')),
    CONSTRAINT uq_user_role_user_role UNIQUE (user_id, role)
);

-- GET /users?role= (ADMIN) and loading a user with their roles
CREATE INDEX ix_user_role_user ON user_role (user_id);
