-- Persist raw Telegram updates for diagnostics/reprocessing.
CREATE TABLE raw_data (
    id      BIGSERIAL PRIMARY KEY,
    event   JSONB
);

-- Administrative accounts used by rest-service authentication.
CREATE TABLE admin_user (
    id              BIGSERIAL PRIMARY KEY,
    username        VARCHAR(64)  NOT NULL UNIQUE,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    last_login_at   TIMESTAMP,
    created_at      TIMESTAMP,
    updated_at      TIMESTAMP
);

-- Store only hashes of refresh tokens, never the raw token returned to clients.
CREATE TABLE refresh_token (
    id              BIGSERIAL PRIMARY KEY,
    admin_user_id   BIGINT       NOT NULL,
    token_hash      VARCHAR(64)  NOT NULL,
    expires_at      TIMESTAMP    NOT NULL,
    revoked         BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP,
    CONSTRAINT fk_refresh_token_admin_user
        FOREIGN KEY (admin_user_id) REFERENCES admin_user (id),
    CONSTRAINT uq_refresh_token_token_hash UNIQUE (token_hash)
);

-- JTI values are unique identifiers from access JWTs.
CREATE TABLE revoked_token (
    id              BIGSERIAL PRIMARY KEY,
    admin_user_id   BIGINT       NOT NULL,
    jti             VARCHAR(36)  NOT NULL,
    expires_at      TIMESTAMP    NOT NULL,
    revoked_at      TIMESTAMP,
    CONSTRAINT fk_revoked_token_admin_user
        FOREIGN KEY (admin_user_id) REFERENCES admin_user (id),
    CONSTRAINT uq_revoked_token_jti UNIQUE (jti)
);

