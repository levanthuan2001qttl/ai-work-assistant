# AI Work Assistant

Trợ lý công việc cá nhân: quản lý task, nhắc việc qua Telegram, AI lập kế hoạch ngày và viết báo cáo, tích hợp lịch tùy chọn (Google Calendar / Outlook).

Tài liệu chi tiết: [docs/](docs/) — bắt đầu từ [PRD](docs/PRD.md) và [Roadmap](docs/Roadmap.md).

## Cấu trúc

| Thư mục | Nội dung |
|---------|----------|
| `backend/` | Java 21 · Spring Boot 4.2 · Spring Data JPA · PostgreSQL 18 · Flyway |
| `frontend/` | Vue 3 · TypeScript · Vite · Pinia · TanStack Query · Tailwind CSS · shadcn-vue |
| `mobile/` | Ionic Vue + Capacitor (Phase 5, chưa bắt đầu) |
| `docs/` | Tài liệu dự án |

## Yêu cầu

- JDK 21 (ví dụ Eclipse Temurin), đặt `JAVA_HOME`
- Node.js 24 LTS trở lên, pnpm 12 (`corepack enable` hoặc cài pnpm)
- Docker (PostgreSQL cho local và Testcontainers khi chạy test backend)

## Chạy local

```bash
# 1. Biến môi trường (tùy chọn, có giá trị mặc định cho local)
cp .env.example .env

# 2. PostgreSQL
docker compose up -d postgres

# 3. Backend → http://localhost:8080 (Swagger UI: /swagger-ui.html)
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# 4. Frontend → http://localhost:5173 (gọi /api qua proxy tới backend)
cd frontend
pnpm install
pnpm dev
```

Chạy backend mà không cần docker compose (PostgreSQL tự khởi động bằng Testcontainers): chạy class `TestAiWorkAssistantApplication` trong `backend/src/test`.

## Kiểm tra trước khi commit

| | Lệnh |
|---|------|
| Backend: format + test + coverage ≥ 80% | `cd backend && ./mvnw verify` |
| Backend: tự sửa format | `cd backend && ./mvnw spotless:apply` |
| Frontend: lint, format, type-check | `cd frontend && pnpm lint && pnpm format:check && pnpm type-check` |
| Frontend: unit test + coverage ≥ 80% | `cd frontend && pnpm test:coverage` |
| Frontend: E2E | `cd frontend && pnpm exec playwright install chromium && pnpm test:e2e` |

CI (GitHub Actions) chạy toàn bộ các bước trên cho mỗi pull request: [.github/workflows/ci.yml](.github/workflows/ci.yml).

Quy ước code, commit và Definition of Done: [docs/CodingStandards.md](docs/CodingStandards.md).
