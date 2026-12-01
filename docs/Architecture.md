# Architecture

> **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01
> Liên quan: [Tech Stack](TechStack.md) · [Database](Database.md) · [API](API.md)

---

## 1. Tổng quan

- **Kiểu kiến trúc:** Modular Monolith (một ứng dụng Spring Boot, chia module theo nghiệp vụ) + SPA Vue + (sau này) mobile app.
- **Giao tiếp:** REST/JSON qua HTTPS; tích hợp bên ngoài qua adapter riêng cho từng dịch vụ.
- **Xử lý nền:** job lập lịch chạy trong cùng ứng dụng, hàng đợi lưu trong PostgreSQL.

**Vì sao chọn modular monolith?** Đội nhỏ, roadmap ngắn: một ứng dụng dễ phát triển, deploy và debug hơn microservices. Ranh giới module rõ ràng giúp tách service sau này nếu cần (ví dụ tách notification worker).

## 2. Sơ đồ ngữ cảnh (C4 – Level 1)

```mermaid
flowchart LR
    user(["Người dùng"])
    web["Web App<br/>Vue 3 SPA"]
    mobile["Mobile App<br/>Ionic Vue + Capacitor<br/>(Phase 5)"]
    api["Backend API<br/>Spring Boot"]
    db[("PostgreSQL")]
    tg["Telegram Bot API"]
    llm["LLM Provider<br/>(OpenAI)"]
    ms["Microsoft Graph<br/>Outlook Calendar / Mail"]
    gcal["Google Calendar API"]
    push["FCM / APNs<br/>(Phase 5)"]

    user --> web
    user --> mobile
    user <--> tg
    web -->|"REST/JSON"| api
    mobile -->|"REST/JSON"| api
    api --> db
    api <-->|"sendMessage / webhook"| tg
    api -->|"Phase 2"| llm
    api <-->|"Phase 3"| ms
    api <-->|"Phase 3"| gcal
    api -->|"push"| push
    push --> mobile
```

Lịch (Google, Outlook) là **tùy chọn**: người dùng kết nối một, cả hai, hoặc không kết nối lịch nào.

## 3. Backend

### 3.1 Các module

| Module | Trách nhiệm | Phase |
|--------|-------------|-------|
| `common` | Cấu hình, xử lý lỗi toàn cục, bảo mật, tiện ích dùng chung | 1 |
| `auth` | Đăng ký, đăng nhập, JWT, refresh token | 1 |
| `user` | Hồ sơ, cài đặt (múi giờ, giờ làm việc, reminder mặc định) | 1 |
| `task` | CRUD task, chuyển trạng thái, tìm kiếm | 1 |
| `reminder` | Tạo/tính lại reminder, quét và xử lý reminder đến hạn | 1 |
| `notification` | Gửi thông báo qua các kênh (Telegram; sau đó Email, Push), ghi log | 1 |
| `telegram` | Webhook bot, liên kết tài khoản, lệnh, nút bấm | 1 |
| `dashboard` | Truy vấn tổng hợp cho Dashboard | 1 |
| `ai` | Cổng LLM, prompt, lập kế hoạch, trích xuất task, quota | 2 |
| `report` | Báo cáo cuối ngày | 2 |
| `analytics` | Thống kê | 2 |
| `integration` | Kết nối OAuth (Google, Microsoft), đồng bộ lịch qua `CalendarProvider`, email Outlook → task | 3 |
| `voice` | Speech-to-text, xử lý lệnh giọng nói | 4 |
| `scheduling` | Smart Scheduling | 4 |

### 3.2 Quy tắc phụ thuộc giữa module

- Module khác chỉ gọi nhau qua **service public** (package `api`) hoặc **domain event** (Spring `ApplicationEvent`).
- **Không** inject repository hay entity của module khác.
- Không được có phụ thuộc vòng. Kiểm tra tự động bằng ArchUnit / Spring Modulith trong test.

```mermaid
flowchart TD
    auth --> user
    task --> user
    reminder -->|"listen TaskEvents"| task
    reminder --> notification
    notification --> telegram
    telegram -->|"done / snooze"| task
    telegram --> reminder
    dashboard --> task
    ai --> task
    report --> ai
    report --> task
    analytics --> task
    integration --> task
    scheduling --> ai
    scheduling --> integration
```

