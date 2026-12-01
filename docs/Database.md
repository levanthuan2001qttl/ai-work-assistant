# Database

> **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01
> **CSDL:** PostgreSQL 18 (tối thiểu 16) · **Truy cập dữ liệu:** Spring Data JPA + SQL thuần cho truy vấn phức tạp · **Migration:** Flyway
> Liên quan: [Architecture](Architecture.md) · [API](API.md)

---

## Lựa chọn CSDL

**Đã chốt: PostgreSQL.** Lý do phù hợp lâu dài:

| Tiêu chí | PostgreSQL |
|----------|-----------|
| Chi phí & bản quyền | Mã nguồn mở (giấy phép PostgreSQL), miễn phí, không phụ thuộc nhà cung cấp |
| Độ ổn định | Phát triển hơn 30 năm, mỗi bản lớn được hỗ trợ 5 năm |
| Phù hợp dữ liệu | Dữ liệu có quan hệ chặt (user → task → reminder), cần transaction và ràng buộc toàn vẹn |
| Tính năng cho dự án | `JSONB` (lưu kết quả AI, thống kê), `FOR UPDATE SKIP LOCKED` (hàng đợi reminder), `FILTER` và window function (dashboard, analytics), full-text search |
| Mở rộng cho AI | Extension **pgvector**: lưu embedding để tìm task tương tự hoặc tìm kiếm theo ngữ nghĩa sau này, không cần thêm vector DB riêng |
| Đường nâng cấp | Có dịch vụ managed trên mọi cloud (AWS RDS/Aurora, Google Cloud SQL, Azure, Supabase, Neon): chuyển từ VPS lên cloud không phải đổi code |

Các phương án đã cân nhắc:
- **MySQL:** cũng tốt, nhưng yếu hơn về JSON, truy vấn phân tích và extension (không có pgvector).
- **MongoDB:** không phù hợp vì dữ liệu mang tính quan hệ, cần ràng buộc và transaction giữa nhiều bảng.

**Cách truy cập dữ liệu: Spring Data JPA (Hibernate) + SQL thuần khi cần.**
- **JPA** cho CRUD và nghiệp vụ: viết nhanh, có sẵn optimistic locking (`@Version`), auditing, phân trang. Hợp với Flyway (`ddl-auto=validate`) và MapStruct.
- **SQL thuần** (`JdbcClient` hoặc `@Query(nativeQuery = true)`) cho truy vấn đặc thù: job reminder (`SKIP LOCKED`), thống kê dashboard và analytics. Các truy vấn này đặt trong class `*QueryRepository` riêng.
- Không chọn MyBatis: phải viết SQL cho cả CRUD đơn giản, tốn công hơn mà dự án không cần mức kiểm soát đó. Không trộn JPA và MyBatis trong cùng dự án.

## 1. Quy ước

| Chủ đề | Quy ước |
|--------|---------|
| Tên bảng | `snake_case`, số nhiều: `tasks`, `notification_channels` |
| Tên cột | `snake_case`: `due_at`, `user_id` |
| Khóa chính | `id UUID`, dùng UUID v7 (sắp xếp được theo thời gian): `DEFAULT uuidv7()` trên PG 18, hoặc sinh ở ứng dụng |
| Thời điểm | `timestamptz`, luôn lưu UTC; tên cột kết thúc bằng `_at` |
| Ngày / giờ thuần | `date` (`report_date`), `time` (`work_start_time`), hiểu theo múi giờ người dùng |
| Audit | Bảng nghiệp vụ có `created_at`, `updated_at` (`NOT NULL DEFAULT now()`) |
| Enum | `varchar` + `CHECK` constraint (không dùng PostgreSQL ENUM vì khó migrate); JPA `@Enumerated(EnumType.STRING)` |
| Soft delete | Chỉ bảng `tasks` (`deleted_at`); các bảng khác xóa cứng |
| Optimistic lock | Cột `version bigint` cho bảng có thể bị sửa đồng thời (`tasks`) |
| Khóa ngoại | Luôn có index; dữ liệu của người dùng `ON DELETE CASCADE` từ `users` để hỗ trợ xóa tài khoản |
| Chuỗi | `varchar(n)` khi có giới hạn nghiệp vụ, `text` cho nội dung dài |
| Đặt tên ràng buộc | `pk_<bảng>`, `fk_<bảng>_<cột>`, `uk_<bảng>_<cột>`, `ck_<bảng>_<ý nghĩa>`, `idx_<bảng>_<cột>` |
| Dữ liệu nhạy cảm | Không lưu token dạng rõ: refresh token lưu hash, OAuth token mã hóa AES-256-GCM |

