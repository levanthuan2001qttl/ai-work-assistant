-- Refresh token: chỉ lưu SHA-256, xoay vòng theo family (docs/Architecture.md §6)

CREATE TABLE refresh_tokens (
    id             uuid         NOT NULL DEFAULT uuidv7(),
    user_id        uuid         NOT NULL,
    token_hash     varchar(64)  NOT NULL,
    family_id      uuid         NOT NULL,
    expires_at     timestamptz  NOT NULL,
    revoked_at     timestamptz,
    replaced_by_id uuid,
    user_agent     varchar(255),
    ip_address     varchar(45),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT fk_refresh_tokens_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);

COMMENT ON COLUMN refresh_tokens.token_hash IS 'SHA-256 (hex) của refresh token, không lưu token gốc';
COMMENT ON COLUMN refresh_tokens.family_id IS 'Các token sinh ra từ cùng một lần đăng nhập';
