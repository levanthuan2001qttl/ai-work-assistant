# Product Requirements Document (PRD)

> **Sản phẩm:** AI Work Assistant · **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01
> Các quyết định đã chốt và câu hỏi còn mở: xem [mục 10](#10-quyết-định--câu-hỏi-mở).

---

## 1. Tổng quan

AI Work Assistant là trợ lý công việc **cá nhân** cho người đi làm: ghi nhận và quản lý task tại một nơi, nhắc việc đúng lúc qua kênh người dùng hay dùng (Telegram), dùng AI để lập kế hoạch ngày, viết báo cáo cuối ngày và phân tích năng suất. Ở các giai đoạn sau, sản phẩm tích hợp lịch (Google Calendar hoặc Outlook, do người dùng chọn), email Outlook, trợ lý giọng nói và ứng dụng di động.

## 2. Vấn đề cần giải quyết

| # | Vấn đề | Hệ quả |
|---|--------|--------|
| P1 | Task nằm rải rác: email, tin nhắn, sổ tay, trong đầu | Bỏ sót việc, khó nhìn tổng thể |
| P2 | Không có nhắc nhở ở kênh hay dùng | Trễ deadline |
| P3 | Mỗi sáng mất thời gian sắp xếp thứ tự ưu tiên | Bắt đầu ngày chậm, làm việc theo cảm tính |
| P4 | Viết báo cáo cuối ngày/tuần thủ công | Tốn 10–20 phút mỗi ngày |
| P5 | Không có số liệu về cách mình dùng thời gian | Không biết cải thiện ở đâu |

## 3. Mục tiêu & chỉ số thành công

| Mục tiêu | Chỉ số (KPI) | Ngưỡng mục tiêu |
|----------|--------------|-----------------|
| G1. Một nơi duy nhất để quản lý task | Người dùng hoạt động tạo ≥ 5 task/tuần | ≥ 70% người dùng hoạt động |
| G2. Không lỡ deadline | Reminder được gửi trong vòng 60 giây so với giờ hẹn | ≥ 99% reminder |
| G3. Lập kế hoạch nhanh hơn | Tỉ lệ kế hoạch AI được người dùng "Áp dụng" | ≥ 50% |
| G4. Báo cáo ngày tự động | Thời gian người dùng chỉnh sửa báo cáo AI tạo | < 2 phút |
| G5. Hoàn thành việc đúng hạn | Tỉ lệ task hoàn thành trước hạn (so với tháng đầu) | Tăng ≥ 15% sau 2 tháng |

## 4. Người dùng mục tiêu

**Persona chính — "Nhân viên văn phòng/IT bận rộn"**
- Dùng lịch Outlook (Microsoft 365) hoặc Google Calendar, nhiều việc song song.
- Dùng Telegram cá nhân hằng ngày trên điện thoại.
- Cần: nhắc việc chủ động, kế hoạch ngày rõ ràng, báo cáo nhanh cho quản lý.

**Persona phụ — "Freelancer"**
- Tự quản lý công việc của bản thân, làm việc với nhiều khách hàng.
- Cần: nhìn tổng quan khối lượng việc, thống kê năng suất.

> **Đã chốt:** Đây là sản phẩm **cá nhân**: mỗi tài khoản có không gian task riêng. Không phát triển tính năng nhóm, chia sẻ hay giao việc.

## 5. Phạm vi

### 5.1 Trong phạm vi (theo phase — chi tiết ở [Roadmap](Roadmap.md))

| Phase | Nội dung |
|-------|----------|
| Phase 1 — MVP | Authentication, CRUD Task, Dashboard, Reminder, Telegram Notification |
| Phase 2 | AI Planning, Daily Report, Analytics, Tags |
| Phase 3 | Calendar Sync (Google Calendar và/hoặc Outlook Calendar, người dùng tự chọn), Outlook Integration (email → task) |
| Phase 4 | Voice Assistant, AI Productivity Analysis, Smart Scheduling |
| Phase 5 | Mobile app iOS/Android (Ionic Vue + Capacitor) |

### 5.2 Ngoài phạm vi
- Làm việc nhóm (chia sẻ task, giao việc, workspace chung): **không thuộc định hướng sản phẩm**.
- Tích hợp Microsoft Teams: đã bỏ khỏi roadmap, chuyển vào Backlog.
- Thanh toán / gói trả phí.
- Ứng dụng desktop, browser extension.
- Kênh thông báo khác: Zalo, Slack, SMS.
- Chế độ offline hoàn chỉnh.

## 6. Yêu cầu chức năng

Mức ưu tiên theo MoSCoW: **Must** (bắt buộc trong phase), **Should** (nên có, có thể lùi), **Could** (có thì tốt).

### 6.1 Phase 1 — MVP

#### Authentication (AUTH)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-AUTH-01 | Đăng ký bằng email + mật khẩu (8–64 ký tự, có cả chữ và số); email không phân biệt hoa thường | Must |
| FR-AUTH-02 | Đăng nhập, nhận access token (15 phút) + refresh token (30 ngày) | Must |
| FR-AUTH-03 | Làm mới token (xoay vòng refresh token), đăng xuất (thu hồi refresh token) | Must |
| FR-AUTH-04 | Xem/cập nhật hồ sơ: họ tên, múi giờ (mặc định `Asia/Ho_Chi_Minh`), ngôn ngữ (vi/en) | Must |
| FR-AUTH-05 | Đổi mật khẩu (thu hồi các phiên khác) | Should |
| FR-AUTH-06 | Giới hạn đăng nhập sai: tối đa 5 lần/phút theo IP + email | Must |
| FR-AUTH-07 | Quên mật khẩu qua email | Could (Phase 2) |
| FR-AUTH-08 | Đăng nhập bằng Microsoft / Google (OAuth2) | Could (Phase 3) |

#### Task (TASK)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-TASK-01 | Tạo task: `title` (bắt buộc, ≤ 200 ký tự), `description` (≤ 5000), `priority` (LOW/MEDIUM/HIGH/URGENT, mặc định MEDIUM), `dueAt` (tùy chọn), `estimatedMinutes` (tùy chọn) | Must |
| FR-TASK-02 | Danh sách task: lọc theo trạng thái, độ ưu tiên, khoảng hạn, quá hạn; tìm theo từ khóa trong tiêu đề; sắp xếp; phân trang | Must |
| FR-TASK-03 | Xem chi tiết và chỉnh sửa task; phát hiện xung đột khi hai nơi cùng sửa (optimistic locking) | Must |
| FR-TASK-04 | Đổi trạng thái theo quy tắc chuyển trạng thái ([API](API.md#quy-tắc-chuyển-trạng-thái-task)); tự ghi `completedAt` khi DONE | Must |
| FR-TASK-05 | Xóa task (soft delete), hủy các reminder chưa gửi | Must |
| FR-TASK-06 | Task quá hạn được làm nổi bật trên mọi màn hình | Must |
| FR-TASK-07 | Gắn tag cho task, lọc theo tag | Should (Phase 2) |
| FR-TASK-08 | Task lặp lại (hằng ngày/tuần/tháng) | Could (Backlog) |
| FR-TASK-09 | Subtask / checklist | Could (Backlog) |

#### Dashboard (DASH)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-DASH-01 | Thẻ thống kê: số task theo trạng thái, số task quá hạn, đến hạn hôm nay, hoàn thành trong 7 ngày | Must |
| FR-DASH-02 | Danh sách "Hôm nay": task quá hạn + đến hạn hôm nay (theo múi giờ người dùng), đánh dấu hoàn thành nhanh | Must |
| FR-DASH-03 | Danh sách "Sắp tới": task đến hạn trong 7 ngày tới | Should |
| FR-DASH-04 | Biểu đồ số task hoàn thành theo ngày (7 ngày gần nhất) | Should |

#### Reminder (REM)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-REM-01 | Đặt tối đa 5 reminder cho mỗi task: thời điểm cụ thể (ABSOLUTE) hoặc trước hạn X phút (BEFORE_DUE) | Must |
| FR-REM-02 | Tự tạo reminder mặc định "trước hạn N phút" theo cài đặt người dùng khi task có hạn | Should |
| FR-REM-03 | Task chuyển DONE/CANCELLED hoặc bị xóa → hủy reminder chưa gửi | Must |
| FR-REM-04 | Đổi hạn task → tính lại các reminder BEFORE_DUE chưa gửi | Must |
| FR-REM-05 | Reminder được gửi trễ không quá 60 giây; lỗi gửi thì thử lại tối đa 3 lần (backoff 1 → 5 → 15 phút) | Must |
| FR-REM-06 | Hoãn (snooze) 10 phút / 1 giờ từ tin nhắn Telegram | Should |
| FR-REM-07 | Giờ yên lặng (quiet hours): reminder rơi vào khung này được dời tới cuối khung | Could |

#### Telegram Notification (TG)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-TG-01 | Liên kết Telegram qua deep link `https://t.me/<bot_username>?start=<code>`; code dùng một lần, hết hạn sau 10 phút | Must |
| FR-TG-02 | Tin nhắn reminder gồm: tiêu đề task, hạn, độ ưu tiên, link mở task trên web | Must |
| FR-TG-03 | Nút bấm trong tin nhắn: "Hoàn thành", "Nhắc lại sau 10 phút", "Nhắc lại sau 1 giờ" | Should |
| FR-TG-04 | Hủy liên kết từ web hoặc gửi lệnh `/stop` cho bot | Must |
| FR-TG-05 | Bật/tắt thông báo Telegram mà không hủy liên kết | Should |
| FR-TG-06 | Lệnh bot: `/today` (task hôm nay), `/add <tiêu đề>` (tạo nhanh task) | Could |

### 6.2 Phase 2 — AI & Báo cáo

#### AI Planning (AI) — tên cũ trong Roadmap: "GPT Planning"
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-AI-01 | Tạo kế hoạch ngày: AI dùng các task chưa xong (ưu tiên, hạn, thời lượng ước tính) và giờ làm việc của người dùng để đề xuất thứ tự + khung giờ, kèm lý do ngắn cho từng mục | Must |
| FR-AI-02 | Người dùng chỉnh sửa (đổi thứ tự, bỏ mục) rồi "Áp dụng" kế hoạch → cập nhật `startAt` của task | Must |
| FR-AI-03 | Người dùng phải đồng ý (opt-in) chia sẻ dữ liệu task với nhà cung cấp AI trước lần dùng đầu tiên | Must |
| FR-AI-04 | Giới hạn số lần gọi AI theo người dùng/ngày; ghi log token và chi phí | Must |
| FR-AI-05 | Tạo task từ câu tự nhiên ("Thứ 6 gửi báo cáo cho sếp lúc 3h chiều") → AI trích xuất tiêu đề, hạn, độ ưu tiên; người dùng xác nhận trước khi lưu | Should |
| FR-AI-06 | Gửi kế hoạch qua Telegram vào giờ cấu hình mỗi sáng ngày làm việc | Should |

#### Daily Report (RPT)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-RPT-01 | Tự tạo bản nháp báo cáo cuối ngày: việc đã xong, đang làm, bị trễ, dự kiến ngày mai (AI tóm tắt) | Must |
| FR-RPT-02 | Xem, chỉnh sửa (Markdown), sao chép báo cáo | Must |
| FR-RPT-03 | Gửi báo cáo qua Telegram vào giờ cấu hình | Should |
| FR-RPT-04 | Lịch sử báo cáo theo ngày | Should |

#### Analytics (ANL)
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-ANL-01 | Số task tạo / hoàn thành theo ngày, tuần, tháng | Must |
| FR-ANL-02 | Tỉ lệ hoàn thành đúng hạn, số task trễ | Must |
| FR-ANL-03 | Phân bổ task theo độ ưu tiên và tag | Should |
| FR-ANL-04 | So sánh thời lượng ước tính với thời gian thực tế (từ lúc IN_PROGRESS đến DONE) | Could |

### 6.3 Phase 3 — Tích hợp

#### Calendar Sync (CAL): lịch là tùy chọn, người dùng tự chọn nhà cung cấp

Ứng dụng hoạt động đầy đủ khi **không** kết nối lịch. Khi muốn, người dùng chọn kết nối **Google Calendar**, **Outlook Calendar** (Microsoft 365 hoặc Outlook.com), hoặc cả hai. Các tính năng dùng lịch (AI Planning, Smart Scheduling) dùng dữ liệu từ mọi lịch đã kết nối.

| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-CAL-01 | Kết nối / ngắt kết nối Google Calendar hoặc Outlook Calendar (OAuth2); có thể kết nối nhiều tài khoản | Must |
| FR-CAL-02 | Chọn những lịch con được đồng bộ (ví dụ: chỉ lịch "Công việc", bỏ lịch "Sinh nhật") | Must |
| FR-CAL-03 | Đọc sự kiện (thời gian bận/rảnh và tiêu đề) để hiển thị cùng task trên trang Lịch và để AI không xếp việc trùng lịch họp | Must |
| FR-CAL-04 | Đẩy task có giờ bắt đầu lên lịch dưới dạng sự kiện (một chiều app → lịch); người dùng chọn lịch mặc định để đẩy | Should |
| FR-CAL-05 | Khi sửa hoặc xóa task đã đẩy lên lịch → cập nhật hoặc xóa sự kiện tương ứng | Should |

#### Outlook Integration (OUT): email → task
| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-OUT-01 | Tạo task từ email được gắn cờ (flagged) trong Outlook; dùng chung kết nối Microsoft với FR-CAL-01 | Must |
| FR-OUT-02 | Task tạo từ email có link mở lại email gốc | Should |
| FR-OUT-03 | Hoàn thành task → gỡ cờ email (đồng bộ ngược) | Could |

> Rủi ro: tài khoản Microsoft 365 **của công ty** có thể bị quản trị viên chặn cấp quyền cho ứng dụng bên ngoài (cần admin consent). Tài khoản cá nhân (Outlook.com) không bị ảnh hưởng.

### 6.4 Phase 4 — AI nâng cao

| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-VOICE-01 | Ra lệnh bằng giọng nói (web, mobile, hoặc voice message Telegram) → speech-to-text → tạo/cập nhật task sau khi người dùng xác nhận; hỗ trợ tiếng Việt và tiếng Anh | Must |
| FR-VOICE-02 | Hỏi đáp bằng giọng nói ("Hôm nay tôi có việc gì?"), trả lời bằng văn bản, đọc to (TTS) tùy chọn | Should |
| FR-PROD-01 | Báo cáo năng suất tuần do AI viết: xu hướng, khung giờ làm hiệu quả, loại việc hay bị trễ, gợi ý cải thiện | Must |
| FR-SCH-01 | Smart Scheduling: tự xếp task vào khoảng trống trên lịch dựa trên ưu tiên, hạn, thời lượng, giờ làm việc | Must |
| FR-SCH-02 | Khi có cuộc họp mới hoặc task trễ → đề xuất xếp lại lịch, người dùng xác nhận | Should |

### 6.5 Phase 5 — Mobile app

Công nghệ: **Ionic Vue + Capacitor** (dùng lại code và kiến thức Vue của web). Xem [Tech Stack §4](TechStack.md#4-mobile-phase-5).

| ID | Yêu cầu | Ưu tiên |
|----|---------|---------|
| FR-MOB-01 | Ứng dụng iOS/Android: đăng nhập, dashboard, xem/tạo/sửa task | Must |
| FR-MOB-02 | Push notification (FCM/APNs) như một kênh thông báo, cùng nút Hoàn thành/Hoãn | Must |
| FR-MOB-03 | Nhập task bằng giọng nói | Should |

## 7. User stories & tiêu chí chấp nhận (MVP)

**US-01 — Đăng ký**
Là người dùng mới, tôi muốn đăng ký bằng email để bắt đầu quản lý công việc.
- Khi tôi nhập email hợp lệ chưa được dùng và mật khẩu đúng quy tắc, thì tài khoản được tạo và tôi được đăng nhập ngay.
- Khi email đã tồn tại, thì tôi thấy thông báo "Email đã được sử dụng" kèm link đăng nhập.
- Múi giờ được tự nhận từ trình duyệt và có thể đổi ở bước onboarding.

**US-02 — Tạo task có nhắc việc**
Là người dùng, tôi muốn tạo task có hạn và được nhắc trước để không quên.
- Khi tôi tạo task có hạn 15:00 và chọn "nhắc trước 30 phút", thì hệ thống lưu reminder lúc 14:30 theo múi giờ của tôi.
- Khi tôi đặt thời điểm nhắc ở quá khứ, thì form báo lỗi và không lưu.
- Khi tôi đổi hạn sang 16:00, thì reminder tự dời sang 15:30.

**US-03 — Nhận nhắc việc trên Telegram**
Là người dùng đã liên kết Telegram, tôi muốn nhận nhắc việc và xử lý ngay trên Telegram.
- Khi tới 14:30, thì tôi nhận tin nhắn trong vòng 60 giây, gồm tiêu đề, hạn, độ ưu tiên và các nút bấm.
- Khi tôi bấm "Hoàn thành", thì task chuyển DONE và tin nhắn được sửa thành "Đã hoàn thành lúc HH:mm".
- Khi tôi bấm "Nhắc lại sau 10 phút", thì tôi nhận lại reminder sau 10 phút.
- Khi task đã bị xóa trước giờ nhắc, thì tôi không nhận reminder.

**US-04 — Xem tổng quan trong ngày**
Là người dùng, tôi muốn mở app là thấy ngay việc cần làm hôm nay.
- Khi tôi mở Dashboard, thì tôi thấy các thẻ thống kê và danh sách "Hôm nay" (quá hạn hiển thị trước, màu đỏ).
- Khi tôi tick một task trong danh sách, thì task chuyển DONE, số liệu cập nhật, và tôi có 5 giây để hoàn tác.

## 8. Yêu cầu phi chức năng

| Nhóm | Yêu cầu |
|------|---------|
| Hiệu năng | API p95 < 300 ms (trừ các API gọi AI); Dashboard hiển thị < 2 giây; kế hoạch AI p95 < 15 giây, có trạng thái loading |
| Độ tin cậy | Uptime ≥ 99.5%; reminder không bị mất khi restart server (lưu trong DB) |
| Bảo mật | HTTPS bắt buộc; mật khẩu băm BCrypt; refresh token lưu dạng hash; OAuth token của bên thứ ba mã hóa AES-256-GCM; tuân thủ OWASP Top 10; mọi dữ liệu lọc theo chủ sở hữu |
| Quyền riêng tư | Chỉ gửi dữ liệu tới AI khi người dùng đã opt-in; gửi tối thiểu trường cần thiết; người dùng xóa được tài khoản và toàn bộ dữ liệu |
| Thời gian | Lưu UTC; hiển thị và tính "hôm nay" theo múi giờ người dùng |
| Đa ngôn ngữ | Tiếng Việt (mặc định), tiếng Anh |
| Giao diện | Responsive từ 360px; hỗ trợ dark mode (Should); WCAG 2.1 AA cơ bản |
| Vận hành | Log có traceId; health check; metric cho độ trễ reminder, lỗi gửi thông báo, chi phí AI |
| Chất lượng | Test coverage ≥ 80% (xem [Coding Standards](CodingStandards.md)) |

## 9. Giả định & ràng buộc

- Sản phẩm cá nhân: dữ liệu của mỗi tài khoản tách biệt hoàn toàn, không có chia sẻ.
- Người dùng đã có tài khoản Telegram; Telegram là kênh thông báo duy nhất của MVP. Push notification có từ Phase 5.
- AI dùng OpenAI (GPT) qua một lớp trừu tượng để có thể đổi nhà cung cấp; chi phí AI do chủ dự án chi trả, cần quota.
- Ứng dụng chạy trên 1 server (VPS) ở giai đoạn đầu.
- Đội ngũ nhỏ (1–2 dev), nên ưu tiên kiến trúc đơn giản: modular monolith.

## 10. Quyết định & câu hỏi mở

### Đã chốt (2026-12-01)

| # | Chủ đề | Quyết định |
|---|--------|-----------|
| D1 | Đối tượng | Sản phẩm cá nhân, không có tính năng nhóm |
| D2 | Mobile | Ionic Vue + Capacitor (Phase 5) |
| D3 | Cơ sở dữ liệu | PostgreSQL + Spring Data JPA (truy vấn phức tạp dùng SQL thuần), xem [Database](Database.md#lựa-chọn-csdl) |
| D4 | Lịch | Tùy chọn: hỗ trợ cả Google Calendar và Outlook Calendar, người dùng tự chọn kết nối |
| D5 | Microsoft Teams | Không làm, chuyển vào Backlog |

### Còn mở

| # | Câu hỏi | Ảnh hưởng |
|---|---------|-----------|
| Q1 | Chỉ dùng OpenAI hay cần hỗ trợ nhiều nhà cung cấp AI (Claude, Gemini…)? Thiết kế hiện tại đã cho phép đổi | Cấu hình module AI |
| Q2 | Có kế hoạch thu phí không? | Kiến trúc quota, billing |
| Q3 | Môi trường triển khai: VPS hay cloud nào? | Deployment, chi phí |
