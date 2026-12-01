# API Specification

> **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01
> Tài liệu này mô tả thiết kế API. Nguồn chính xác cuối cùng là OpenAPI spec do backend sinh ra (`/v3/api-docs`).
> Liên quan: [PRD](PRD.md) · [Database](Database.md) · [Coding Standards](CodingStandards.md#5-api)

---

## 1. Quy ước chung

| Chủ đề | Quy ước |
|--------|---------|
| Base URL | `/api/v1` |
| Định dạng | JSON UTF-8; tên trường `camelCase`; giá trị enum `UPPER_SNAKE_CASE` |
| Thời điểm | ISO 8601, server trả về UTC: `2026-12-01T08:00:00Z`; client gửi kèm offset |
| Ngày thuần | `YYYY-MM-DD`, hiểu theo múi giờ của người dùng |
| ID | UUID |
| Xác thực | `Authorization: Bearer <accessToken>`; không cần với `/auth/register`, `/auth/login`, `/auth/refresh` và `/webhooks/*` |
| Cập nhật | `PUT` gửi đầy đủ các trường sửa được; thao tác riêng lẻ dùng `PATCH` trên sub-resource (ví dụ `/tasks/{id}/status`) |
| Xung đột | Tài nguyên có `version`: client gửi lại `version` khi cập nhật; nếu lệch thì trả `409 VERSION_CONFLICT` |
| Ngôn ngữ thông báo lỗi | Theo header `Accept-Language` (`vi`, `en`), mặc định `vi` |
| Tài liệu | OpenAPI: `/v3/api-docs`; Swagger UI: `/swagger-ui.html` (chỉ local/staging) |
| Versioning | Theo URL (`/v1`). Thay đổi phá vỡ tương thích → `/v2` |

### Phân trang

Request: `?page=0&size=20&sort=dueAt,asc` (`size` tối đa 100, `page` bắt đầu từ 0).

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalItems": 135,
  "totalPages": 7
}
```

### Lỗi — RFC 9457 Problem Details

Content-Type: `application/problem+json`. (RFC 9457 thay thế RFC 7807 từ năm 2023, định dạng tương thích.)

```json
{
  "type": "/problems/validation-error",
  "title": "Dữ liệu không hợp lệ",
  "status": 400,
  "detail": "Có 2 trường không hợp lệ.",
  "instance": "/api/v1/tasks",
  "code": "VALIDATION_ERROR",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "errors": [
    { "field": "title", "message": "Không được để trống" },
    { "field": "dueAt", "message": "Phải là thời điểm trong tương lai" }
  ]
}
```

`code` là mã lỗi ổn định để client xử lý; `title`/`detail` dùng để hiển thị và được dịch theo ngôn ngữ.

| HTTP | `code` | Khi nào |
|------|--------|---------|
| 400 | `VALIDATION_ERROR` | Dữ liệu đầu vào sai |
| 401 | `UNAUTHORIZED` | Thiếu token hoặc token không hợp lệ |
| 401 | `TOKEN_EXPIRED` | Access token hết hạn → client gọi refresh |
| 400 | `INCORRECT_PASSWORD` | Sai mật khẩu hiện tại khi đổi mật khẩu / xóa tài khoản |
| 401 | `INVALID_CREDENTIALS` | Sai email/mật khẩu (không phân biệt email không tồn tại hay sai mật khẩu) |
| 403 | `FORBIDDEN` | Không đủ quyền (ví dụ API quản trị) |
| 403 | `ACCOUNT_LOCKED` | Tài khoản bị khóa (chỉ báo khi mật khẩu đúng) |
| 403 | `AI_DISABLED` | Người dùng chưa đồng ý dùng AI |
| 404 | `NOT_FOUND` | Không tồn tại hoặc không thuộc về người dùng |
| 409 | `EMAIL_ALREADY_EXISTS` | Email đã đăng ký |
| 409 | `VERSION_CONFLICT` | Dữ liệu đã bị sửa ở nơi khác |
| 409 | `INVALID_STATUS_TRANSITION` | Chuyển trạng thái không hợp lệ |
| 409 | `REMINDER_LIMIT_EXCEEDED` | Task đã có 5 reminder đang chờ |
| 409 | `REMINDER_NOT_PENDING` | Xóa reminder đã gửi, đã hủy hoặc đang gửi |
| 409 | `TASK_CLOSED` | Thêm reminder cho task đã xong hoặc đã hủy |
| 409 | `TELEGRAM_ALREADY_LINKED` | Chat Telegram đã gắn với tài khoản khác |
| 429 | `RATE_LIMITED` | Quá số request cho phép; có header `Retry-After` |
| 429 | `AI_QUOTA_EXCEEDED` | Hết quota AI trong ngày |
| 500 | `INTERNAL_ERROR` | Lỗi không mong đợi (không trả stack trace) |
| 503 | `AI_UNAVAILABLE` | Nhà cung cấp AI lỗi hoặc quá thời gian chờ |

## 2. Danh sách endpoint

| Phase | Method | Path | Mô tả |
|-------|--------|------|-------|
| 1 | POST | `/auth/register` | Đăng ký |
| 1 | POST | `/auth/login` | Đăng nhập |
| 1 | POST | `/auth/refresh` | Làm mới token |
| 1 | POST | `/auth/logout` | Đăng xuất |
| 1 | GET | `/users/me` | Lấy hồ sơ |
| 1 | PUT | `/users/me` | Cập nhật hồ sơ |
| 1 | PUT | `/users/me/password` | Đổi mật khẩu |
| 1 | GET / PUT | `/users/me/settings` | Lấy / cập nhật cài đặt |
| 1 | DELETE | `/users/me` | Xóa tài khoản |
| 1 | GET | `/tasks` | Danh sách task (lọc, tìm, phân trang) |
| 1 | POST | `/tasks` | Tạo task |
| 1 | GET | `/tasks/{id}` | Chi tiết task |
| 1 | PUT | `/tasks/{id}` | Cập nhật task |
| 1 | PATCH | `/tasks/{id}/status` | Đổi trạng thái |
| 1 | DELETE | `/tasks/{id}` | Xóa task |
| 1 | GET | `/tasks/{id}/reminders` | Danh sách reminder của task |
| 1 | POST | `/tasks/{id}/reminders` | Thêm reminder |
| 1 | DELETE | `/tasks/{id}/reminders/{reminderId}` | Xóa reminder |
| 1 | GET | `/dashboard/summary` | Số liệu tổng quan |
| 1 | GET | `/dashboard/today` | Task hôm nay + quá hạn |
| 1 | GET | `/dashboard/upcoming` | Task 7 ngày tới |
| 1 | POST | `/integrations/telegram/link` | Tạo deep link liên kết |
| 1 | GET | `/integrations/telegram` | Trạng thái liên kết |
| 1 | PATCH | `/integrations/telegram` | Bật/tắt thông báo |
| 1 | DELETE | `/integrations/telegram` | Hủy liên kết |
| 1 | POST | `/webhooks/telegram` | Nhận update từ Telegram |
| 2 | GET / POST / PUT / DELETE | `/tags`, `/tags/{id}` | Quản lý tag |
| 2 | POST | `/ai/plans` | Tạo kế hoạch ngày |
| 2 | GET | `/ai/plans?date=` · `/ai/plans/{id}` | Xem kế hoạch |
| 2 | POST | `/ai/plans/{id}/apply` · `/ai/plans/{id}/discard` | Áp dụng / bỏ kế hoạch |
| 2 | POST | `/ai/task-drafts` | Trích xuất task từ câu tự nhiên |
| 2 | GET | `/ai/usage` | Quota AI đã dùng |
| 2 | GET | `/reports/daily?from=&to=` | Danh sách báo cáo |
| 2 | GET / PUT | `/reports/daily/{date}` | Xem / sửa báo cáo |
| 2 | POST | `/reports/daily/{date}/generate` | Tạo (lại) báo cáo |
| 2 | POST | `/reports/daily/{date}/send` | Gửi báo cáo qua kênh |
| 2 | GET | `/analytics/overview` · `/analytics/completion-trend` · `/analytics/distribution` | Thống kê |
| 3 | GET | `/integrations` | Danh sách kết nối (Telegram, các tài khoản Google/Microsoft) |
| 3 | POST | `/integrations/{provider}/authorize` | Lấy URL đăng nhập OAuth (`provider`: `google`, `microsoft`) |
| 3 | GET | `/integrations/{provider}/callback` | Callback OAuth |
| 3 | DELETE | `/integrations/accounts/{accountId}` | Ngắt kết nối một tài khoản |
| 3 | POST | `/integrations/accounts/{accountId}/sync` | Đồng bộ thủ công |
| 3 | GET | `/calendars` | Danh sách lịch con của mọi tài khoản đã kết nối |
| 3 | PATCH | `/calendars/{id}` | Bật/tắt đồng bộ lịch (`syncEnabled`) |
| 3 | GET | `/calendar/events?from=&to=` | Sự kiện từ mọi lịch đang đồng bộ |
| 3 | POST / DELETE | `/tasks/{id}/calendar-event` | Đẩy / gỡ task trên lịch |
| 3 | PUT | `/integrations/outlook-mail` | Bật/tắt tạo task từ email gắn cờ |
| 3 | POST | `/webhooks/microsoft-graph` · `/webhooks/google-calendar` | Nhận thông báo thay đổi từ dịch vụ ngoài |
| 4 | POST | `/voice/commands` | Gửi âm thanh, nhận lệnh |
| 4 | GET / POST | `/analytics/productivity-reports` | Báo cáo năng suất tuần |
| 4 | POST | `/scheduling/proposals` · `/scheduling/proposals/{id}/apply` | Smart Scheduling |
| 5 | POST / DELETE | `/devices`, `/devices/{id}` | Đăng ký push token mobile |

## 3. Chi tiết — Phase 1

### 3.1 Auth

Web nhận refresh token trong cookie `refresh_token` (`HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`). Mobile gửi header `X-Client-Type: mobile` và nhận/gửi `refreshToken` trong body.

#### `POST /auth/register`
```json
// Request
{
  "email": "user@example.com",
  "password": "Secret123",
  "fullName": "Nguyễn Văn A",
  "timezone": "Asia/Ho_Chi_Minh"
}
```
```json
// 201 Created (+ Set-Cookie: refresh_token=...)
{
  "accessToken": "eyJhbGciOi...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": "0193a1b2-...",
    "email": "user@example.com",
    "fullName": "Nguyễn Văn A",
    "timezone": "Asia/Ho_Chi_Minh",
    "locale": "vi",
    "createdAt": "2026-12-01T08:00:00Z"
  }
}
```
Lỗi: `400 VALIDATION_ERROR`, `409 EMAIL_ALREADY_EXISTS`, `429 RATE_LIMITED`.

Giới hạn: tối đa 10 lần đăng ký/giờ theo IP (`429 RATE_LIMITED` kèm `Retry-After`).

#### `POST /auth/login`
Request `{ "email", "password" }` → `200` cùng cấu trúc như đăng ký. Lỗi: `401 INVALID_CREDENTIALS`, `403 ACCOUNT_LOCKED`, `429 RATE_LIMITED` (sau 5 lần sai trong 1 phút theo IP + email, kèm header `Retry-After` tính bằng giây).

#### `POST /auth/refresh`
Web: không cần body (đọc cookie). Mobile: `{ "refreshToken": "..." }`. Trả `200` với access token mới và refresh token mới. Lỗi: `401 UNAUTHORIZED`.

Quy tắc xoay vòng refresh token:
- Mỗi lần refresh, token cũ bị thay bằng token mới trong cùng phiên.
- **Khoảng chồng lấn 30 giây:** token vừa bị thay vẫn đổi được token mới. Khoảng này dành cho hai tab refresh cùng lúc, hoặc tải lại trang khi response refresh chưa về nên trình duyệt chưa nhận cookie mới.
- Dùng lại token cũ **sau** 30 giây bị coi là token bị đánh cắp → thu hồi toàn bộ phiên đó.
- Phiên đã đăng xuất không thể khôi phục bằng token cũ, kể cả trong 30 giây.

Access token (JWT HS256, 15 phút) có các claim: `sub` (userId), `role`, `sid` (id phiên đăng nhập), `iss`, `iat`, `exp`.

#### `POST /auth/logout`
Thu hồi refresh token hiện tại, xóa cookie → `204`.

### 3.2 Users

| Endpoint | Request | Response |
|----------|---------|----------|
| `GET /users/me` | — | `200 UserResponse` |
| `PUT /users/me` | `{ "fullName", "timezone", "locale" }` | `200 UserResponse` |
| `PUT /users/me/password` | `{ "currentPassword", "newPassword" }` | `204`; thu hồi refresh token của các phiên khác |
| `GET /users/me/settings` | — | `200 UserSettingsResponse` |
| `PUT /users/me/settings` | `UserSettingsRequest` | `200 UserSettingsResponse` |
| `DELETE /users/me` | `{ "password" }` | `204`; xóa tài khoản và toàn bộ dữ liệu |

```json
// UserSettingsResponse (Phase 1)
{
  "workStartTime": "08:30",
  "workEndTime": "17:30",
  "workDays": [1, 2, 3, 4, 5],
  "defaultReminderMinutes": 30,
  "quietHoursStart": "22:00",
  "quietHoursEnd": "07:00"
}
```

### 3.3 Tasks

#### `GET /tasks`

| Query | Ví dụ | Mô tả |
|-------|-------|-------|
| `status` | `TODO,IN_PROGRESS` | Nhiều giá trị, phân tách bằng dấu phẩy |
| `priority` | `HIGH,URGENT` | |
| `dueFrom`, `dueTo` | `2026-12-01T00:00:00+07:00` | Khoảng hạn: `dueFrom` tính cả mốc, `dueTo` không tính mốc |
| `overdue` | `true` | Chỉ task còn mở (TODO, IN_PROGRESS) và đã quá hạn |
| `q` | `báo cáo` | Tìm trong tiêu đề, không phân biệt hoa thường; ký tự `%`, `_` được hiểu đúng nghĩa đen |
| `page`, `size` | `page=0&size=20` | `size` từ 1 đến 100 |
| `sort` | `priority,desc` | Trường: `dueAt`, `priority`, `createdAt`, `updatedAt`; chiều: `asc`, `desc` |

Mặc định: các task chưa xóa, sắp xếp `dueAt,asc`. Task không có hạn luôn xếp cuối (kể cả khi `desc`). `priority` sắp xếp theo mức độ thật (`URGENT` > `HIGH` > `MEDIUM` > `LOW`), không theo chữ cái. Tham số sai (sort lạ, status lạ, `size` > 100) → `400 VALIDATION_ERROR`.

Mỗi phần tử trong `items` là `TaskSummaryResponse`: như `TaskResponse` nhưng không có `description`, `startAt`, `startedAt`, `source`.

#### `POST /tasks`
```json
// Request
{
  "title": "Gửi báo cáo tuần",
  "description": "Tổng hợp tiến độ dự án X",
  "priority": "HIGH",
  "dueAt": "2026-12-04T15:00:00+07:00",
  "estimatedMinutes": 45,
  "reminders": [
    { "type": "BEFORE_DUE", "offsetMinutes": 30 },
    { "type": "ABSOLUTE", "remindAt": "2026-12-04T09:00:00+07:00" }
  ]
}
```
```json
// 201 Created, Location: /api/v1/tasks/{id}
{
  "id": "0193a1c4-...",
  "title": "Gửi báo cáo tuần",
  "description": "Tổng hợp tiến độ dự án X",
  "status": "TODO",
  "priority": "HIGH",
  "dueAt": "2026-12-04T08:00:00Z",
  "startAt": null,
  "estimatedMinutes": 45,
  "startedAt": null,
  "completedAt": null,
  "overdue": false,
  "source": "WEB",
  "version": 0,
  "createdAt": "2026-12-01T08:00:00Z",
  "updatedAt": "2026-12-01T08:00:00Z"
}
```
`startedAt`: lần đầu chuyển sang `IN_PROGRESS`. `TaskResponse` **không** kèm danh sách lời nhắc (để module task không phụ thuộc module reminder); lấy bằng `GET /tasks/{id}/reminders`.

Trường `reminders` (FR-REM-01, 02):
- Bỏ trống hoặc `null`: task có `dueAt` và người dùng đã cài `defaultReminderMinutes` thì hệ thống tự tạo một reminder `BEFORE_DUE`. Nếu thời điểm đó đã qua (hạn quá gần) thì bỏ qua, không báo lỗi.
- `[]`: không tạo reminder nào.
- Có phần tử: tạo đúng các reminder đó, cùng transaction với task. Một reminder không hợp lệ thì **task cũng không được tạo**; lỗi trả về theo đường dẫn trường, ví dụ `reminders[1].remindAt`.

Validation: `title` 1–200 ký tự (sau khi trim); `description` ≤ 5000; `estimatedMinutes` 1–1440; `priority` bỏ trống = `MEDIUM`; tối đa 5 reminder; quy tắc từng reminder như `POST /tasks/{id}/reminders`.

#### `GET /tasks/{id}`
Trả `200 TaskResponse`; trả `404` nếu không tồn tại, đã bị xóa hoặc thuộc người khác.

#### `PUT /tasks/{id}`
Request: `{ "title", "description", "priority", "dueAt", "estimatedMinutes", "version" }` → `200 TaskResponse`.
Khi `dueAt` thay đổi, các reminder `BEFORE_DUE` đang chờ được tính lại (`remindAt = dueAt mới − offsetMinutes`, tránh giờ yên lặng). Nếu `dueAt` bị bỏ (null) hoặc thời điểm mới đã qua, reminder đó bị hủy. Reminder `ABSOLUTE` giữ nguyên. Lỗi: `409 VERSION_CONFLICT`.

#### `PATCH /tasks/{id}/status`
Request: `{ "status": "DONE" }` → `200 TaskResponse`. Đổi sang chính trạng thái hiện tại thì không làm gì (vẫn `200`). Lần đầu chuyển sang `IN_PROGRESS` ghi `startedAt` (dùng cho thống kê thời gian thực tế).

##### Quy tắc chuyển trạng thái task

| Từ \ Sang | TODO | IN_PROGRESS | DONE | CANCELLED |
|-----------|:----:|:-----------:|:----:|:---------:|
| TODO | — | ✅ | ✅ | ✅ |
| IN_PROGRESS | ✅ | — | ✅ | ✅ |
| DONE | ✅ (mở lại) | ✅ | — | ❌ |
| CANCELLED | ✅ (khôi phục) | ❌ | ❌ | — |

- Sang `DONE`: ghi `completedAt`, hủy reminder chưa gửi.
- Rời `DONE`: xóa `completedAt`. Reminder đã hủy **không** được khôi phục; người dùng tự đặt lại nếu cần.
- Sang `CANCELLED`: hủy reminder chưa gửi.
- Chuyển không hợp lệ: `409 INVALID_STATUS_TRANSITION`.

#### `DELETE /tasks/{id}`
Soft delete, hủy reminder chưa gửi → `204`.

### 3.4 Reminders

#### `POST /tasks/{id}/reminders`
```json
// Nhắc trước hạn
{ "type": "BEFORE_DUE", "offsetMinutes": 30 }