Sự kiện của module `task` (`task/api/TaskEvents`): `TaskCreated` (kèm lời nhắc gửi lên), `TaskDueChanged`, `TaskClosed` (hoàn thành, hủy hoặc xóa). Module `reminder` lắng nghe bằng `@EventListener` **trong cùng transaction** để tạo, tính lại hoặc hủy lời nhắc: lời nhắc gửi kèm không hợp lệ thì task cũng không được tạo. Việc có tác động bên ngoài (gửi tin) dùng `@TransactionalEventListener(phase = AFTER_COMMIT)` hoặc job nền. Module `reminder` chỉ phụ thuộc một chiều vào `task` (sự kiện, `TaskLookup`, `ReminderInput`), không có chiều ngược lại.

### 3.3 Cấu trúc package

```text
backend/src/main/java/com/aiworkassistant/
├── AiWorkAssistantApplication.java
├── common/
│   ├── config/          # Security, Jackson, OpenAPI, Clock...
│   ├── exception/       # BusinessException, ErrorCode, GlobalExceptionHandler
│   ├── security/        # JWT filter, CurrentUser
│   └── util/
├── auth/
├── user/
├── task/
│   ├── api/             # Service public + event cho module khác
│   ├── controller/      # TaskController
│   ├── dto/             # CreateTaskRequest, TaskResponse... (record)
│   ├── service/         # TaskService (use case, transaction)
│   ├── domain/          # Task (entity), TaskStatus, TaskPriority, quy tắc nghiệp vụ
│   ├── repository/      # TaskRepository
│   ├── mapper/          # TaskMapper (MapStruct)
│   └── api/             # TaskEvents, TaskLookup, ReminderInput: phần module khác được dùng
├── reminder/
├── notification/
│   └── channel/         # NotificationChannelSender (interface), TelegramSender...
├── telegram/
└── dashboard/
```

### 3.4 Luồng xử lý một request

```mermaid
flowchart LR
    c["Client"] --> n["Nginx<br/>TLS"]
    n --> f["Security Filter<br/>xác thực JWT"]
    f --> ctl["Controller<br/>validate DTO"]
    ctl --> svc["Service<br/>@Transactional"]
    svc --> repo["Repository"]
    repo --> db[("PostgreSQL")]
    svc -.->|"lỗi"| h["GlobalExceptionHandler<br/>ProblemDetail (RFC 9457)"]
```

- `userId` luôn lấy từ token (`@AuthenticationPrincipal`), không bao giờ nhận từ client.
- Tài nguyên không thuộc về người dùng → trả **404** (không để lộ tài nguyên có tồn tại hay không).

## 4. Các luồng chính

### 4.1 Reminder engine (Phase 1)

Reminder được lưu trong bảng `reminders`; bảng này đóng vai trò hàng đợi. Một job chạy mỗi **15 giây**:

1. **Nhận việc (claim):** trong một transaction ngắn, chọn tối đa 100 reminder `PENDING` có `next_attempt_at <= now()` bằng `FOR UPDATE SKIP LOCKED`, đổi sang `PROCESSING`, đặt `locked_until = now() + 5 phút`. Còn tồn đọng (lượt đầy 100) thì chạy thêm, tối đa 10 lượt mỗi lần.
2. **Kiểm tra lại trước khi gửi:** task đã đóng/xóa hoặc tài khoản không còn hoạt động → `CANCELLED`; đang trong giờ yên lặng (theo cài đặt **hiện tại**) → trả về `PENDING`, `next_attempt_at` = cuối giờ yên lặng, không tính là lỗi.
3. **Gửi** (ngoài transaction): `NotificationService` gửi tới **mọi kênh đang bật** của người dùng (mỗi kênh là một `NotificationChannelSender`; Telegram ở bước kế tiếp) và ghi `notification_logs` cho từng lần gửi.
4. **Cập nhật kết quả** (câu UPDATE có điều kiện `status = 'PROCESSING'`): gửi được qua ít nhất một kênh → `SENT`; người dùng chưa có kênh nào → `FAILED` với `last_error = 'NO_CHANNEL'` (không thử lại); mọi kênh lỗi → tăng `attempt_count`, đặt lại `PENDING` với `next_attempt_at` theo backoff (1 → 5 → 15 phút); lỗi lần thứ 4 → `FAILED`.
5. **Khôi phục:** reminder `PROCESSING` quá `locked_until` (do server chết giữa chừng) được đưa về `PENDING`.

