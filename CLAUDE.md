# AI Work Assistant

Trợ lý công việc **cá nhân** (không có tính năng nhóm): quản lý task, nhắc việc qua Telegram, AI lập kế hoạch ngày và viết báo cáo, tích hợp lịch tùy chọn (Google Calendar / Outlook) và email Outlook.

## Cấu trúc repo

- `backend/`: Java 21, Spring Boot 4 (modular monolith), Spring Data JPA, PostgreSQL, Flyway
- `frontend/`: Vue 3, TypeScript, Vite, Pinia, TanStack Query
- `mobile/`: Ionic Vue + Capacitor (Phase 5), chia sẻ code với web qua `packages/shared`
- `docs/`: tài liệu dự án

## Tài liệu

- [PRD](docs/PRD.md): yêu cầu sản phẩm, mã FR-*, user story
- [Architecture](docs/Architecture.md): module, luồng chính, bảo mật, deploy
- [Tech Stack](docs/TechStack.md)
- [Database](docs/Database.md): schema, quy ước, migration
- [API](docs/API.md): quy ước, mã lỗi, endpoint
- [User Flow](docs/UserFlow.md)
- [Roadmap](docs/Roadmap.md)
- [Coding Standards](docs/CodingStandards.md)

## Lệnh thường dùng

- Backend (cần JDK 21 qua `JAVA_HOME`, Docker cho Testcontainers): `cd backend && ./mvnw verify` (format + test + coverage ≥ 80%), `./mvnw spotless:apply` (tự sửa format)
- Frontend: `cd frontend && pnpm lint && pnpm type-check && pnpm test:coverage && pnpm build`
- Chạy local: xem [README](README.md#chạy-local)

## Quy tắc khi làm việc

- Tuân thủ [Coding Standards](docs/CodingStandards.md).
- Thay đổi tính năng, API hoặc DB → cập nhật tài liệu tương ứng trong `docs/` trong cùng thay đổi.
- Mục đánh dấu **[Cần xác nhận]** trong docs là giả định chưa chốt: hỏi chủ dự án trước khi triển khai phần phụ thuộc vào chúng.