## 2. Sơ đồ quan hệ (ERD)

### 2.1 Phase 1 — MVP

```mermaid
erDiagram
    users ||--|| user_settings : "có"
    users ||--o{ refresh_tokens : "có"
    users ||--o{ tasks : "sở hữu"
    tasks ||--o{ reminders : "có"
    users ||--o{ reminders : "nhận"
    users ||--o{ notification_channels : "liên kết"
    users ||--o{ telegram_link_codes : "tạo"
    users ||--o{ notification_logs : "nhận"

    users {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar timezone
        varchar locale
    }
    tasks {
        uuid id PK
        uuid user_id FK
        varchar title
        varchar status
        varchar priority
        timestamptz due_at
        timestamptz completed_at
        timestamptz deleted_at
    }
    reminders {
        uuid id PK
        uuid task_id FK
        uuid user_id FK
        varchar type
        timestamptz remind_at
        varchar status
        timestamptz next_attempt_at
    }
    notification_channels {
        uuid id PK
        uuid user_id FK
        varchar type
        varchar target
        boolean enabled
    }
```

### 2.2 Phase 2 – 4

```mermaid
erDiagram
    users ||--o{ tags : "sở hữu"
    tasks ||--o{ task_tags : "gắn"
    tags ||--o{ task_tags : "gắn"
    users ||--o{ ai_plans : "có"
    ai_plans ||--o{ ai_plan_items : "gồm"
    tasks |o--o{ ai_plan_items : "được xếp"
    users ||--o{ daily_reports : "có"
    users ||--o{ ai_usage_logs : "phát sinh"
    users ||--o{ integration_accounts : "kết nối"
    integration_accounts ||--o{ calendars : "có"
    calendars ||--o{ calendar_events : "chứa"
    integration_accounts ||--o{ sync_states : "theo dõi"
    tasks ||--o{ task_external_links : "liên kết"
    users ||--o{ productivity_reports : "có"
    users ||--o{ devices : "đăng ký"
```

## 3. Chi tiết bảng — Phase 1

### `users`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `id` | uuid | PK | |
| `email` | varchar(255) | NOT NULL, unique theo `lower(email)` | Lưu dạng chữ thường |
| `password_hash` | varchar(100) | NOT NULL | BCrypt. Sẽ cho phép NULL khi có đăng nhập Microsoft/Google (Phase 3) |
| `full_name` | varchar(100) | NOT NULL | |
| `timezone` | varchar(50) | NOT NULL, DEFAULT `'Asia/Ho_Chi_Minh'` | Tên múi giờ IANA |
| `locale` | varchar(10) | NOT NULL, DEFAULT `'vi'` | `vi`, `en` |
| `role` | varchar(20) | NOT NULL, DEFAULT `'USER'`, CHECK | `USER`, `ADMIN` |
| `status` | varchar(20) | NOT NULL, DEFAULT `'ACTIVE'`, CHECK | `ACTIVE`, `LOCKED` |
| `last_login_at` | timestamptz | NULL | |
| `created_at`, `updated_at` | timestamptz | NOT NULL | |

### `user_settings` (1–1 với `users`)
| Cột | Kiểu | Ràng buộc | Mô tả | Phase |
|-----|------|-----------|-------|-------|
| `user_id` | uuid | PK, FK → `users` | | 1 |
| `work_start_time` | time | NOT NULL, DEFAULT `'08:30'` | Giờ bắt đầu làm việc | 1 |
| `work_end_time` | time | NOT NULL, DEFAULT `'17:30'` | | 1 |
| `work_days` | smallint[] | NOT NULL, DEFAULT `'{1,2,3,4,5}'` | Thứ trong tuần theo ISO (1 = Thứ Hai) | 1 |
| `default_reminder_minutes` | integer | NULL, CHECK > 0 | NULL = không tự tạo reminder | 1 |
| `quiet_hours_start` | time | NULL | | 1 |
| `quiet_hours_end` | time | NULL | | 1 |
| `ai_enabled` | boolean | NOT NULL, DEFAULT false | Đồng ý dùng AI (opt-in) | 2 |
| `ai_consented_at` | timestamptz | NULL | | 2 |
| `daily_plan_time` | time | NULL | Giờ gửi kế hoạch buổi sáng | 2 |
| `daily_report_time` | time | NULL | Giờ tạo báo cáo cuối ngày | 2 |
| `default_calendar_id` | uuid | NULL, FK → `calendars` ON DELETE SET NULL | Lịch mặc định để đẩy task lên (FR-CAL-04) | 3 |
| `updated_at` | timestamptz | NOT NULL | | 1 |

