-- Người dùng và cài đặt cá nhân (docs/Database.md §3)

CREATE TABLE users (
    id            uuid         NOT NULL DEFAULT uuidv7(),
    email         varchar(255) NOT NULL,
    password_hash varchar(100) NOT NULL,
    full_name     varchar(100) NOT NULL,
    timezone      varchar(50)  NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    locale        varchar(10)  NOT NULL DEFAULT 'vi',
    role          varchar(20)  NOT NULL DEFAULT 'USER',
    status        varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    last_login_at timestamptz,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'LOCKED')),
    CONSTRAINT ck_users_locale CHECK (locale IN ('vi', 'en'))
);

-- Email không phân biệt hoa thường
CREATE UNIQUE INDEX uk_users_email ON users (lower(email));

COMMENT ON TABLE users IS 'Tài khoản người dùng (sản phẩm cá nhân, mỗi tài khoản có dữ liệu riêng)';
COMMENT ON COLUMN users.timezone IS 'Tên múi giờ IANA, dùng để tính "hôm nay" và hiển thị';

CREATE TABLE user_settings (
    user_id                  uuid        NOT NULL,
    work_start_time          time        NOT NULL DEFAULT '08:30',
    work_end_time            time        NOT NULL DEFAULT '17:30',
    work_days                smallint[]  NOT NULL DEFAULT '{1,2,3,4,5}',
    default_reminder_minutes integer,
    quiet_hours_start        time,
    quiet_hours_end          time,
    updated_at               timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_user_settings PRIMARY KEY (user_id),
    CONSTRAINT fk_user_settings_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_settings_work_hours CHECK (work_start_time < work_end_time),
    CONSTRAINT ck_user_settings_default_reminder CHECK (default_reminder_minutes IS NULL OR default_reminder_minutes > 0)
);

COMMENT ON COLUMN user_settings.work_days IS 'Ngày làm việc theo ISO: 1 = Thứ Hai ... 7 = Chủ Nhật';
COMMENT ON COLUMN user_settings.default_reminder_minutes IS 'NULL = không tự tạo reminder khi task có hạn';
