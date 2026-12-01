# Tech Stack

> **Phiên bản tài liệu:** 0.3 · **Cập nhật:** 2026-12-01 (đã dựng khung code Phase 1)
> Nguyên tắc chọn công nghệ: phổ biến, ổn định, còn được hỗ trợ lâu dài, phù hợp đội nhỏ. Các mục **[Cần xác nhận]** chưa được chốt.

---

## 1. Tổng quan

| Lớp | Công nghệ chính |
|-----|-----------------|
| Backend | Java 21 · Spring Boot 4.2 · Spring Data JPA · PostgreSQL 18 · Flyway |
| Frontend (web) | Vue 3 · TypeScript · Vite · Pinia · TanStack Query · Tailwind CSS · shadcn-vue |
| Mobile (Phase 5) | Ionic Vue + Capacitor |
| Hạ tầng | Docker · Docker Compose · Nginx · GitHub Actions |
| Dịch vụ ngoài | Telegram Bot API · OpenAI API · Microsoft Graph · Google Calendar API |

## 2. Backend

| Thành phần | Lựa chọn | Ghi chú |
|------------|----------|---------|
| Ngôn ngữ | **Java 21 LTS** | Có thể nâng lên Java 25 LTS: virtual threads không còn bị "pin" khi gặp `synchronized` (JEP 491, từ Java 24) |
| Framework | **Spring Boot 4.2** (đang dùng 4.2.0; luôn dùng bản minor còn hỗ trợ OSS) | ⚠️ Đổi từ "Spring Boot 3": nhánh 3.5 (bản cuối của 3.x) đã **hết hỗ trợ OSS ngày 30/06/2026** |
| Build | Maven + Maven Wrapper (`./mvnw`) | Phổ biến nhất trong hệ sinh thái Spring |
| Web | Spring Web MVC + virtual threads (`spring.threads.virtual.enabled=true`) | Đơn giản hơn WebFlux, vẫn chịu tải I/O tốt |
| Bảo mật | Spring Security · OAuth2 Resource Server (JWT) | Access token JWT, refresh token dạng opaque |
| Truy cập dữ liệu | Spring Data JPA (Hibernate) + `JdbcClient` cho SQL thuần | Đã chốt; lý do và phương án đã cân nhắc xem [Database](Database.md#lựa-chọn-csdl) |
| Migration | Flyway | Xem [Database](Database.md#5-migration-flyway) |
| Mapping | MapStruct | DTO dạng `record` |
| Validation | Jakarta Bean Validation (Hibernate Validator) | |
| Tài liệu API | springdoc-openapi 3.x | Swagger UI chỉ bật ở local/staging |
| Lỗi API | `ProblemDetail` của Spring (RFC 9457) | |
| Lập lịch job | Spring `@Scheduled` + PostgreSQL `FOR UPDATE SKIP LOCKED` | Không cần Quartz hay message broker ở MVP; thêm ShedLock cho cron job ở Phase 2 |
| HTTP client | Spring `RestClient` | Gọi Telegram, Microsoft Graph, Google |
| Chịu lỗi | Resilience4j (retry, circuit breaker, timeout) | Cho mọi lời gọi ra ngoài |
| Rate limit | Tự viết, in-memory (`common/ratelimit/FixedWindowRateLimiter`) | Đủ cho 1 instance; chuyển sang Bucket4j + Redis khi chạy nhiều instance |
| AI | Spring AI (bản tương thích Spring Boot 4) + OpenAI | Phase 2; gọi qua interface `LlmClient` để đổi nhà cung cấp |
| Logging | SLF4J + Logback, log JSON (logstash-logback-encoder) | |
| Observability | Spring Boot Actuator · Micrometer (metrics + tracing) · Prometheus | Grafana từ Phase 2 |
| Tiện ích | Lombok (dùng giới hạn, xem [Coding Standards](CodingStandards.md#22-dependency-injection--lombok)) | |

### Testing backend

| Mục đích | Công cụ |
|----------|---------|
| Unit test | JUnit Jupiter · Mockito · AssertJ |
| Integration test | `@SpringBootTest` · MockMvc · Testcontainers (PostgreSQL thật, không dùng H2) |
| Giả lập API ngoài | WireMock (Telegram, OpenAI, Graph) |
| Kiến trúc | ArchUnit hoặc Spring Modulith (kiểm tra ranh giới module) |
| Coverage | JaCoCo (ngưỡng 80%, fail build nếu thấp hơn) |

## 3. Frontend (Web)

| Thành phần | Lựa chọn | Ghi chú |
|------------|----------|---------|
| Framework | **Vue 3** (Composition API, `<script setup>`) | |
| Ngôn ngữ | **TypeScript** (strict) | |
| Build tool | Vite | |
| Routing | Vue Router | Lazy-load theo trang |
| Client state | Pinia | Chỉ state phía client: phiên đăng nhập, tùy chọn giao diện |
| Server state | TanStack Query for Vue (`@tanstack/vue-query`) | Tên trong tài liệu cũ: "Vue Query" |
| HTTP | Axios | Interceptor: gắn token, tự refresh khi 401 |
| Type cho API | `openapi-typescript` | `pnpm gen:api` (khi backend đang chạy) sinh `src/api/schema.d.ts`; mọi trường của schema `*Response` là bắt buộc, trừ trường đánh dấu `@Schema(nullable = true)` |
| UI | Tailwind CSS 4 + **shadcn-vue** (Reka UI) | Mã nguồn mở (MIT); code component nằm trong repo (`src/components/ui`), thêm bằng `pnpm dlx shadcn-vue@latest add <component>`. **Không dùng PrimeVue 5**: từ bản 5 thư viện này đã chuyển sang giấy phép thương mại, cần license key |
| Icon | Lucide (`@lucide/vue`) | |
| Form | VeeValidate + Zod 4 | Nối hai thư viện qua adapter tự viết `src/lib/zod-form.ts` (`@vee-validate/zod` chính thức mới hỗ trợ Zod 3) |
| Biểu đồ | Apache ECharts (`vue-echarts`) | Dashboard, Analytics |
| Ngày giờ | date-fns + date-fns-tz | Hiển thị theo múi giờ người dùng |
| Đa ngôn ngữ | vue-i18n | vi (mặc định), en |
| Package manager | pnpm 12 | Phiên bản ghi trong trường `packageManager` của package.json |
| Runtime | Node.js 24 LTS trở lên | CI dùng Node 24 |
| Lint / format | ESLint (flat config) · Prettier · `vue-tsc` | |

### Testing frontend

| Mục đích | Công cụ |
|----------|---------|
| Unit / component | Vitest · Vue Test Utils |
| Giả lập API | MSW (Mock Service Worker) |
| E2E | Playwright |
| Coverage | Vitest coverage (v8), ngưỡng 80% |

## 4. Mobile (Phase 5)

**Đã chốt: Ionic Vue + Capacitor.** Dùng lại Vue, TypeScript, Pinia, TanStack Query và chia sẻ code (API client, type, composable) với web.

| Thành phần | Lựa chọn |
|------------|----------|
| UI framework | Ionic Vue (component theo phong cách iOS/Android) |
| Native runtime | Capacitor (build ra app iOS và Android) |
| Push notification | `@capacitor/push-notifications` (FCM cho Android, APNs cho iOS) |
| Lưu refresh token | Secure storage (Keychain trên iOS, Keystore trên Android) |
| Ghi âm (Voice, Phase 4) | Plugin ghi âm của Capacitor |
| Chia sẻ code với web | pnpm workspace: `packages/shared` (xem [Architecture §5.4](Architecture.md#54-chia-sẻ-code-với-mobile)) |
| Build & phát hành | Xcode (iOS), Android Studio (Android); cần tài khoản Apple Developer và Google Play Console |

Các phương án đã cân nhắc: **Flutter** (hiệu năng tốt nhưng thêm ngôn ngữ Dart, không chia sẻ được code với web), **React Native** (hệ sinh thái lớn nhưng thêm React, không chia sẻ được code với web).

## 5. Dữ liệu & hạ tầng

| Thành phần | Lựa chọn | Ghi chú |
|------------|----------|---------|
| Cơ sở dữ liệu | **PostgreSQL 18** (tối thiểu 16) | Đã chốt cho lâu dài ([lý do](Database.md#lựa-chọn-csdl)); PG 18 có sẵn hàm `uuidv7()`; có thể thêm pgvector cho tính năng AI |
| Cache / rate limit phân tán | Redis hoặc Valkey | Chỉ thêm khi chạy nhiều instance |
| Container | Docker, Docker Compose | Local, staging, production (MVP) |
| Reverse proxy | Nginx (hoặc Caddy để tự cấp TLS) | Phục vụ SPA, TLS, proxy `/api` |
| CI/CD | GitHub Actions | Test → build image → deploy |
| Container registry | GitHub Container Registry (GHCR) | |
| Hosting | 1 VPS (MVP) **[Cần xác nhận]** | |
| Backup | `pg_dump` hằng ngày, lưu ra ngoài server | Xem [Database](Database.md#7-backup--lưu-trữ) |
| Theo dõi lỗi | Sentry (tùy chọn) | Backend + frontend |
| Quản lý dependency | Renovate hoặc Dependabot | |

## 6. Dịch vụ bên ngoài

| Dịch vụ | Dùng cho | Phase |
|---------|----------|-------|
| Telegram Bot API (webhook) | Gửi nhắc việc, nhận lệnh và nút bấm | 1 |
| OpenAI API | Lập kế hoạch, báo cáo, trích xuất task, phân tích năng suất | 2, 4 |
| Email (SMTP / Amazon SES / Resend) | Quên mật khẩu, gửi báo cáo | 2 |
| Google Calendar API | Đồng bộ lịch Google (nếu người dùng chọn) | 3 |
| Microsoft Graph API | Outlook Calendar (nếu người dùng chọn), Outlook Mail (email → task) | 3 |
| Speech-to-text (OpenAI transcription hoặc tương đương) | Voice Assistant | 4 |
| Firebase Cloud Messaging / APNs | Push notification mobile | 5 |

## 7. Chính sách phiên bản

- Dùng bản **stable mới nhất** của mỗi thư viện khi khởi tạo dự án; pin version (`pom.xml`, `pnpm-lock.yaml`).
- Chỉ dùng phiên bản còn được hỗ trợ (OSS); lên kế hoạch nâng cấp trước ngày hết hỗ trợ.
- Renovate/Dependabot tạo PR cập nhật hằng tuần; bản vá bảo mật được ưu tiên merge.

## 8. Môi trường phát triển local

| Việc | Lệnh / cách làm |
|------|-----------------|
| Chạy PostgreSQL | `docker compose up -d postgres` |
| Chạy backend | `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local` (cần JDK 21, đặt `JAVA_HOME`) |
| Chạy backend không cần docker compose | Chạy class `TestAiWorkAssistantApplication` (PostgreSQL từ Testcontainers) |
| Chạy frontend | `cd frontend && pnpm install && pnpm dev` |
| Telegram ở local | Dùng long polling (profile `local`) hoặc tunnel (cloudflared/ngrok) cho webhook |
| Biến môi trường | Sao chép `.env.example` → `.env` (không commit `.env`) |

Lệnh kiểm tra (test, lint, coverage): xem [README](../README.md#kiểm-tra-trước-khi-commit).