### `refresh_tokens`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `id` | uuid | PK | |
| `user_id` | uuid | NOT NULL, FK → `users` | |
| `token_hash` | varchar(64) | NOT NULL, UNIQUE | SHA-256 dạng hex (dùng varchar để khớp kiểu String của Hibernate khi `ddl-auto=validate`) |
| `family_id` | uuid | NOT NULL | Các token sinh ra từ một lần đăng nhập |
| `expires_at` | timestamptz | NOT NULL | |
| `revoked_at` | timestamptz | NULL | |
| `replaced_by_id` | uuid | NULL | Token mới thay thế khi xoay vòng |
| `user_agent` | varchar(255) | NULL | |
| `ip_address` | varchar(45) | NULL | IPv4/IPv6 |
| `created_at` | timestamptz | NOT NULL | |

Index: `idx_refresh_tokens_user_id`, `idx_refresh_tokens_family_id`.

### `tasks`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `id` | uuid | PK | |
| `user_id` | uuid | NOT NULL, FK → `users` | |
| `title` | varchar(200) | NOT NULL | |
| `description` | text | NULL | Tối đa 5000 ký tự (kiểm tra ở ứng dụng) |
| `status` | varchar(20) | NOT NULL, DEFAULT `'TODO'`, CHECK | `TODO`, `IN_PROGRESS`, `DONE`, `CANCELLED` |
| `priority` | varchar(10) | NOT NULL, DEFAULT `'MEDIUM'`, CHECK | `LOW`, `MEDIUM`, `HIGH`, `URGENT` |
| `due_at` | timestamptz | NULL | Hạn chót |
| `start_at` | timestamptz | NULL | Giờ dự kiến bắt đầu (AI Planning, Smart Scheduling) |
| `estimated_minutes` | integer | NULL, CHECK > 0 | |
| `started_at` | timestamptz | NULL | Lần đầu chuyển `IN_PROGRESS` (phục vụ FR-ANL-04) |
| `completed_at` | timestamptz | NULL | |
| `source` | varchar(20) | NOT NULL, DEFAULT `'WEB'`, CHECK | `WEB`, `MOBILE`, `TELEGRAM`, `AI`, `OUTLOOK`, `VOICE` |
| `version` | bigint | NOT NULL, DEFAULT 0 | Optimistic locking |
| `deleted_at` | timestamptz | NULL | Soft delete |
| `created_at`, `updated_at` | timestamptz | NOT NULL | |

Ràng buộc:
- `ck_tasks_completed_at`: `(status = 'DONE') = (completed_at IS NOT NULL)`

Index:
- `idx_tasks_user_id` ON `(user_id)`: index cho khóa ngoại (xóa tài khoản)
- `idx_tasks_user_status_due` ON `(user_id, status, due_at)` WHERE `deleted_at IS NULL`: danh sách, dashboard
- `idx_tasks_user_completed_at` ON `(user_id, completed_at)` WHERE `completed_at IS NOT NULL`: thống kê
- Tìm kiếm: MVP dùng `ILIKE` trên `title` (dữ liệu mỗi người dùng nhỏ). Khi cần nhanh hơn hoặc tìm tiếng Việt không dấu: thêm extension `pg_trgm` + `unaccent` và GIN index.

