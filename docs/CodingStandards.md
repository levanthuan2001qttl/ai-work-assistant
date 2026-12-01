# Coding Standards

> **Phiên bản tài liệu:** 0.2 · **Cập nhật:** 2026-12-01
> Liên quan: [Tech Stack](TechStack.md) · [Architecture](Architecture.md) · [API](API.md) · [Database](Database.md)

---

## 1. Quy tắc chung

- Code, tên biến, commit message, tên branch: **tiếng Anh**. Comment và tài liệu: tiếng Việt hoặc tiếng Anh, thống nhất trong một file.
- `.editorconfig`: UTF-8, xuống dòng LF, thụt lề 4 space (Java), 2 space (TS, Vue, JSON, YAML, SQL).
- Không commit secret. Dùng `.env.example` để mô tả biến môi trường.
- Ưu tiên code dễ đọc hơn code ngắn. Hàm nên ngắn và làm một việc. Không để lại code bị comment hay code không dùng.
- Comment giải thích **tại sao**, không mô tả lại code làm **gì**.
- Thay đổi API, database hoặc tính năng → cập nhật tài liệu trong `docs/` trong cùng PR.

---

## 2. Backend (Java / Spring Boot)

### 2.1 Phiên bản

- Java 21 LTS
- Spring Boot 4.x (thay cho Spring Boot 3 vì nhánh 3.x đã hết hỗ trợ OSS, xem [Tech Stack](TechStack.md#2-backend))
- Build bằng Maven Wrapper (`./mvnw`)

### 2.2 Dependency Injection & Lombok

- **Constructor Injection**: field phụ thuộc là `private final`.
- **Không dùng Field Injection** (`@Autowired` trên field) hay setter injection.
- Nếu dùng Lombok, chỉ dùng: `@Getter`, `@Setter` (cho entity), `@RequiredArgsConstructor`, `@Slf4j`, `@Builder`. **Không** dùng `@Data`, `@EqualsAndHashCode` hay `@ToString` trên entity JPA (gây lỗi với lazy loading và quan hệ hai chiều).

### 2.3 Cấu trúc & phân lớp

- Package chia theo **module nghiệp vụ** trước, theo layer sau (xem [Architecture §3.3](Architecture.md#33-cấu-trúc-package)).
- Module khác chỉ được dùng service public (package `api`) hoặc lắng nghe event. Không inject repository của module khác.
- **Controller:** mỏng: nhận request, validate, gọi service, trả DTO. Không chứa logic nghiệp vụ.
- **Service:** chứa use case và transaction (`@Transactional` ở tầng service; dùng `readOnly = true` cho truy vấn).
- **Không gọi API bên ngoài** (Telegram, AI, Graph) bên trong transaction DB.
- `userId` lấy từ `@AuthenticationPrincipal`, không nhận từ request body hay query.

### 2.4 DTO & Mapping

- DTO dùng **`record`**. Đặt tên: `CreateTaskRequest`, `UpdateTaskRequest`, `TaskResponse`, `TaskSummary`.
- Không trả entity ra ngoài controller.
- Mapping bằng **MapStruct**: `componentModel = "spring"`, `unmappedTargetPolicy = ReportingPolicy.ERROR` (đặt ở `@MapperConfig` dùng chung).
- Validate bằng annotation Jakarta trên request record (`@NotBlank`, `@Size`...) kết hợp `@Valid` ở controller.

### 2.5 Persistence

- **Spring Data JPA** cho CRUD và nghiệp vụ; `spring.jpa.open-in-view=false`; `ddl-auto=validate`.
- **SQL thuần** (`JdbcClient` hoặc `@Query(nativeQuery = true)`) cho truy vấn đặc thù: job queue (`SKIP LOCKED`), dashboard, analytics. Đặt trong class `*QueryRepository`, trả về record (projection), không trả entity.
- Không dùng MyBatis (xem [Database](Database.md#lựa-chọn-csdl)).
- Thay đổi schema **chỉ qua Flyway** (quy tắc đặt tên: [Database §5](Database.md#5-migration-flyway)).
- Tránh N+1: dùng fetch join / `@EntityGraph` hoặc projection; bật log SQL ở local để kiểm tra.
- Mọi truy vấn dữ liệu người dùng phải có điều kiện `user_id`.
- Không nối chuỗi để tạo SQL/JPQL; dùng tham số.

### 2.6 Xử lý lỗi

- Exception nghiệp vụ kế thừa `BusinessException(ErrorCode)`. `ErrorCode` là enum chứa mã lỗi, HTTP status và message key.
- `@RestControllerAdvice` chuyển mọi exception thành `ProblemDetail` theo **RFC 9457** (bản thay thế RFC 7807).
- Không nuốt exception; không trả stack trace hay thông tin nội bộ cho client.

### 2.7 Thời gian

- Thời điểm dùng `Instant`; ngày/giờ theo lịch dùng `LocalDate`/`LocalTime` + `ZoneId` của người dùng.
- Inject `java.time.Clock`, không gọi trực tiếp `Instant.now()` trong logic nghiệp vụ (để test được).

### 2.8 Cấu hình & logging

- Cấu hình bằng `@ConfigurationProperties` (record), hạn chế `@Value` rải rác. Profile: `local`, `test`, `staging`, `prod`.
- Log bằng SLF4J với placeholder `{}`. Không log mật khẩu, token, nội dung task hay prompt AI đầy đủ.
- Mức log: `ERROR` (cần xử lý ngay), `WARN` (bất thường nhưng đã xử lý), `INFO` (sự kiện nghiệp vụ chính), `DEBUG` (chi tiết, chỉ bật ở local).

### 2.9 Đặt tên & định dạng

- Class `PascalCase`; method/biến `camelCase`; hằng số `UPPER_SNAKE_CASE`; package viết thường.
- Hậu tố: `*Controller`, `*Service`, `*Repository`, `*Mapper`, `*Request`, `*Response`, `*Event`, `*Exception`, `*Properties`, `*Job`.
- Định dạng code bằng **Spotless** (palantir-java-format); CI fail nếu sai định dạng.

---

## 3. Frontend (Vue / TypeScript)

### 3.1 Component

- **Composition API** với `<script setup lang="ts">`. Không dùng Options API.
- Tên component `PascalCase`, tối thiểu 2 từ (`TaskCard.vue`, `AppHeader.vue`); component dùng chung có tiền tố `Base`/`App`.
- Khai báo kiểu cho props/emits: `defineProps<Props>()`, `defineEmits<{ ... }>()`.
- Component dài quá khoảng 200 dòng thì tách nhỏ hoặc chuyển logic sang composable.
- Composable đặt tên `useXxx`.

### 3.2 TypeScript

- **Strict mode** (`"strict": true`, `"noUncheckedIndexedAccess": true`).
- Không dùng `any` (dùng `unknown` rồi thu hẹp kiểu); ESLint báo lỗi `no-explicit-any`.
- Type của API được **sinh từ OpenAPI** (`openapi-typescript`), không tự viết lại bằng tay. Sau khi đổi API ở backend: chạy backend rồi `pnpm gen:api`, commit file `src/api/schema.d.ts`. Dùng alias trong `src/api/types.ts`.
- Response DTO ở backend: trường có thể null phải đánh dấu `@Schema(nullable = true)`; các trường còn lại tự động là bắt buộc trong OpenAPI.

### 3.3 State & dữ liệu

- **TanStack Query (Vue Query)** cho mọi dữ liệu từ server. Mỗi feature có query key factory, ví dụ `taskKeys.list(filters)`, `taskKeys.detail(id)`; sau mutation thì invalidate query liên quan.
- **Pinia** (setup store) chỉ dùng cho state phía client: phiên đăng nhập, tùy chọn giao diện. Không sao chép dữ liệu server vào Pinia.
- Chỉ gọi HTTP trong `features/*/api.ts`, không gọi Axios trực tiếp trong component.

### 3.4 UI & trải nghiệm

- **Responsive, mobile-first**; kiểm tra ở chiều rộng 360px, 768px, 1280px.
- Không hard-code chuỗi hiển thị; dùng vue-i18n (key dạng `tasks.form.title`).
- Ngày giờ định dạng qua util chung, theo múi giờ và ngôn ngữ của người dùng.
- Form dùng VeeValidate + Zod; thông báo lỗi hiển thị ngay dưới trường.
- Accessibility: input có label, giữ focus state, thao tác được bằng bàn phím, độ tương phản đạt WCAG AA.
- Trang được lazy-load; route cần đăng nhập có guard.

### 3.5 Component UI (shadcn-vue)

- Ưu tiên dùng component trong `src/components/ui` (Button, Input, Dialog...). Thêm component mới bằng `pnpm dlx shadcn-vue@latest add <tên>`.
- Code trong `src/components/ui` thuộc về repo: được sửa trực tiếp khi cần, nhưng giữ API giống bản gốc để dễ cập nhật.
- Dùng màu theo token của theme (`bg-background`, `text-muted-foreground`, `bg-primary`...), không dùng mã màu cứng.
- Gộp class bằng hàm `cn()` trong `@/lib/utils`.

### 3.6 Công cụ

- ESLint (flat config, `eslint-plugin-vue`) + Prettier; `vue-tsc --noEmit` chạy trong CI.

---

## 4. Mobile (Ionic Vue + Capacitor, Phase 5)

- Áp dụng toàn bộ quy tắc Frontend ở mục 3.
- Logic dùng chung (API client, type, query, schema, util) đặt trong `packages/shared`; **không** copy code giữa `frontend/` và `mobile/`.
- Code trong `packages/shared` không được import component UI, Ionic hay Tailwind.
- Gọi plugin native (push, secure storage, ghi âm) qua composable bọc lại (`usePushNotifications`...), không gọi plugin trực tiếp trong component. Nhờ vậy dễ mock khi test.
- Refresh token lưu trong secure storage (Keychain/Keystore), **không** lưu trong `localStorage` hay `Preferences`.
- Dùng component Ionic cho điều hướng và danh sách để có trải nghiệm native (`ion-page`, `ion-list`...).
- Mỗi release phải kiểm thử trên thiết bị thật ở cả iOS và Android.

---

## 5. API

- **Đặt tên RESTful:** danh từ số nhiều (`/tasks`), path viết `kebab-case`, lồng tối đa 2 cấp (`/tasks/{id}/reminders`).
- Hành động không phải CRUD → sub-resource dạng động từ với `POST`: `/ai/plans/{id}/apply`.
- Dùng đúng HTTP method và status: `201` + `Location` khi tạo, `204` khi xóa.
- JSON `camelCase`; thời gian ISO 8601 (UTC); ID là UUID.
- **Lỗi theo RFC 9457 Problem Details** (thay thế RFC 7807), kèm `code` và `traceId`.
- **OpenAPI:** mọi endpoint có `@Operation`, `@Tag`, schema request/response và ví dụ lỗi chính. Frontend sinh type từ spec này.
- Phân trang, versioning và bảng mã lỗi: xem [API](API.md).

---

## 6. Database

- Tuân thủ quy ước trong [Database §1](Database.md#1-quy-ước).
- Mỗi thay đổi schema là một migration Flyway mới; không sửa migration đã chạy trên môi trường dùng chung.
- Có index cho foreign key và cho các truy vấn thường dùng; xem `EXPLAIN` với truy vấn mới phức tạp.

---

## 7. Testing

**Coverage tối thiểu: 80%** (line coverage), đo trong CI; build fail nếu thấp hơn.
- Backend đo bằng JaCoCo. Không tính class cấu hình, DTO, code sinh tự động (MapStruct), main class.
- Frontend đo bằng Vitest coverage (v8).

| Loại | Bắt buộc cho | Công cụ |
|------|--------------|---------|
| **Unit test** | Service, quy tắc domain, util, composable, store | JUnit + Mockito + AssertJ · Vitest + Vue Test Utils |
| **Integration test** | Repository, controller (API), job, adapter gọi dịch vụ ngoài | `@SpringBootTest` + MockMvc + **Testcontainers PostgreSQL** (không dùng H2) · WireMock |
| **E2E test** | Luồng chính trong [User Flow](UserFlow.md): đăng ký, CRUD task, dashboard, liên kết Telegram (bot giả lập) | Playwright |

Quy tắc:
- Tên test mô tả hành vi: `shouldReturn404WhenTaskBelongsToAnotherUser`; cấu trúc Given / When / Then.
- **Bắt buộc** test kiểm tra quyền sở hữu dữ liệu (người dùng A không đọc/sửa được dữ liệu của B) cho mọi endpoint.
- Test không gọi mạng thật, không phụ thuộc thứ tự chạy; thời gian cố định bằng `Clock`.
- Frontend: mount qua `mountWithApp` (tự gỡ component sau mỗi test, xem `src/__tests__/setup.ts`); không tự xóa `document.body` trong file test. Mock API bằng `vi.mock('@/features/<tên>/api')`.
- E2E: test cần backend thật gắn tag `@fullstack`, chỉ chạy khi đặt `E2E_FULLSTACK=1`; test còn lại giả lập API bằng `page.route` để chạy được trên CI.
- Sửa bug → thêm test tái hiện bug đó.
- Test tích hợp với AI dùng response giả lập; chất lượng prompt được đánh giá riêng bằng bộ dữ liệu mẫu.

---

## 8. Git workflow

- **Branch:** `main` luôn ở trạng thái deploy được. Nhánh làm việc ngắn hạn: `feature/<mo-ta>`, `fix/<mo-ta>`, `chore/<mo-ta>`, `docs/<mo-ta>`.
- **Commit:** theo [Conventional Commits](https://www.conventionalcommits.org/), ví dụ `feat(task): add overdue filter`, `fix(reminder): recalculate on due change`.
- **Pull request:**
  - Nhỏ, tập trung (nên dưới khoảng 400 dòng thay đổi).
  - Mô tả nêu mục đích, FR-ID liên quan, cách test; có ảnh chụp màn hình khi đổi UI.
  - CI phải pass; có ít nhất 1 người review (khi đội có từ 2 người).
  - Merge kiểu **squash**.
- Release bằng tag `vMAJOR.MINOR.PATCH`.

---

## 9. Bảo mật

- Validate mọi input ở backend (không tin validate phía client).
- Kiểm tra quyền sở hữu tài nguyên ở mọi truy vấn.
- Không đưa thông tin nhạy cảm vào log, thông báo lỗi hay URL.
- Secret chỉ lấy từ biến môi trường / secret manager.
- Quét dependency tự động (Dependabot/Renovate + `pnpm audit` / OWASP Dependency-Check); lỗ hổng mức High/Critical phải xử lý trước khi release.

---

## 10. Definition of Done

Một task/PR được coi là xong khi:

- [ ] Code tuân thủ tài liệu này; lint và format pass
- [ ] Có unit test + integration test; coverage ≥ 80%
- [ ] OpenAPI cập nhật (nếu đổi API)
- [ ] Có migration Flyway (nếu đổi DB)
- [ ] Tài liệu trong `docs/` cập nhật (nếu đổi tính năng, API, DB)
- [ ] CI pass, đã được review
- [ ] Đã deploy staging và kiểm tra thủ công luồng liên quan