Tạo, tính lại, hủy lời nhắc theo task: xem [API](API.md#34-reminders). Lời nhắc được tạo với `next_attempt_at` đã tránh giờ yên lặng để giao diện hiển thị được giờ gửi thực tế. Chỉ số theo dõi: `reminder.dispatched` (theo kết quả), `reminder.dispatch.lag` (độ trễ từ `remind_at` tới lúc gửi). Cấu hình: `app.reminders.dispatcher.*` (`enabled`, `interval`, `batch-size`, `lock-duration`); profile test tắt job để test tự gọi `ReminderDispatcher`.

`SKIP LOCKED` cho phép chạy nhiều instance mà không gửi trùng, không cần ShedLock hay message broker. SQL mẫu: [Database](Database.md#6-truy-vấn-quan-trọng).

```mermaid
sequenceDiagram
    autonumber
    participant J as ReminderJob
    participant DB as PostgreSQL
    participant N as NotificationService
    participant T as Telegram API

    loop mỗi 15 giây
        J->>DB: claim reminder đến hạn (SKIP LOCKED)
        DB-->>J: danh sách reminder
        loop từng reminder
            J->>N: send(reminder)
            N->>T: sendMessage(chat_id, nội dung, nút bấm)
            alt thành công
                T-->>N: message_id
                N->>DB: reminder = SENT, ghi notification_logs
            else lỗi
                T-->>N: lỗi / timeout
                N->>DB: attempt_count+1, next_attempt_at = backoff hoặc FAILED
            end
        end
    end
```

### 4.2 Liên kết Telegram (Phase 1)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant W as Web App
    participant A as Backend API
    participant T as Telegram

    U->>W: Bấm "Kết nối Telegram"
    W->>A: POST /integrations/telegram/link
    A->>A: Tạo code ngẫu nhiên, hết hạn 10 phút
    A-->>W: deepLink t.me/bot?start={code}
    W->>U: Mở deep link
    U->>T: Bấm Start trong bot
    T->>A: POST /webhooks/telegram (update /start {code})
    A->>A: Kiểm tra secret header và code còn hiệu lực
    A->>A: Lưu chat_id vào notification_channels, đánh dấu code đã dùng
    A->>T: sendMessage "Đã kết nối thành công"
    W->>A: Poll GET /integrations/telegram
    A-->>W: linked = true
```

Bảo mật webhook: Telegram gửi kèm header `X-Telegram-Bot-Api-Secret-Token` (đặt khi gọi `setWebhook`); request sai secret bị từ chối. Nút bấm dùng `callback_data` (tối đa 64 byte) dạng `done:{taskId}` và `snooze:{reminderId}:{minutes}`; mỗi callback được kiểm tra `chat_id` có đúng là chủ của task không.

### 4.3 AI Planning (Phase 2)

```mermaid
sequenceDiagram
    autonumber
    participant W as Web App
    participant A as AiPlanService
    participant Q as QuotaService
    participant L as LlmClient
    participant P as LLM Provider

    W->>A: POST /ai/plans {date}
    A->>Q: kiểm tra opt-in và quota ngày
    A->>A: lấy task chưa xong, giờ làm việc (Phase 3: lịch bận)
    A->>L: prompt (template có version) + JSON schema đầu ra
    L->>P: chat completion (timeout 30s, retry 1 lần)
    P-->>L: JSON kế hoạch
    L-->>A: kết quả + token usage
    A->>A: validate (task tồn tại, khung giờ hợp lệ)
    A->>A: lưu ai_plans (DRAFT), ai_usage_logs
    A-->>W: AiPlanResponse
```

Nguyên tắc cho module AI:
- **Trừu tượng nhà cung cấp:** interface `LlmClient` (triển khai bằng Spring AI). Đổi model hay nhà cung cấp chỉ cần đổi cấu hình.
- **Đầu ra có cấu trúc:** luôn yêu cầu JSON theo schema, validate trước khi dùng, không tin đầu ra AI một cách mù quáng.
- **Prompt có version:** prompt template đặt trong `resources/prompts/`, lưu `prompt_version` cùng kết quả để truy vết.
- **Tối thiểu hóa dữ liệu:** chỉ gửi trường cần thiết (tiêu đề, độ ưu tiên, hạn, thời lượng ước tính); mặc định không gửi mô tả task.
- **Chi phí:** kiểm tra quota trước khi gọi; ghi token và độ trễ vào `ai_usage_logs`.

### 4.4 Tích hợp lịch & Outlook (Phase 3)

Lịch là tính năng **tùy chọn**, người dùng tự chọn nhà cung cấp. Phần còn lại của hệ thống không phụ thuộc vào nhà cung cấp cụ thể nhờ interface chung:

```java
public interface CalendarProvider {
    CalendarProviderType type();                                   // GOOGLE, MICROSOFT
    List<ExternalCalendar> listCalendars(IntegrationAccount account);
    SyncResult syncEvents(IntegrationAccount account, ExternalCalendar calendar, String deltaToken);
    ExternalEvent createEvent(IntegrationAccount account, String calendarId, EventDraft draft);
    ExternalEvent updateEvent(IntegrationAccount account, String calendarId, String eventId, EventDraft draft);
    void deleteEvent(IntegrationAccount account, String calendarId, String eventId);
}
```

Có hai triển khai: `GoogleCalendarProvider` (Google Calendar API) và `OutlookCalendarProvider` (Microsoft Graph). Thêm nhà cung cấp mới (ví dụ iCloud/CalDAV) chỉ cần viết thêm một class.

```mermaid
flowchart LR
    ai["ai / scheduling"] --> cs["CalendarService<br/>(gộp lịch bận từ mọi tài khoản)"]
    web["Trang Lịch"] --> cs
    cs --> cp{{"CalendarProvider"}}
    cp --> g["GoogleCalendarProvider"]
    cp --> o["OutlookCalendarProvider"]
    g --> gapi["Google Calendar API"]
    o --> graph["Microsoft Graph"]
```

- **OAuth2 Authorization Code + PKCE** với Google và Microsoft identity platform (hỗ trợ cả tài khoản Microsoft 365 và Outlook.com). Token lưu trong `integration_accounts`, **mã hóa AES-256-GCM**, tự refresh khi hết hạn.
- **Quyền tối thiểu:** chỉ xin scope cần dùng. Ví dụ: chỉ xin quyền ghi lịch khi người dùng bật "đẩy task lên lịch", chỉ xin quyền đọc mail khi bật "email → task".
- **Đồng bộ:** chỉ đồng bộ những lịch có `sync_enabled = true`. Giai đoạn đầu dùng polling định kỳ (5–15 phút) với delta query (Graph) / sync token (Google); sau đó thêm webhook (Graph subscriptions, Google push notifications) để gần thời gian thực.
- **Email → task (Outlook):** đồng bộ delta các email được gắn cờ → tạo task `source = OUTLOOK` và lưu liên kết vào `task_external_links` để không tạo trùng.
- **Khi ngắt kết nối:** thu hồi token, xóa dữ liệu lịch đã cache; task đã tạo vẫn giữ.

### 4.5 Push notification (Phase 5)

Thêm `PushSender` làm một `NotificationChannelSender` mới (gửi qua FCM/APNs tới mọi thiết bị trong bảng `devices`). Module reminder không cần thay đổi. Token thiết bị không còn hợp lệ (FCM báo lỗi) sẽ bị xóa tự động.

## 5. Frontend

### 5.1 Cấu trúc thư mục

```text
frontend/src/
├── main.ts, App.vue  # Khởi tạo app, đăng ký plugin (router, pinia, query, i18n)
├── api/              # http.ts (Axios + tự refresh token), client.ts, problem.ts (RFC 9457), type từ OpenAPI
├── assets/           # main.css (Tailwind + theme shadcn-vue)
├── components/       # Component dùng chung (AppLanguageSwitcher, PagePlaceholder...)
│   └── ui/           # Component shadcn-vue sinh bằng CLI (Button, Input, Dialog...)
├── composables/      # Composable dùng chung (useTimezone, useToast...)
├── lib/              # utils.ts (hàm cn gộp class Tailwind)
├── features/         # Chia theo nghiệp vụ
│   ├── auth/
│   ├── tasks/
│   │   ├── api.ts            # Hàm gọi API của feature
│   │   ├── queries.ts        # Query key + useTasksQuery, useCreateTaskMutation...
│   │   ├── components/       # TaskList, TaskForm, TaskCard...
│   │   └── types.ts
│   ├── dashboard/
│   ├── reminders/
│   └── settings/
├── layouts/          # AuthLayout, AppLayout
├── pages/            # Trang gắn với route, lazy-load
├── router/           # index.ts (route), guards.ts (auth guard, tiêu đề trang)
├── stores/           # Pinia: session, ui-preferences
├── i18n/             # index.ts, locales/vi.ts, locales/en.ts
└── utils/            # format ngày giờ, ...
# Test unit đặt cạnh code trong thư mục __tests__/; E2E ở frontend/e2e/
```

### 5.2 Quản lý state

| Loại state | Công cụ | Ví dụ |
|------------|---------|-------|
| Server state (dữ liệu từ API) | TanStack Query | Danh sách task, dashboard, cài đặt |
| Client state toàn cục | Pinia | Access token (trong bộ nhớ), thông tin người dùng, theme |
| State cục bộ | `ref` / `reactive` trong component | Form, dialog đang mở |

Không sao chép dữ liệu server vào Pinia. Sau mutation thì invalidate query liên quan; với thao tác nhanh (tick hoàn thành) thì dùng optimistic update.

### 5.3 Xử lý phiên đăng nhập

- Access token giữ **trong bộ nhớ** (Pinia), không lưu `localStorage`.
- Refresh token nằm trong cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`.
- Khi tải lại trang: gọi `POST /auth/refresh` để lấy access token mới.
- Interceptor gặp 401 `TOKEN_EXPIRED` → refresh **một lần** (các request khác chờ), thành công thì gửi lại request; thất bại thì chuyển về `/login`.

### 5.4 Chia sẻ code với mobile

Mobile dùng Ionic Vue + Capacitor nên dùng lại được phần lớn logic của web. Khi bắt đầu Phase 5, chuyển repo sang **pnpm workspace**:

```text
ai-work-assistant/
├── pnpm-workspace.yaml
├── packages/
│   └── shared/        # API client, type sinh từ OpenAPI, query key + composable TanStack Query,
│                      # schema Zod, util ngày giờ, file i18n
├── frontend/          # Web: Vue + Tailwind/shadcn-vue, import từ @aiwa/shared
├── mobile/            # Ionic Vue + Capacitor, import từ @aiwa/shared
└── backend/
```

Để việc tách sau này dễ dàng, ngay từ Phase 1 phần `api/`, `features/*/api.ts`, `features/*/queries.ts`, type và util của web **không được phụ thuộc** vào component UI hay Tailwind.

Khác biệt chính giữa mobile và web:
- Refresh token: web dùng cookie HttpOnly; mobile lưu trong secure storage và gửi trong body (header `X-Client-Type: mobile`).
- Thông báo: mobile có push notification. Thiết bị đăng ký token qua `POST /devices`.

## 6. Bảo mật

| Chủ đề | Thiết kế |
|--------|----------|
| Mật khẩu | BCrypt (strength 10–12) |
| Access token | JWT ký HS256 (khóa ≥ 256 bit lấy từ biến môi trường), sống 15 phút; claim: `sub` (userId), `role`, `sid` (id phiên = refresh token family), `iat`, `exp` |
| Refresh token | Chuỗi ngẫu nhiên 256 bit, DB chỉ lưu SHA-256, sống 30 ngày, **xoay vòng** mỗi lần refresh. Token vừa bị thay vẫn dùng được trong **30 giây** (hai tab, tải lại trang khi chưa nhận cookie mới); dùng lại sau 30 giây → thu hồi cả "family" (dấu hiệu bị đánh cắp) |
| Đổi mật khẩu | Thu hồi mọi phiên khác, giữ phiên hiện tại (nhờ claim `sid`). Module user phát `PasswordChangedEvent`, module auth lắng nghe |
| Mobile | Refresh token gửi trong body, lưu trong Keychain/Keystore |
| CORS | Chỉ cho phép domain frontend |
| Phân quyền dữ liệu | Mọi truy vấn có điều kiện `user_id`; test bắt buộc cho trường hợp truy cập tài nguyên của người khác |
| Webhook | Telegram: secret header; Microsoft Graph: `clientState`; Google: channel token |
| Token bên thứ ba | Mã hóa AES-256-GCM, khóa từ biến môi trường, có `key_id` để xoay khóa |
| Rate limit | Đăng nhập sai: 5 lần/phút theo IP + email; đăng ký: 10 lần/giờ theo IP; API chung: 100 request/phút/người dùng (chưa làm); AI: quota theo ngày |
| Header bảo mật | HSTS, CSP, `X-Content-Type-Options`, `Referrer-Policy` (cấu hình ở Nginx) |
| Secrets | Biến môi trường / secret manager; không commit `.env` |

## 7. Triển khai

### 7.1 MVP: một VPS với Docker Compose

```mermaid
flowchart LR
    internet(["Internet"]) --> nginx["Nginx<br/>TLS, phục vụ SPA,<br/>proxy /api"]
    tgcloud(["Telegram"]) -->|"webhook"| nginx
    nginx --> be["backend<br/>Spring Boot container"]
    be --> pg[("postgres<br/>container + volume")]
    pg -.->|"pg_dump hằng ngày"| backup[("Object storage<br/>ngoài server")]
```

### 7.2 Môi trường

| Môi trường | Mục đích | Ghi chú |
|------------|----------|---------|
| `local` | Phát triển | Docker Compose cho PostgreSQL; Telegram dùng long polling |
| `staging` | Kiểm thử trước release | Bot Telegram riêng, dữ liệu giả |
| `production` | Người dùng thật | Swagger UI tắt |

### 7.3 CI/CD (GitHub Actions)

1. **PR:** lint → unit test → integration test (Testcontainers) → coverage ≥ 80% → build.
2. **Merge vào `main`:** build Docker image → push GHCR → deploy staging tự động → E2E (Playwright) trên staging.
3. **Release (tag `v*`):** deploy production (duyệt thủ công) → Flyway migrate khi ứng dụng khởi động → kiểm tra health.

## 8. Observability

- **Log:** JSON, mỗi request có `traceId`; không log mật khẩu, token, nội dung task, prompt AI đầy đủ.
- **Health:** `/actuator/health/liveness`, `/actuator/health/readiness`.
- **Metric chính:**
  - `reminder_dispatch_lag_seconds`: độ trễ từ `remind_at` tới lúc gửi (cảnh báo khi p95 > 60s).
  - `notification_failures_total` theo kênh.
  - `ai_request_duration_seconds`, `ai_tokens_total` theo tính năng.
  - Chỉ số HTTP mặc định (độ trễ, tỉ lệ lỗi 5xx).

## 9. Quyết định kiến trúc (ADR tóm tắt)

| ADR | Quyết định | Lý do | Phương án đã cân nhắc |
|-----|-----------|-------|-----------------------|
| 001 | Modular monolith | Đội nhỏ, deploy đơn giản | Microservices |
| 002 | PostgreSQL | Ổn định, mạnh về truy vấn, có JSONB và `SKIP LOCKED` | MySQL |
| 003 | Hàng đợi reminder bằng bảng DB + `SKIP LOCKED` | Không thêm hạ tầng, bền vững khi restart | Quartz, RabbitMQ, Redis delayed queue |
| 004 | Telegram webhook (production), long polling (local) | Webhook phản hồi nhanh, không giữ kết nối | Chỉ dùng long polling |
| 005 | Trừu tượng hóa nhà cung cấp LLM | Tránh phụ thuộc một nhà cung cấp, dễ so sánh chi phí | Gọi trực tiếp OpenAI SDK |
| 006 | JWT ngắn hạn + refresh token xoay vòng | Stateless cho API, vẫn thu hồi được phiên | Session cookie phía server |
| 007 | Lưu thời gian dạng UTC (`timestamptz`) | Tránh lỗi múi giờ | Lưu giờ địa phương |
| 008 | Spring Data JPA + SQL thuần (`JdbcClient`) cho truy vấn đặc thù | CRUD nhanh, có optimistic locking; vẫn tối ưu được truy vấn phức tạp | MyBatis, jOOQ |
| 009 | Interface `CalendarProvider`, lịch là tùy chọn | Người dùng tự chọn Google/Outlook; dễ thêm nhà cung cấp mới | Chỉ hỗ trợ một nhà cung cấp |
| 010 | Mobile bằng Ionic Vue + Capacitor, chia sẻ code qua pnpm workspace | Dùng lại code và kỹ năng Vue | Flutter, React Native |
| 011 | Không làm tính năng nhóm và tích hợp Microsoft Teams | Tập trung vào sản phẩm cá nhân | — |

## 10. Hướng mở rộng

Khi tải tăng, theo thứ tự:
1. Chạy nhiều instance backend (job reminder vốn đã an toàn nhờ `SKIP LOCKED`), thêm Redis cho rate limit.
2. Tách `notification` thành worker riêng.
3. Dùng message broker (RabbitMQ) khi số lượng thông báo lớn.
4. Thêm read replica cho Analytics.