### `reminders`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `id` | uuid | PK | |
| `task_id` | uuid | NOT NULL, FK → `tasks` ON DELETE CASCADE | |
| `user_id` | uuid | NOT NULL, FK → `users` | Lưu thêm để truy vấn và kiểm tra quyền nhanh |
| `type` | varchar(20) | NOT NULL, CHECK | `ABSOLUTE`, `BEFORE_DUE` |
| `offset_minutes` | integer | NULL, CHECK > 0 | Bắt buộc khi `type = 'BEFORE_DUE'` |
| `remind_at` | timestamptz | NOT NULL | Thời điểm nhắc đã tính (UTC) |
| `channel` | varchar(20) | NOT NULL, DEFAULT `'TELEGRAM'` | Dự phòng cho việc chọn kênh theo từng lời nhắc; **hiện chưa dùng**: lời nhắc được gửi tới mọi kênh đang bật của người dùng |
| `status` | varchar(20) | NOT NULL, DEFAULT `'PENDING'`, CHECK | `PENDING`, `PROCESSING`, `SENT`, `FAILED`, `CANCELLED` |
| `next_attempt_at` | timestamptz | NOT NULL | Lần gửi kế tiếp; ban đầu = `remind_at` (hoặc cuối giờ yên lặng), sau lỗi = lịch thử lại |
| `attempt_count` | integer | NOT NULL, DEFAULT 0 | Số lần gửi lỗi (hoãn vì giờ yên lặng không tính) |
| `locked_until` | timestamptz | NULL | Hạn giữ khi đang `PROCESSING` |
| `sent_at` | timestamptz | NULL | |
| `last_error` | varchar(500) | NULL | Lỗi gần nhất; `NO_CHANNEL` = người dùng chưa có kênh nhận nào |
| `created_at`, `updated_at` | timestamptz | NOT NULL | |

Ràng buộc:
- `ck_reminders_offset`: `type <> 'BEFORE_DUE' OR offset_minutes IS NOT NULL`

Index:
- `idx_reminders_pending_next_attempt` ON `(next_attempt_at)` WHERE `status = 'PENDING'`: dùng cho job quét
- `idx_reminders_processing_locked` ON `(locked_until)` WHERE `status = 'PROCESSING'`
- `idx_reminders_task_id` ON `(task_id)`

Snooze tạo một reminder `ABSOLUTE` mới (`remind_at = now() + N phút`), giữ nguyên lịch sử reminder cũ.

### `notification_channels`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `id` | uuid | PK | |
| `user_id` | uuid | NOT NULL, FK → `users` | |
| `type` | varchar(20) | NOT NULL, CHECK | `TELEGRAM` (Phase 1), `EMAIL` (Phase 2). Push notification (Phase 5) dùng bảng `devices` vì một người có thể có nhiều thiết bị |
| `target` | varchar(255) | NOT NULL | Telegram `chat_id` hoặc địa chỉ email |
| `display_name` | varchar(100) | NULL | Ví dụ `@username` của Telegram |
| `enabled` | boolean | NOT NULL, DEFAULT true | |
| `verified_at` | timestamptz | NOT NULL | |
| `created_at`, `updated_at` | timestamptz | NOT NULL | |

Unique:
- `uk_notification_channels_type_target` ON `(type, target)`: mỗi chat Telegram chỉ gắn với một tài khoản
- `uk_notification_channels_user_telegram` ON `(user_id)` WHERE `type = 'TELEGRAM'`: mỗi tài khoản một Telegram

### `telegram_link_codes`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `code` | varchar(64) | PK | Chuỗi ngẫu nhiên an toàn, chỉ gồm ký tự `A-Za-z0-9_-` (yêu cầu của Telegram deep link) |
| `user_id` | uuid | NOT NULL, FK → `users` | |
| `expires_at` | timestamptz | NOT NULL | `now() + 10 phút` |
| `used_at` | timestamptz | NULL | |
| `created_at` | timestamptz | NOT NULL | |

### `notification_logs`
| Cột | Kiểu | Ràng buộc | Mô tả |
|-----|------|-----------|-------|
| `id` | uuid | PK | |
| `user_id` | uuid | NOT NULL, FK → `users` | |
| `channel` | varchar(20) | NOT NULL | |
| `event_type` | varchar(50) | NOT NULL | `TASK_REMINDER`, `DAILY_PLAN`, `DAILY_REPORT`, ... |
| `reference_id` | uuid | NULL | ID reminder / báo cáo liên quan |
| `status` | varchar(20) | NOT NULL, CHECK | `SENT`, `FAILED` |
| `provider_message_id` | varchar(100) | NULL | Ví dụ `message_id` của Telegram, dùng để sửa tin nhắn |
| `error_message` | varchar(500) | NULL | |
| `created_at` | timestamptz | NOT NULL | |

