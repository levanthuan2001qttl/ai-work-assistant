-- Kênh thông báo, mã liên kết Telegram, log gửi thông báo (docs/Database.md §3)

CREATE TABLE notification_channels (
    id           uuid         NOT NULL DEFAULT uuidv7(),
    user_id      uuid         NOT NULL,
    type         varchar(20)  NOT NULL,
    target       varchar(255) NOT NULL,
    display_name varchar(100),
    enabled      boolean      NOT NULL DEFAULT true,
    verified_at  timestamptz  NOT NULL,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_notification_channels PRIMARY KEY (id),
    CONSTRAINT fk_notification_channels_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_notification_channels_type CHECK (type IN ('TELEGRAM', 'EMAIL')),
    -- Mỗi chat Telegram / email chỉ gắn với một tài khoản
    CONSTRAINT uk_notification_channels_type_target UNIQUE (type, target)
);

CREATE INDEX idx_notification_channels_user_id ON notification_channels (user_id);
-- Mỗi tài khoản chỉ liên kết một Telegram
CREATE UNIQUE INDEX uk_notification_channels_user_telegram ON notification_channels (user_id) WHERE type = 'TELEGRAM';

CREATE TABLE telegram_link_codes (
    code       varchar(64) NOT NULL,
    user_id    uuid        NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_telegram_link_codes PRIMARY KEY (code),
    CONSTRAINT fk_telegram_link_codes_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    -- Telegram deep link chỉ chấp nhận A-Z, a-z, 0-9, _ và -
    CONSTRAINT ck_telegram_link_codes_code CHECK (code ~ '^[A-Za-z0-9_-]{16,64}$')
);

CREATE INDEX idx_telegram_link_codes_user_id ON telegram_link_codes (user_id);

CREATE TABLE notification_logs (
    id                  uuid         NOT NULL DEFAULT uuidv7(),
    user_id             uuid         NOT NULL,
    channel             varchar(20)  NOT NULL,
    event_type          varchar(50)  NOT NULL,
    reference_id        uuid,
    status              varchar(20)  NOT NULL,
    provider_message_id varchar(100),
    error_message       varchar(500),
    created_at          timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_notification_logs PRIMARY KEY (id),
    CONSTRAINT fk_notification_logs_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_notification_logs_status CHECK (status IN ('SENT', 'FAILED'))
);

CREATE INDEX idx_notification_logs_user_created ON notification_logs (user_id, created_at DESC);
