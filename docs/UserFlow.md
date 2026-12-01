# User Flow

> **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01
> Liên quan: [PRD](PRD.md) · [API](API.md)

---

## 1. Sơ đồ màn hình (Sitemap)

```mermaid
flowchart TD
    subgraph Public["Chưa đăng nhập"]
        login["/login"]
        register["/register"]
        forgot["/forgot-password<br/>(Phase 2)"]
    end

    subgraph App["Đã đăng nhập (AppLayout)"]
        onboarding["/onboarding"]
        dashboard["/dashboard<br/>(trang chủ)"]
        tasks["/tasks"]
        taskDetail["/tasks/:id<br/>(drawer)"]
        plan["/plan<br/>(Phase 2)"]
        reports["/reports<br/>(Phase 2)"]
        analytics["/analytics<br/>(Phase 2)"]
        calendar["/calendar<br/>(Phase 3)"]
        settings["/settings"]
    end

    subgraph SettingsGroup["Cài đặt"]
        profile["/settings/profile"]
        notifications["/settings/notifications<br/>(Telegram)"]
        ai["/settings/ai<br/>(Phase 2)"]
        integrations["/settings/integrations<br/>(Phase 3)"]
    end

    login --> dashboard
    register --> onboarding --> dashboard
    dashboard --> tasks --> taskDetail
    dashboard --> plan
    settings --> profile
    settings --> notifications
    settings --> ai
    settings --> integrations
```

Điều hướng chính (sidebar trên desktop, bottom bar trên mobile): **Dashboard · Tasks · Kế hoạch · Báo cáo · Cài đặt**. Mục của phase chưa phát hành thì ẩn.

## 2. Flow 1 — Đăng ký & Onboarding (Phase 1)

```mermaid
flowchart TD
    A["Mở ứng dụng"] --> B{"Đã đăng nhập?"}
    B -->|"Có"| D["Dashboard"]
    B -->|"Không"| C["/login"]
    C -->|"Chưa có tài khoản"| R["/register<br/>email, mật khẩu, họ tên"]
    R --> V{"Hợp lệ?"}
    V -->|"Không"| R1["Hiện lỗi ngay dưới trường"] --> R
    V -->|"Email đã tồn tại"| R2["Thông báo + link Đăng nhập"] --> C
    V -->|"Có"| O1["Onboarding bước 1<br/>Xác nhận múi giờ (tự nhận từ trình duyệt)"]
    O1 --> O2["Bước 2<br/>Kết nối Telegram"]
    O2 -->|"Bỏ qua"| O3
    O2 -->|"Kết nối"| TG["Flow 4"] --> O3["Bước 3<br/>Tạo task đầu tiên"]
    O3 -->|"Tạo hoặc bỏ qua"| D
```

- Múi giờ tự nhận qua `Intl.DateTimeFormat().resolvedOptions().timeZone`.
- Onboarding có thể bỏ qua toàn bộ; Dashboard hiển thị checklist "Bắt đầu" cho tới khi người dùng hoàn tất.
- Mật khẩu: có hướng dẫn quy tắc ngay dưới trường và nút hiện/ẩn mật khẩu.

## 3. Flow 2 — Đăng nhập & duy trì phiên (Phase 1)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant W as Web App
    participant A as API

    U->>W: Nhập email, mật khẩu
    W->>A: POST /auth/login
    A-->>W: accessToken + cookie refresh_token
    W->>W: Lưu accessToken trong bộ nhớ, vào trang redirect hoặc Dashboard
    Note over W,A: Khi access token hết hạn sau 15 phút
    W->>A: GET /tasks
    A-->>W: 401 TOKEN_EXPIRED
    W->>A: POST /auth/refresh (cookie)
    alt refresh thành công
        A-->>W: accessToken mới
        W->>A: Gửi lại GET /tasks
    else refresh thất bại
        W->>U: Chuyển về /login?redirect=/tasks
    end