Index: `idx_notification_logs_user_created` ON `(user_id, created_at DESC)`.

## 4. Chi tiết bảng — Phase 2 đến 4 (dự kiến)

Phần này sẽ chi tiết hóa khi bắt đầu phase tương ứng.

| Bảng | Cột chính | Phase |
|------|-----------|-------|
| `tags` | `id`, `user_id`, `name` varchar(50), `color` char(7); unique `(user_id, lower(name))` | 2 |
| `task_tags` | `task_id`, `tag_id`; PK `(task_id, tag_id)` | 2 |
| `ai_plans` | `id`, `user_id`, `plan_date` date, `status` (`DRAFT`/`APPLIED`/`DISCARDED`), `summary` text, `model`, `prompt_version`, `created_at`, `applied_at` | 2 |
| `ai_plan_items` | `id`, `plan_id`, `task_id` (NULL nếu là khối nghỉ/việc mới), `position`, `suggested_start_at`, `suggested_end_at`, `reason` varchar(500) | 2 |
| `daily_reports` | `id`, `user_id`, `report_date` date, `content_md` text, `stats` jsonb, `status` (`DRAFT`/`FINAL`), `sent_at`; unique `(user_id, report_date)` | 2 |
| `ai_usage_logs` | `id`, `user_id`, `feature` (`PLAN`/`REPORT`/`PARSE_TASK`/`VOICE`/`ANALYSIS`), `model`, `input_tokens`, `output_tokens`, `latency_ms`, `status`, `created_at`; index `(user_id, created_at)` để kiểm tra quota | 2 |
| `daily_task_stats` | `user_id`, `stat_date`, `created_count`, `completed_count`, `completed_on_time_count`, `overdue_count`; PK `(user_id, stat_date)`. Chỉ tạo khi truy vấn trực tiếp từ `tasks` bị chậm | 2 |
| `shedlock` | Bảng chuẩn của ShedLock cho cron job (tạo báo cáo, dọn dữ liệu) | 2 |
| `integration_accounts` | `id`, `user_id`, `provider` (`GOOGLE`/`MICROSOFT`), `external_account_id`, `email`, `access_token_enc` bytea, `refresh_token_enc` bytea, `key_id`, `token_expires_at`, `scopes`, `status` (`ACTIVE`/`REVOKED`/`ERROR`); unique `(user_id, provider, external_account_id)`. Một người dùng có thể kết nối nhiều tài khoản, mỗi tài khoản một dòng | 3 |
| `calendars` | `id`, `integration_account_id`, `external_id`, `name`, `color`, `is_primary`, `can_write`, `sync_enabled` (người dùng chọn lịch nào được đồng bộ, FR-CAL-02); unique `(integration_account_id, external_id)` | 3 |
| `calendar_events` | `id`, `calendar_id`, `external_id`, `title`, `start_at`, `end_at`, `is_all_day`, `show_as` (`BUSY`/`FREE`/`TENTATIVE`/`OOF`), `synced_at`; unique `(calendar_id, external_id)`; index `(calendar_id, start_at)` | 3 |
| `sync_states` | `integration_account_id`, `resource` (ví dụ `calendar:{id}`, `mail:flagged`), `delta_token` text, `last_synced_at`; PK `(integration_account_id, resource)` | 3 |
| `task_external_links` | `id`, `task_id`, `provider` (`GOOGLE`/`MICROSOFT`), `external_type` (`EVENT`/`EMAIL`), `external_id`, `web_link`; unique `(provider, external_type, external_id)` | 3 |
| `productivity_reports` | `id`, `user_id`, `period_start`, `period_end`, `content_md`, `metrics` jsonb, `created_at` | 4 |
| `devices` | `id`, `user_id`, `platform` (`IOS`/`ANDROID`), `push_token` (unique), `app_version`, `last_seen_at`, `created_at`. Kênh `PUSH` gửi tới mọi thiết bị của người dùng | 5 |

Voice (Phase 4): **không lưu file ghi âm**; transcript chỉ dùng trong lúc xử lý, chỉ ghi log ở mức thống kê (`ai_usage_logs`).

## 5. Migration (Flyway)

