# Roadmap

> **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01 · **Ngày bắt đầu:** chưa xác định
> Mã yêu cầu (FR-…) tham chiếu tới [PRD](PRD.md).

---

## Tổng quan

| Phase | Mục tiêu | Thời lượng | Tính năng chính |
|-------|----------|-----------|-----------------|
| **1 — MVP** | Quản lý task + nhắc việc qua Telegram | 2 tuần | Authentication, CRUD Tasks, Dashboard, Reminder, Telegram Notification |
| **2 — AI & Báo cáo** | AI hỗ trợ lập kế hoạch và báo cáo | 2 tuần | AI Planning, Daily Report, Analytics, Tags |
| **3 — Tích hợp** | Task và lịch nằm chung một chỗ | 3 tuần | Calendar Sync (Google / Outlook, người dùng tự chọn), Outlook email → task |
| **4 — AI nâng cao** | Trợ lý chủ động | 4 tuần | Voice Assistant, AI Productivity Analysis, Smart Scheduling |
| **5 — Mobile** | Ứng dụng di động | 3–4 tuần | App iOS/Android (Ionic Vue + Capacitor), Push notification |

Tổng: **khoảng 14–15 tuần** cho cả 5 phase (Phase 1–4 khoảng 11 tuần).

---

## Phase 1 — MVP (2 tuần)

**Mục tiêu:** Người dùng đăng ký, tạo task, xem tổng quan trong ngày và nhận nhắc việc qua Telegram.

**Tiến độ (cập nhật 2026-12-01):**
- [x] Khởi tạo repo, git, CI (GitHub Actions), Docker Compose (PostgreSQL 18)
- [x] Khung backend: Spring Boot 4.2, bảo mật JWT, xử lý lỗi RFC 9457, i18n thông báo lỗi, Flyway migration toàn bộ bảng Phase 1
- [x] Khung frontend: Vue 3, router + auth guard, HTTP client tự refresh token, i18n vi/en, layout responsive, shadcn-vue
- [x] Auth (API + UI): đăng ký, đăng nhập, refresh/đăng xuất, giới hạn đăng nhập sai, hồ sơ, cài đặt (API), đổi mật khẩu, xóa tài khoản (API)
  - Còn lại (làm cùng các bước sau): onboarding 3 bước (UserFlow §2), UI xóa tài khoản
- [x] Task CRUD (API + UI): thêm/sửa/xóa (xóa mềm), chuyển trạng thái theo quy tắc, phát hiện sửa đồng thời, lọc/tìm/sắp xếp/phân trang, tick hoàn thành có hoàn tác, mở task theo đường dẫn `/tasks/:id`, phím tắt N
- [x] Dashboard: thẻ số liệu (quá hạn dẫn tới danh sách đã lọc), danh sách hôm nay và sắp tới, biểu đồ hoàn thành 7 ngày (có chú thích, dạng bảng), tick hoàn thành ngay trên trang
- [x] Reminder engine: lời nhắc trước hạn/vào lúc cụ thể (tối đa 5), nhắc mặc định theo cài đặt, tự tính lại khi đổi hạn và hủy khi task đóng, giờ yên lặng (kể cả qua đêm), job gửi an toàn khi chạy nhiều máy chủ (`SKIP LOCKED`), thử lại 1/5/15 phút, khôi phục khi máy chủ chết giữa chừng, nhật ký gửi; UI: chọn nhắc khi tạo việc, quản lý lời nhắc trong bảng sửa, cài đặt nhắc mặc định/giờ yên lặng/giờ và ngày làm việc
  - Chưa có kênh gửi thật: lời nhắc đến giờ được đánh dấu "Chưa gửi được" (`NO_CHANNEL`) cho tới khi có Telegram bot
- [ ] Telegram bot
- [ ] Deploy staging

| Tuần | Công việc |
|------|-----------|
| 1 | Khởi tạo repo, git, CI (GitHub Actions), Docker Compose · Khung backend: bảo mật, xử lý lỗi, Flyway migration Phase 1 · Khung frontend: router, layout, i18n, API client · Auth (API + UI) · Task CRUD API |
| 2 | Task UI · Dashboard · Reminder engine · Telegram bot (liên kết, gửi tin, nút bấm) · E2E test · Deploy staging |