```

- Tải lại trang (F5): gọi `/auth/refresh` trước khi render trang cần đăng nhập, trong lúc đó hiện màn hình chờ.
- Sai mật khẩu nhiều lần (429): hiện thời gian chờ còn lại.

## 4. Flow 3 — Tạo task có reminder (Phase 1)

```mermaid
flowchart TD
    A["Bấm '+ Task' (phím tắt N)"] --> B["Form tạo task"]
    B --> C["Nhập tiêu đề (bắt buộc), mô tả, ưu tiên, hạn, thời lượng"]
    C --> D{"Có hạn?"}
    D -->|"Có"| E["Tự gợi ý reminder 'trước N phút'<br/>theo cài đặt"]
    D -->|"Không"| F["Có thể thêm reminder giờ cụ thể"]
    E --> G["Bấm Lưu"]
    F --> G
    G --> H{"Hợp lệ?"}
    H -->|"Không"| B
    H -->|"Có"| I["POST /tasks → toast 'Đã tạo task'<br/>task xuất hiện trong danh sách"]
    I --> J{"Có reminder nhưng chưa kết nối Telegram?"}
    J -->|"Có"| K["Banner: 'Kết nối Telegram để nhận nhắc việc'"]
    J -->|"Không"| L["Xong"]
```

- Chọn hạn nhanh: "Hôm nay 17:00", "Ngày mai 9:00", "Thứ Hai tới", hoặc chọn trên lịch.
- Lỗi phía client: tiêu đề trống, thời điểm nhắc ở quá khứ, quá 5 reminder.
- Sửa task: mở drawer `/tasks/:id`. Nếu gặp `409 VERSION_CONFLICT` → hộp thoại "Task đã được cập nhật ở nơi khác" với 2 lựa chọn: tải lại hoặc ghi đè.

## 5. Flow 4 — Kết nối Telegram (Phase 1)

1. Người dùng vào **Cài đặt → Thông báo** (hoặc bước 2 của onboarding), bấm **"Kết nối Telegram"**.
2. Web gọi `POST /integrations/telegram/link`, mở deep link trong tab mới và hiện mã QR (cho trường hợp mở web trên máy tính).
3. Người dùng bấm **Start** trong bot.
4. Web gọi lại `GET /integrations/telegram` mỗi 2 giây (tối đa 10 phút). Khi `linked = true` → hiện "Đã kết nối với @username".
5. Bot gửi tin nhắn chào và gửi thử một thông báo mẫu.

Trường hợp lỗi:
| Tình huống | Xử lý |
|------------|-------|
| Code hết hạn (quá 10 phút) | Bot trả lời "Liên kết đã hết hạn, hãy tạo lại trên web"; web hiện nút "Tạo lại link" |
| Chat Telegram đã gắn với tài khoản khác | Bot báo lỗi; người dùng phải hủy liên kết ở tài khoản cũ |
| Người dùng chặn bot | Lần gửi tiếp theo nhận lỗi 403 từ Telegram → tự tắt kênh, hiện cảnh báo trên web |

Sơ đồ tuần tự: xem [Architecture §4.2](Architecture.md#42-liên-kết-telegram-phase-1).

## 6. Flow 5 — Nhận reminder & xử lý trên Telegram (Phase 1)

Tin nhắn mẫu:

```text
⏰ Nhắc việc: Gửi báo cáo tuần
🔴 Ưu tiên: Cao · Hạn: 15:00 hôm nay (còn 30 phút)

[✅ Hoàn thành]  [⏰ 10 phút]  [⏰ 1 giờ]
[🔗 Mở trên web]
```

```mermaid
flowchart TD
    A["Đến giờ nhắc"] --> B{"Task còn mở và kênh đang bật?"}
    B -->|"Không"| X["Hủy reminder, không gửi"]
    B -->|"Có"| Q{"Đang trong giờ yên lặng?"}
    Q -->|"Có"| Q1["Dời tới cuối giờ yên lặng"]
    Q -->|"Không"| C["Gửi tin nhắn Telegram"]
    C --> D{"Người dùng bấm"}
    D -->|"Hoàn thành"| E["Task → DONE<br/>sửa tin nhắn: 'Đã hoàn thành lúc 14:32'"]
    D -->|"10 phút / 1 giờ"| F["Tạo reminder mới<br/>sửa tin nhắn: 'Sẽ nhắc lại lúc 14:40'"]
    D -->|"Mở trên web"| G["Mở /tasks/:id"]
    D -->|"Không làm gì"| H["Không gửi thêm (trừ khi còn reminder khác)"]