- Vị trí: `backend/src/main/resources/db/migration`
- Tên file: `V<yyyyMMddHHmm>__<mo_ta>.sql`, ví dụ `V202612011000__create_users.sql`. Dùng timestamp để tránh trùng số version khi nhiều nhánh cùng tạo migration.
- **Không sửa** migration đã chạy trên môi trường dùng chung (staging, production); muốn đổi thì tạo migration mới.
- Mỗi migration làm một việc, có thể chạy lại trên DB trống từ đầu.
- Hibernate: `spring.jpa.hibernate.ddl-auto=validate` (không bao giờ dùng `update` hay `create`).
- Dữ liệu mẫu cho local: thư mục riêng `db/seed`, chỉ thêm vào `spring.flyway.locations` ở profile `local`.
- Thay đổi lớn trên bảng có dữ liệu (đổi tên, xóa cột): làm theo kiểu expand → migrate → contract qua nhiều lần release.

Migration dự kiến cho Phase 1:

| Thứ tự | File | Nội dung |
|--------|------|----------|
| 1 | `V..__create_users.sql` | `users`, `user_settings` |
| 2 | `V..__create_refresh_tokens.sql` | `refresh_tokens` |
| 3 | `V..__create_tasks.sql` | `tasks` + index |
| 4 | `V..__create_reminders.sql` | `reminders` + index |
| 5 | `V..__create_notification_tables.sql` | `notification_channels`, `telegram_link_codes`, `notification_logs` |

## 6. Truy vấn quan trọng

**Nhận reminder đến hạn** (job chạy mỗi 15 giây, an toàn khi chạy nhiều instance):

Thời điểm hiện tại được truyền từ `Clock` của ứng dụng (tham số `:now`) thay vì `now()` để test được. `attempt_count` chỉ tăng khi gửi lỗi (`ReminderDispatcher`).

```sql
UPDATE reminders r
SET status          = 'PROCESSING',
    locked_until    = now() + interval '5 minutes',
    updated_at      = now()
WHERE r.id IN (
    SELECT id
    FROM reminders
    WHERE status = 'PENDING'
      AND next_attempt_at <= now()
    ORDER BY next_attempt_at
    LIMIT 100
    FOR UPDATE SKIP LOCKED
)
RETURNING r.*;
```

**Khôi phục reminder bị kẹt** (server chết khi đang gửi):

```sql
UPDATE reminders
SET status = 'PENDING', locked_until = NULL, updated_at = now()
WHERE status = 'PROCESSING'
  AND locked_until < now();
```

**Thống kê Dashboard** (`:dayStart`, `:dayEnd` là đầu và cuối ngày hôm nay theo múi giờ người dùng, đổi sang UTC):

```sql
SELECT
    count(*) FILTER (WHERE status = 'TODO')                                   AS todo,
    count(*) FILTER (WHERE status = 'IN_PROGRESS')                            AS in_progress,
    count(*) FILTER (WHERE status IN ('TODO', 'IN_PROGRESS') AND due_at < now()) AS overdue,
    count(*) FILTER (WHERE status IN ('TODO', 'IN_PROGRESS')
                       AND due_at >= :dayStart AND due_at < :dayEnd)          AS due_today,
    count(*) FILTER (WHERE status = 'DONE'
                       AND completed_at >= now() - interval '7 days')         AS completed_last_7_days
FROM tasks
WHERE user_id = :userId
  AND deleted_at IS NULL;
```

## 7. Backup & lưu trữ

| Hạng mục | Chính sách |
|----------|------------|
| Backup | `pg_dump` hằng ngày, giữ 7 bản theo ngày + 4 bản theo tuần, lưu ra ngoài server (object storage) |
| Kiểm tra khôi phục | Thử restore vào môi trường tạm mỗi tháng |
| `notification_logs` | Xóa bản ghi cũ hơn 90 ngày |
| `ai_usage_logs` | Giữ 180 ngày |
| `refresh_tokens` | Xóa token hết hạn hoặc đã thu hồi quá 7 ngày |
| `telegram_link_codes` | Xóa code hết hạn quá 1 ngày |
| `tasks` đã soft delete | Xóa cứng sau 30 ngày |
| Xóa tài khoản | Xóa `users` → toàn bộ dữ liệu liên quan bị xóa theo (`ON DELETE CASCADE`) |

Các tác vụ dọn dẹp chạy bằng job hằng đêm.