**Tính năng:**
- [ ] Authentication: FR-AUTH-01 → 06
- [ ] CRUD Tasks: FR-TASK-01 → 06
- [ ] Dashboard: FR-DASH-01 → 04
- [ ] Reminder: FR-REM-01 → 06
- [ ] Telegram Notification: FR-TG-01 → 05

**Tiêu chí hoàn thành:**
- Tất cả yêu cầu **Must** đạt tiêu chí chấp nhận (US-01 → US-04).
- Test coverage ≥ 80%; có E2E cho luồng: đăng ký → tạo task có reminder → nhận nhắc (bot giả lập) → hoàn thành.
- Độ trễ gửi reminder p95 < 60 giây trên staging.
- Đã deploy staging; tài liệu API (OpenAPI) khớp với code.

**Rủi ro:** 2 tuần khá chặt cho toàn bộ phạm vi cộng yêu cầu coverage 80% và E2E. Nếu trễ, lùi theo thứ tự: FR-DASH-04 (biểu đồ) → FR-TG-05 → FR-TG-03 (nút bấm) → FR-REM-06 (snooze).

---

## Phase 2 — AI & Báo cáo (2 tuần)

**Mục tiêu:** AI giúp lập kế hoạch buổi sáng và viết báo cáo cuối ngày; có số liệu năng suất cơ bản.

**Tính năng:**
- [ ] AI Planning (tên cũ "GPT Planning", đổi tên vì dùng lớp trừu tượng để có thể đổi nhà cung cấp AI): FR-AI-01 → 06
- [ ] Daily Report: FR-RPT-01 → 04
- [ ] Analytics: FR-ANL-01 → 04
- [ ] Tags: FR-TASK-07
- [ ] Quên mật khẩu qua email: FR-AUTH-07 (Could)

**Cần chuẩn bị trước:** API key OpenAI và ngân sách hằng tháng · Định mức quota/người dùng · Nội dung màn hình đồng ý chia sẻ dữ liệu với AI · Dịch vụ gửi email.

**Tiêu chí hoàn thành:** Kế hoạch AI p95 < 15 giây · Quota và ghi log chi phí hoạt động · Chạy bộ đánh giá prompt (khoảng 20 bộ dữ liệu mẫu) đạt chất lượng chấp nhận được · Coverage ≥ 80%.

---

## Phase 3 — Tích hợp (3 tuần)

**Mục tiêu:** Task và lịch nằm chung một chỗ. Lịch là **tùy chọn**: người dùng tự chọn Google Calendar, Outlook Calendar, cả hai, hoặc không dùng lịch.

| Tuần | Công việc |
|------|-----------|
| 1 | Module `integration`: OAuth2 + PKCE, mã hóa token, interface `CalendarProvider` · `GoogleCalendarProvider` · Màn hình Tích hợp |
| 2 | `OutlookCalendarProvider` · Chọn lịch đồng bộ · Trang Lịch (task + sự kiện) · AI Planning dùng lịch bận |
| 3 | Đẩy task lên lịch (FR-CAL-04, 05) · Outlook email → task · Webhook/polling ổn định · Test, deploy |

**Tính năng:**
- [ ] Calendar Sync (Google + Outlook): FR-CAL-01 → 05
- [ ] Outlook Integration (email → task): FR-OUT-01 → 03
- [ ] Đăng nhập bằng Microsoft/Google: FR-AUTH-08 (Could)

**Cần chuẩn bị trước (nên làm sớm, ngay từ Phase 2):**
- Đăng ký ứng dụng trên Microsoft Entra ID (App Registration), loại "tài khoản công ty và tài khoản Microsoft cá nhân".
- Tạo Google Cloud project và cấu hình OAuth consent screen. Các scope Calendar cần **Google xác minh ứng dụng**, quá trình này có thể mất vài tuần.