```

Trường hợp đặc biệt: task đã bị xóa hoặc đã xong trước khi bấm nút → bot trả lời "Task này không còn mở" và sửa lại tin nhắn.

## 7. Flow 6 — Làm việc hằng ngày với Dashboard (Phase 1)

Bố cục Dashboard:
1. **Thẻ thống kê:** Cần làm · Đang làm · Quá hạn (đỏ) · Hôm nay.
2. **Hôm nay:** task quá hạn (đầu danh sách) + task đến hạn hôm nay; có checkbox để hoàn thành nhanh.
3. **Sắp tới:** 7 ngày tới, nhóm theo ngày.
4. **Biểu đồ:** số task hoàn thành 7 ngày gần nhất.

Thao tác:
- Tick checkbox → cập nhật giao diện ngay (optimistic) → toast "Đã hoàn thành · Hoàn tác" trong 5 giây.
- Bấm vào thẻ "Quá hạn" → chuyển tới `/tasks?overdue=true`.
- Trạng thái trống: "Hôm nay không có việc nào đến hạn 🎉" + nút tạo task.

## 8. Flow 7 — Lập kế hoạch ngày với AI (Phase 2)

```mermaid
flowchart TD
    A["Mở /plan hoặc bấm thông báo buổi sáng trên Telegram"] --> B{"Đã đồng ý dùng AI?"}
    B -->|"Chưa"| C["Hộp thoại giải thích dữ liệu sẽ gửi cho AI<br/>Đồng ý / Không"]
    C -->|"Không"| Z["Quay lại, tính năng bị khóa"]
    C -->|"Đồng ý"| D
    B -->|"Rồi"| D["Bấm 'Tạo kế hoạch hôm nay'"]
    D --> E{"Có task chưa xong?"}
    E -->|"Không"| E1["Trạng thái trống: gợi ý tạo task"]
    E -->|"Có"| F["Loading (≤ 15 giây)"]
    F --> G{"Kết quả"}
    G -->|"Thành công"| H["Hiện timeline: khung giờ + lý do"]
    G -->|"Hết quota"| G1["Thông báo + thời điểm quota được làm mới"]
    G -->|"AI lỗi"| G2["Thông báo + nút Thử lại"]
    H --> I["Kéo thả đổi thứ tự / bỏ mục"]
    I --> J["Bấm 'Áp dụng'"]
    J --> K["Cập nhật startAt của các task<br/>(Phase 3: tạo khối thời gian trên lịch)"]
```

## 9. Flow 8 — Báo cáo cuối ngày (Phase 2)

1. Đến `daily_report_time` (ví dụ 17:15), hệ thống tạo bản nháp báo cáo.
2. Telegram gửi: "Báo cáo hôm nay đã sẵn sàng: 5 việc xong, 2 đang làm, 1 trễ" kèm link.
3. Người dùng mở `/reports/2026-12-01` → chỉnh nội dung Markdown (xem trước bên cạnh).
4. Bấm **Sao chép** (để dán vào email hay chat) hoặc **Gửi qua Telegram**.
5. Báo cáo chuyển trạng thái `FINAL`; có thể xem lại trong lịch sử.

## 10. Flow 9 — Kết nối lịch: Google hoặc Outlook (Phase 3)

Lịch là tùy chọn. Trang **Cài đặt → Tích hợp → Lịch** có hai nút: **"Google Calendar"** và **"Outlook (Microsoft)"**. Người dùng có thể kết nối một, cả hai, hoặc nhiều tài khoản của cùng một nhà cung cấp.

```mermaid
flowchart TD
    A["Cài đặt → Tích hợp → Lịch"] --> B{"Chọn nhà cung cấp"}
    B -->|"Google Calendar"| C["Chọn quyền: chỉ đọc lịch<br/>hoặc đọc + đẩy task lên lịch"]
    B -->|"Outlook (Microsoft)"| C
    C --> D["Chuyển tới trang đăng nhập<br/>và cấp quyền của nhà cung cấp"]
    D --> E{"Kết quả"}
    E -->|"Đồng ý"| F["Quay lại app: danh sách lịch con"]
    E -->|"Từ chối / lỗi"| X["Thông báo, không thay đổi gì"]
    F --> G["Chọn lịch cần đồng bộ<br/>(mặc định: lịch chính)"]
    G --> H["Chọn lịch mặc định để đẩy task<br/>(nếu cấp quyền ghi)"]
    H --> I["Đồng bộ lần đầu → sự kiện hiện trên /calendar<br/>và được dùng khi AI lập kế hoạch"]