// Nhắc vào thời điểm cụ thể
{ "type": "ABSOLUTE", "remindAt": "2026-12-04T09:00:00+07:00" }
```
`offsetMinutes` từ 1 đến 10080 (7 ngày). Thời điểm nhắc rơi vào giờ yên lặng thì vẫn lưu đúng `remindAt`, nhưng `scheduledAt` là cuối giờ yên lặng.

→ `201 ReminderResponse`. Lỗi:
- `400 VALIDATION_ERROR` (có `errors[].field`): thiếu `offsetMinutes`/`remindAt` theo `type`; thời điểm nhắc đã qua (`remindAt` hoặc `offsetMinutes`); dùng `BEFORE_DUE` khi task không có hạn (`type`).
- `409 REMINDER_LIMIT_EXCEEDED`: task đã có 5 reminder **đang chờ** (reminder đã gửi/đã hủy không tính).
- `409 TASK_CLOSED`: task đã xong hoặc đã hủy.

`GET /tasks/{id}/reminders` → `200 [ReminderResponse]`, mọi trạng thái, sắp theo `remindAt`.

`DELETE /tasks/{id}/reminders/{reminderId}` → `204`. Chỉ xóa được reminder `PENDING`; còn lại → `409 REMINDER_NOT_PENDING`. Reminder không thuộc task trong đường dẫn → `404`.

```json
// ReminderResponse
{
  "id": "0193a1d5-...",
  "taskId": "0193a1c4-...",
  "type": "ABSOLUTE",
  "offsetMinutes": null,
  "remindAt": "2026-12-03T16:00:00Z",     // thời điểm đã chọn (23:00 giờ VN)
  "scheduledAt": "2026-12-04T00:00:00Z",  // khi PENDING: lần gửi kế tiếp (ở đây: hết giờ yên lặng 07:00)
  "status": "PENDING",                    // PENDING | PROCESSING | SENT | FAILED | CANCELLED
  "attemptCount": 0,                      // số lần gửi lỗi; > 0 khi PENDING = đang chờ gửi lại
  "sentAt": null,
  "failureReason": null,                  // khi FAILED: NO_CHANNEL (chưa có kênh nhận) | DELIVERY_FAILED
  "createdAt": "2026-12-01T08:00:00Z"
}
```

Gửi lời nhắc: job nền, xem [Architecture §4.1](Architecture.md#41-reminder-engine-phase-1). Lời nhắc được gửi tới mọi kênh nhận đang bật của người dùng; chưa có kênh nào thì `FAILED` với `failureReason = NO_CHANNEL`.

### 3.5 Dashboard

#### `GET /dashboard/summary`
```json
{
  "counts": { "todo": 12, "inProgress": 3, "overdue": 2, "dueToday": 4 },
  "completedLast7Days": 18,
  "completedByDay": [
    { "date": "2026-11-25", "count": 2 },
    { "date": "2026-11-26", "count": 4 }
  ]
}
```
"Hôm nay" và các ngày trong `completedByDay` được tính theo múi giờ của người dùng (lấy từ hồ sơ; đổi múi giờ thì "hôm nay" đổi theo). `completedByDay` luôn đủ 7 phần tử, phần tử cuối là hôm nay. `overdue` và `dueToday` có thể trùng nhau (việc đến hạn sáng nay mà chưa xong).

`GET /dashboard/today` → `200 [TaskSummaryResponse]`: task còn mở có hạn trước hết ngày hôm nay, gồm cả quá hạn từ những ngày trước; hạn sớm nhất trước; tối đa 50.
`GET /dashboard/upcoming?days=7` → `200 [TaskSummaryResponse]`: task còn mở đến hạn trong `days` ngày tới, không gồm hôm nay; `days` từ 1 đến 30.

### 3.6 Telegram

#### `POST /integrations/telegram/link`
```json
// 201 Created
{
  "deepLink": "https://t.me/<bot_username>?start=Xk9fQ2...",
  "expiresAt": "2026-12-01T08:10:00Z"
}
```

#### `GET /integrations/telegram`
```json
{ "linked": true, "username": "@nguyenvana", "enabled": true, "linkedAt": "2026-12-01T08:02:11Z" }
```

`PATCH /integrations/telegram` với `{ "enabled": false }` → `200`. `DELETE /integrations/telegram` → `204`.

#### `POST /webhooks/telegram`
- Chỉ Telegram gọi. Bắt buộc có header `X-Telegram-Bot-Api-Secret-Token`; sai secret → `401`.
- Body: đối tượng [Update](https://core.telegram.org/bots/api#update) của Telegram.
- Luôn trả `200` nhanh (< 1 giây), kể cả khi lệnh lỗi (lỗi được báo lại cho người dùng qua tin nhắn bot); xử lý trùng lặp dựa trên `update_id`.

| Đầu vào | Xử lý |
|---------|-------|
| `/start {code}` | Liên kết tài khoản |
| `/stop` | Hủy liên kết |
| `/today` | Trả danh sách task hôm nay (Could) |
| `/add {tiêu đề}` | Tạo task nhanh, `source = TELEGRAM` (Could) |
| callback `done:{taskId}` | Đánh dấu DONE, sửa tin nhắn gốc |
| callback `snooze:{reminderId}:{minutes}` | Tạo reminder mới sau N phút (10 hoặc 60) |

## 4. Phase 2 (tóm tắt)

#### `POST /ai/plans`
```json
// Request
{ "date": "2026-12-02" }
```
```json
// 201 Created
{
  "id": "0193b...",
  "planDate": "2026-12-02",
  "status": "DRAFT",
  "summary": "Ưu tiên báo cáo tuần trước 11h, dành buổi chiều cho code review.",
  "items": [
    {
      "taskId": "0193a1c4-...",
      "title": "Gửi báo cáo tuần",
      "position": 1,
      "suggestedStartAt": "2026-12-02T02:00:00Z",
      "suggestedEndAt": "2026-12-02T02:45:00Z",
      "reason": "Hạn hôm nay lúc 15:00, ưu tiên cao"
    }
  ],
  "model": "<model-id>",
  "createdAt": "2026-12-02T01:00:00Z"
}
```
Lỗi: `403 AI_DISABLED`, `429 AI_QUOTA_EXCEEDED`, `503 AI_UNAVAILABLE`.

`POST /ai/plans/{id}/apply` với body `{ "items": [{ "taskId", "suggestedStartAt", "suggestedEndAt" }] }` (danh sách sau khi người dùng chỉnh; bỏ trống = dùng nguyên bản) → cập nhật `startAt` của các task, plan chuyển `APPLIED`.

#### `POST /ai/task-drafts`
Request `{ "text": "Thứ 6 gửi báo cáo cho sếp lúc 3h chiều" }` → `200 { "title", "dueAt", "priority", "estimatedMinutes" }`. Endpoint này **không** tạo task; client hiển thị cho người dùng xác nhận rồi gọi `POST /tasks`.

#### Reports & Analytics
- `GET /reports/daily/{date}` → `{ "date", "contentMd", "stats": { "completed", "inProgress", "overdue" }, "status", "sentAt" }`
- `PUT /reports/daily/{date}` với `{ "contentMd" }`; `POST /reports/daily/{date}/send` với `{ "channel": "TELEGRAM" }`
- `GET /analytics/overview?from=&to=` → `{ "created", "completed", "completedOnTime", "onTimeRate", "overdue" }`
- `GET /analytics/completion-trend?from=&to=&granularity=DAY|WEEK|MONTH` → `[{ "period", "created", "completed" }]`
- `GET /analytics/distribution?from=&to=&by=PRIORITY|TAG` → `[{ "key", "count" }]`

## 5. Phase 3–5 (định hướng)

- **OAuth:** `POST /integrations/{provider}/authorize` với body `{ "features": ["CALENDAR_READ", "CALENDAR_WRITE", "MAIL_FLAGGED"] }` → `{ "authorizationUrl" }`. Server chỉ xin scope tương ứng với tính năng người dùng chọn, đồng thời lưu `state` + PKCE verifier. Callback `GET /integrations/{provider}/callback?code&state` → chuyển hướng `302` về `/settings/integrations?status=success|error`.
- **Lịch:** `GET /calendars` → `[{ "id", "accountId", "provider", "name", "color", "isPrimary", "canWrite", "syncEnabled" }]`. Lịch mặc định để đẩy task được lưu trong `PUT /users/me/settings` (trường `defaultCalendarId`). `POST /tasks/{id}/calendar-event` nhận body `{ "calendarId" }` (tùy chọn, mặc định dùng lịch mặc định); task phải có `startAt` và `estimatedMinutes`.
- **Webhook Microsoft Graph:** trả lại `validationToken` dạng text khi tạo subscription; kiểm tra `clientState` ở mỗi thông báo.
- **Voice:** `POST /voice/commands` (multipart, trường `audio`, ≤ 60 giây, ≤ 10 MB, định dạng `webm`/`m4a`/`ogg`) → `{ "transcript", "intent", "proposedAction" }`; client xác nhận rồi gọi API tương ứng.
- **Smart Scheduling:** `POST /scheduling/proposals` với `{ "from", "to" }` → danh sách khối thời gian đề xuất; `POST /scheduling/proposals/{id}/apply`.
- **Mobile:** `POST /devices` với `{ "platform": "IOS|ANDROID", "pushToken" }`.

Chi tiết sẽ được bổ sung khi bắt đầu từng phase.
