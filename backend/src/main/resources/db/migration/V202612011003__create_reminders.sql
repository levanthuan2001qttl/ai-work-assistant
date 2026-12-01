-- Reminder: đồng thời là hàng đợi gửi thông báo (docs/Architecture.md §4.1)

CREATE TABLE reminders (
    id              uuid         NOT NULL DEFAULT uuidv7(),
    task_id         uuid         NOT NULL,
    user_id         uuid         NOT NULL,
    type            varchar(20)  NOT NULL,
    offset_minutes  integer,
    remind_at       timestamptz  NOT NULL,
    channel         varchar(20)  NOT NULL DEFAULT 'TELEGRAM',
    status          varchar(20)  NOT NULL DEFAULT 'PENDING',
    next_attempt_at timestamptz  NOT NULL,
    attempt_count   integer      NOT NULL DEFAULT 0,
    locked_until    timestamptz,
    sent_at         timestamptz,
    last_error      varchar(500),
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_reminders PRIMARY KEY (id),
    CONSTRAINT fk_reminders_task_id FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_reminders_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_reminders_type CHECK (type IN ('ABSOLUTE', 'BEFORE_DUE')),
    CONSTRAINT ck_reminders_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED', 'CANCELLED')),
    CONSTRAINT ck_reminders_channel CHECK (channel IN ('TELEGRAM', 'EMAIL', 'PUSH')),
    CONSTRAINT ck_reminders_offset_positive CHECK (offset_minutes IS NULL OR offset_minutes > 0),
    CONSTRAINT ck_reminders_offset CHECK (type <> 'BEFORE_DUE' OR offset_minutes IS NOT NULL)
);

-- Job quét reminder đến hạn và khôi phục reminder bị kẹt
CREATE INDEX idx_reminders_pending_next_attempt ON reminders (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX idx_reminders_processing_locked ON reminders (locked_until) WHERE status = 'PROCESSING';
CREATE INDEX idx_reminders_task_id ON reminders (task_id);
CREATE INDEX idx_reminders_user_id ON reminders (user_id);

COMMENT ON COLUMN reminders.remind_at IS 'Thời điểm nhắc đã tính (UTC)';
COMMENT ON COLUMN reminders.next_attempt_at IS 'Lần gửi kế tiếp; ban đầu = remind_at (hoặc cuối giờ yên lặng)';
