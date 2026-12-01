-- Task (docs/Database.md §3)

CREATE TABLE tasks (
    id                uuid         NOT NULL DEFAULT uuidv7(),
    user_id           uuid         NOT NULL,
    title             varchar(200) NOT NULL,
    description       text,
    status            varchar(20)  NOT NULL DEFAULT 'TODO',
    priority          varchar(10)  NOT NULL DEFAULT 'MEDIUM',
    due_at            timestamptz,
    start_at          timestamptz,
    estimated_minutes integer,
    started_at        timestamptz,
    completed_at      timestamptz,
    source            varchar(20)  NOT NULL DEFAULT 'WEB',
    version           bigint       NOT NULL DEFAULT 0,
    deleted_at        timestamptz,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    updated_at        timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_tasks PRIMARY KEY (id),
    CONSTRAINT fk_tasks_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_tasks_status CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE', 'CANCELLED')),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    CONSTRAINT ck_tasks_source CHECK (source IN ('WEB', 'MOBILE', 'TELEGRAM', 'AI', 'OUTLOOK', 'VOICE')),
    CONSTRAINT ck_tasks_estimated_minutes CHECK (estimated_minutes IS NULL OR estimated_minutes > 0),
    CONSTRAINT ck_tasks_completed_at CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);

CREATE INDEX idx_tasks_user_id ON tasks (user_id);
CREATE INDEX idx_tasks_user_status_due ON tasks (user_id, status, due_at) WHERE deleted_at IS NULL;
CREATE INDEX idx_tasks_user_completed_at ON tasks (user_id, completed_at) WHERE completed_at IS NOT NULL;

COMMENT ON COLUMN tasks.start_at IS 'Giờ dự kiến bắt đầu (AI Planning, Smart Scheduling)';
COMMENT ON COLUMN tasks.started_at IS 'Lần đầu chuyển IN_PROGRESS (thống kê thời gian thực tế)';
COMMENT ON COLUMN tasks.deleted_at IS 'Soft delete; xóa cứng sau 30 ngày';