```

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant W as Web App
    participant A as API
    participant P as Google / Microsoft

    U->>W: Chọn nhà cung cấp và quyền
    W->>A: POST /integrations/{provider}/authorize {features}
    A-->>W: authorizationUrl (state, PKCE)
    W->>P: Chuyển hướng tới trang đăng nhập và cấp quyền
    U->>P: Đăng nhập, đồng ý cấp quyền
    P->>A: GET /integrations/{provider}/callback?code&state
    A->>P: Đổi code lấy token, lấy danh sách lịch
    A->>A: Mã hóa và lưu token, lưu danh sách lịch
    A-->>W: 302 về /settings/integrations?status=success
    W->>A: GET /calendars
    W->>U: Hiện danh sách lịch để chọn đồng bộ
```

Trường hợp lỗi:
| Tình huống | Xử lý |
|------------|-------|
| Người dùng từ chối cấp quyền | Quay lại trang Tích hợp kèm thông báo, không lưu gì |
| Tài khoản Microsoft 365 công ty bị chặn (cần admin consent) | Hiện hướng dẫn gửi yêu cầu cho quản trị viên IT, hoặc gợi ý dùng tài khoản khác |
| Token bị thu hồi / hết hạn không refresh được | Trạng thái "Cần kết nối lại" + thông báo trên Dashboard |
| Ngắt kết nối | Hộp thoại xác nhận → xóa dữ liệu lịch đã cache; task đã đẩy lên lịch vẫn giữ trên lịch |

**Email → task (Outlook):** sau khi kết nối Microsoft, người dùng có thể bật "Tạo task từ email gắn cờ". Mỗi email gắn cờ mới sẽ thành một task có link mở lại email gốc.

## 11. Flow 10 — Trợ lý giọng nói (Phase 4)

1. Người dùng nhấn giữ nút micro (web/mobile) hoặc gửi voice message cho bot Telegram.
2. Hệ thống chuyển giọng nói thành văn bản → hiện transcript.
3. AI nhận diện ý định và đề xuất hành động, ví dụ: *Tạo task "Gọi cho khách hàng A", hạn 10:00 ngày mai, ưu tiên Cao*.
4. Người dùng **Xác nhận** / **Sửa** / **Hủy**. Hệ thống không bao giờ tự thực hiện khi chưa được xác nhận.

## 12. Quy ước trạng thái giao diện

| Trạng thái | Cách hiển thị |
|-----------|---------------|
| Đang tải | Skeleton (không dùng spinner toàn trang) |
| Trống | Minh họa + câu hướng dẫn + nút hành động chính |
| Lỗi tải dữ liệu | Thông báo ngắn + nút "Thử lại" |
| Mất mạng | Banner trên cùng "Mất kết nối, đang thử lại…" |
| Thành công | Toast 3 giây; thao tác xóa/hoàn thành có nút "Hoàn tác" |
| Xác nhận nguy hiểm | Hộp thoại xác nhận khi xóa task, ngắt kết nối, xóa tài khoản |