**Tiêu chí hoàn thành:** Kết nối/ngắt kết nối ổn định với cả hai nhà cung cấp · Ứng dụng hoạt động bình thường khi không kết nối lịch · Đồng bộ lịch trễ ≤ 15 phút · Token bên thứ ba được mã hóa · Không tạo task trùng từ cùng một email.

---

## Phase 4 — AI nâng cao (4 tuần)

**Mục tiêu:** Trợ lý chủ động, sắp xếp thời gian thay cho người dùng.

**Phụ thuộc:** Dữ liệu lịch của Phase 3 (Smart Scheduling); dữ liệu lịch sử ≥ 4 tuần (Productivity Analysis).

**Tính năng:**
- [ ] Voice Assistant: FR-VOICE-01 → 02
- [ ] AI Productivity Analysis: FR-PROD-01
- [ ] Smart Scheduling: FR-SCH-01 → 02

**Tiêu chí hoàn thành:** Nhận diện giọng nói tiếng Việt đủ dùng cho câu lệnh tạo task (kiểm thử với bộ mẫu) · Lịch đề xuất không trùng sự kiện bận · Mọi hành động do AI đề xuất đều cần người dùng xác nhận.

---

## Phase 5 — Mobile app (3–4 tuần)

**Công nghệ (đã chốt):** Ionic Vue + Capacitor, dùng lại code và kiến thức Vue (xem [Tech Stack §4](TechStack.md#4-mobile-phase-5)).

**Thời điểm:** mặc định làm sau Phase 4. Nếu muốn có app sớm, có thể đưa lên ngay sau Phase 2 vì API cốt lõi đã ổn định. Trong lúc chưa có app, Telegram và web responsive đáp ứng nhu cầu dùng trên điện thoại.

| Tuần | Công việc |
|------|-----------|
| 1 | Chuyển repo sang pnpm workspace, tách `packages/shared` · Khung app Ionic Vue · Đăng nhập (secure storage) |
| 2 | Dashboard, danh sách/tạo/sửa task · Push notification (FCM/APNs, `POST /devices`) |
| 3 | Nút Hoàn thành/Hoãn trên thông báo · Voice input · Kiểm thử trên thiết bị thật |
| 4 (dự phòng) | Sửa lỗi, chuẩn bị store listing, nộp App Store / Google Play |

**Tính năng:** FR-MOB-01 → 03.

**Cần chuẩn bị trước:** Tài khoản Apple Developer (phí hằng năm) và Google Play Console · Firebase project cho FCM · Máy Mac để build iOS.

---

## Backlog (chưa xếp lịch)

- Task lặp lại (FR-TASK-08), subtask/checklist (FR-TASK-09), nhóm task theo dự án.
- Tích hợp Microsoft Teams (nhận thông báo, tạo task từ tin nhắn): đã bỏ khỏi Phase 3, có thể làm lại sau.
- Thêm nhà cung cấp lịch: iCloud / CalDAV.
- Kênh thông báo khác: Zalo, Slack.
- PWA / chế độ offline.
- Browser extension để tạo task nhanh.
- Bảng quản trị (admin) và thống kê hệ thống.

**Không làm:** tính năng nhóm (chia sẻ task, giao việc, workspace chung), vì đây là sản phẩm cá nhân.

---

## Theo dõi tiến độ

| Mốc | Điều kiện | Ngày dự kiến |
|-----|-----------|--------------|
| M1 — MVP trên staging | Đạt tiêu chí Phase 1 | Bắt đầu + 2 tuần |
| M2 — MVP production | Có người dùng thử, không còn lỗi nghiêm trọng | M1 + vài ngày |
| M3 — AI release | Đạt tiêu chí Phase 2 | M1 + 2 tuần |
| M4 — Integrations release | Đạt tiêu chí Phase 3 | M3 + 3 tuần |
| M5 — AI nâng cao | Đạt tiêu chí Phase 4 | M4 + 4 tuần |
| M6 — Mobile trên store | Đạt tiêu chí Phase 5, app được duyệt | M5 + 3–4 tuần |

Cập nhật bảng này và các checkbox ở trên khi bắt đầu và kết thúc mỗi phase.
