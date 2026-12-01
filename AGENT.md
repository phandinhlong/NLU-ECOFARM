# AGENT.md — Quy chuẩn thiết kế & triển khai (Frontend + Backend)

> File này là **hợp đồng làm việc** giữa người và AI khi thiết kế/sửa giao diện và API.
> Đúc kết từ dự án EcoFarm (Vue 3 + Jakarta EE/WildFly + Postgres) sau nhiều vòng audit
> thật: mọi con số, ngưỡng và lỗi ở đây đều đã đo bằng Playwright, curl hoặc đọc mã nguồn.
> Dùng cho dự án khác: xem §10. Riêng §2, §6, §8 dùng được nguyên xi.

---

## 1. Cách dùng file này

1. Trước khi viết code: đọc §2 (nguyên tắc) và §5 (chuẩn giao diện) hoặc §4 (chuẩn backend).
2. Khi làm một trang mới: copy khung ở §5.4, không tự phát minh bố cục.
3. Trước khi báo "xong": chạy đúng các lệnh ở §6 và tick §8.
4. Nếu một yêu cầu trái với file này: **hỏi lại người dùng**, đừng lặng lẽ phá chuẩn.

---

## 2. Nguyên tắc bất biến (không thương lượng)

1. **Không bịa dữ liệu.** Thiếu số liệu thì hiện `—` hoặc "Chưa có dữ liệu", kèm câu
   giải thích việc cần làm. Không hiện số mẫu, không đoán.
2. **Chữ cho người dùng cuối, tiếng Việt.** Không để lộ chuỗi tiếng Anh của backend,
   không dùng thuật ngữ kỹ thuật khi có cách nói thường ("Neo chuỗi" → "Xác thực
   dữ liệu blockchain" ở chỗ cần giải thích).
3. **Điện thoại và máy tính bảng là ưu tiên số 1**, không phải "bản rút gọn của desktop".
   Mọi thứ phải đo ở 390px, 768px, 1024px, 1440px.
4. **Điểm chạm ≥ 40px** (ưu tiên 44px), **ô nhập ≥ 16px** để iOS không tự zoom.
5. **Chỉ phần tử bấm được mới có màu xanh/gạch chân.** Nhãn tĩnh giữ màu chữ thường;
   nếu không người dùng sẽ bấm vào chữ chết.
6. **Một hành động chính mỗi màn hình.** Nút chính duy nhất, đặt ở nơi người dùng
   nhìn đầu tiên, không chôn dưới 3 tầng cuộn.
7. **Không thêm thư viện mới** (UI kit, date picker, state manager…) khi chưa hỏi.
   Dự án này đã có đủ component nội bộ ở §5.6–5.7.
8. **Kiểm thử thật, không ước lượng.** Phải chạy được: build, unit test, script đo
   giao diện, gọi API thật. Không được viết "đã kiểm tra" khi chưa chạy.
9. **File ≤ 500 dòng.** Vượt thì tách component/composable, không nhồi thêm.
10. **Không đụng ra ngoài phạm vi.** Sửa đúng thứ được giao; thấy vấn đề khác thì
    báo lại, đừng tự sửa lan.

---

## 3. Kiến trúc tổng thể

```
<repo>/
├── AGENT.md                  ← file này
├── backend/                  ← Jakarta EE (JAX-RS) chạy trên WildFly
│   └── src/main/java/jakarta/<app>/…
├── frontend/                 ← Vue 3 + Vite + TypeScript
│   ├── src/api/              ← tầng gọi API (axios, services, types)
│   ├── src/components/       ← component dùng lại (common/, <domain>/)
│   ├── src/composables/      ← logic dữ liệu (vue-query)
│   ├── src/layouts/          ← khung theo vai trò
│   ├── src/views/            ← màn hình theo nhóm nghiệp vụ
│   ├── src/styles/index.css  ← design tokens + primitive (.ef-*)
│   └── docs/ux-visual/verification/*.md  ← bằng chứng từng vòng audit
└── docs/                     ← tài liệu nghiệp vụ
```

**Stack chuẩn:** Vue 3 `<script setup>` + TS strict · Pinia (chỉ cho user/session) ·
TanStack Query (mọi dữ liệu server) · BootstrapVueNext (chỉ button/alert/badge/modal
đơn giản) · axios 1 instance có interceptor · Jakarta EE 10 (JAX-RS + JPA + EJB) ·
PostgreSQL + Liquibase · WildFly (local) / Docker (prod).

---

## 4. Backend — chuẩn viết một API

### 4.1 Phân lớp & luồng

```
HTTP → Resource (JAX-RS, @RequireRoles, @Valid)
     → Facade     (nghiệp vụ + @Transactional + ghi audit)
     → Service    (@ApplicationScoped, không biết HTTP)
     → Repository (@Stateless, JPQL thuần)
     → Entity
```

- **Resource**: chỉ map request → gọi facade → trả `BaseResponse`. Không JPQL, không
  if/else nghiệp vụ.
- **Facade**: nơi duy nhất được `@Transactional`, nơi kiểm quyền theo dữ liệu, nơi ghi
  `audit_logs`, nơi đổi Entity → DTO.
- **Service/Repository**: không ném lỗi HTTP, không biết `BaseResponse`.

### 4.2 Đặt tên & đường dẫn

| Thứ | Quy ước | Ví dụ |
|---|---|---|
| Base path | `/v1/<danh-từ-số-nhiều>` | `/v1/users`, `/v1/audit-logs` |
| Lấy danh sách | `GET /v1/users` | có criteria |
| Lấy 1 bản ghi | `GET /v1/users/{id}` | |
| Tạo | `POST /v1/users` → 201 | `Response.status(CREATED)` |
| Sửa toàn phần | `PUT /v1/users/{id}` | |
| Sửa một phần | `PATCH /v1/users/{id}` | đổi 1 trường |
| Hành động con | `POST /v1/users/{id}/resend-activation` | động từ rõ nghĩa |
| Đếm/tổng | `GET /v1/batches/statistics` | không bắt FE tự đếm |
| Danh mục cho ô lọc | `GET /v1/audit-logs/filter-options` | 1 lượt, không N+1 |

Quyền: `@RequireRoles({...})` **ở class** nếu mọi method cùng quyền; nếu khác nhau thì
đặt ở từng method. Luôn liệt kê đủ vai trò, đừng dựa vào "mặc định là cho phép".

### 4.3 Response & phân trang

```java
BaseResponse.build(data);              // { "data": …, "isSuccess": true }
```

| Kiểu | Dùng khi |
|---|---|
| `CursorPageResponse<T>` (`content`, `lastIndex`, `hasMore`) | danh sách vô hạn/ô chọn (chọn công nhân, chọn lô) |
| `PageResponse<T>` (`content`, `page`, `size`, `totalElements`, `totalPages`) | màn hình quản trị có số trang + tổng |

Quy ước lấy dư 1 bản ghi để biết `hasMore` (`size() > LENGTH`), **không** chạy thêm
`count(*)` cho cursor paging. `BaseCriteria.LENGTH = 20`, chặn `size ≤ 100`.

### 4.4 Criteria (bộ lọc)

Một class `@BeanParam`, kế thừa `BaseCriteria`, mỗi filter là `@QueryParam` + một hàm
`getXxxFilter()` trả `Optional` để repository không phải kiểm null:

```java
public Optional<String> getKeywordFilter() {
    return Optional.ofNullable(keyword).filter(v -> !v.isBlank()).map(String::trim);
}
```

Repository dựng **một** mệnh đề WHERE dùng chung cho cả `search` và `count`, tham số
null = bỏ qua tiêu chí. Không nối chuỗi SQL bằng giá trị người dùng.

### 4.5 Lỗi & validation

- Mã lỗi tập trung ở `ErrorCode` (enum: mã số + câu tiếng Việt). Client hiển thị **câu
  theo mã**, không hiển thị `message` tiếng Anh thô (§5.10).
- Lỗi nghiệp vụ: `PermissionDeniedException`, `EntityNotFoundException`,
  `ConflictException`, `UnprocessableEntityException`.
- Validation: `@NotBlank/@Size/@Email/@NotNull` với **message tiếng Việt** ngay trong DTO;
  bean validation trả 400 kèm `details.<field>`.
- Nhóm nhiều DTO nhỏ của cùng một resource vào một class lồng (`UserUpdateRequests.Profile`…)
  để không sinh 10 file 20 dòng.

### 4.6 Audit log (bắt buộc với thao tác ghi)

```java
auditLogService.persist(AuditLog.builder()
        .actor(userService.findById(actorId).orElse(null))
        .action("USER_LOCK")            // ĐỘNG_TỪ + ĐỐI_TƯỢNG, hằng chuỗi
        .entity("users")                // tên bảng
        .entityId(user.getId())
        .detail(toJson(Map.of("active", false)))   // JSON, KHÔNG chứa bí mật
        .ipAddr(resolveClientIp())      // X-Forwarded-For → remoteAddr
        .build());
```

- Không bao giờ ghi mật khẩu/token/khoá bí mật vào `detail`.
- Nếu thêm `action` mới: thêm nhãn tiếng Việt ở `frontend/src/api/types/admin.ts`
  (`ACTION_LABELS`) — nếu thiếu, UI hiện mã thô (chấp nhận được nhưng nên bổ sung).

### 4.7 JPA — các bẫy đã từng gặp

| Bẫy | Cách đúng |
|---|---|
| Lombok + `boolean isActive` | getter là `isActive()`, **không** phải `getIsActive()` |
| Thay cả collection (`user.setRoles(list)`) | Hibernate bỏ qua; phải `clear()` rồi `addAll()` **trên list đang được quản lý** (`user.replaceRoles(...)`) |
| LAZY khi trả DTO sau commit | `fetch join` trong query, hoặc chạm `user.getRoles().size()` trước khi map |
| Đếm để chặn "xoá ADMIN cuối" | một query `countActiveWithRole(ADMIN)`, không load hết user |
| `@ManyToOne` không cần FK | `foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT)` |

### 4.8 Thay đổi schema

Chỉ qua Liquibase: thêm file `src/main/resources/db/changes/NNN-*.sql` + khai báo trong
changelog. **Không** bật `hbm2ddl.auto`. Thay đổi chỉ ở Java (query, DTO, enum value) thì
không cần migration — nói rõ điều này khi báo cáo deploy.

### 4.9 Ghi log — chỉ ghi cái cần xử lý

Một dòng log phải trả lời được “ai cần đọc dòng này và để làm gì”. Mặc định:

| Mức | Dùng cho |
|---|---|
| `error` | Hỏng chức năng (5xx, không gửi được mail, không ký được tem) |
| `warn` | Bất thường nhưng vẫn chạy (retry, dữ liệu cũ, lệch số) |
| `info` | Mốc nghiệp vụ: tạo lô, ký tem, duyệt nhật ký, xuất kho |
| `debug` | Vòng lặp nội bộ, mỗi request, mỗi lượt quét — **tắt ở môi trường thật** |

Cấm ở mức `info` trở lên:
- log cho **mỗi request** (xem `LoggingFilter`: chỉ ghi 4xx/5xx và request > 1500 ms;
  401/403 bỏ qua vì phiên hết hạn là chuyện thường),
- log cho **mỗi lượt quét QR** hay mỗi lần mở trang công khai (đã có bảng dữ liệu riêng),
- SQL và tham số bind của Hibernate.

Đã từng sai: `log4j2.xml` để `DEBUG` cho cả package + RESTEasy `DEBUG` trong
`standalone.xml` + 2 dòng `[Incoming]/[Outgoing]` mỗi request → `server.log` **100 MB /
563.000 dòng** trong vài tuần, che mất lỗi thật và đầy ổ đĩa.

Cần soi lại toàn bộ request thì chạy có cờ `-Decofarm.http.access-log=full`, không nâng
mức log mặc định.

### 4.10 Checklist một endpoint mới

- [ ] `@RequireRoles` đúng, thử bằng tài khoản thiếu quyền → 403/`1008`
- [ ] DTO vào/ra tách biệt entity (không trả entity thô)
- [ ] Validation tiếng Việt + thử dữ liệu xấu → 400 có `details`
- [ ] Ghi `audit_logs` nếu là thao tác ghi
- [ ] Chốt an toàn nghiệp vụ (tự thao tác trên chính mình, bản ghi cuối cùng…)
- [ ] `mvnw package` xanh, deploy, `curl` thật từng nhánh (200/201/400/403/404)
- [ ] Nếu đổi response: cập nhật `frontend/src/api/types/*` cùng lúc

---

## 5. Frontend — chuẩn thiết kế giao diện

### 5.1 Luồng dữ liệu (không được tắt tầng)

```
view/component → composable (useQuery/useMutation) → service (axios) → API
```

- **Chỉ service gọi axios.** Không `fetch`/`axios` rải trong view.
- **Kiểu dữ liệu ở `src/api/types/*`**, không khai báo inline trong view.
- Query key có thứ tự ổn định: `['batches', 'mine']`, `['users', { role, page }]`.
  Tham số lọc **phải** nằm trong key, nếu không dữ liệu sẽ không refetch.
- Mutation xong: `invalidateQueries` đúng key hoặc cập nhật cache tại chỗ.

### 5.2 Token & chữ (dùng token, không mã màu)

| Nhóm | Token | Ghi chú |
|---|---|---|
| Nền | `--ground` (nền trang), `--surface` (thẻ), `--surface-2` (nền phụ) | 3 tầng: canvas → thẻ → nổi |
| Chữ | `--ink-900` tiêu đề · `--ink-700` nội dung · `--ink-600` phụ · `--ink-500` nhãn nhỏ | không dùng `--ink-400` cho chữ cần đọc |
| Viền | `--line`, `--line-strong` | |
| Brand | `--brand-050/100/500/600/700/800` | chỉ CTA + trạng thái |
| Cảnh báo | `--warn-600` (chờ), `--bad-600` (lỗi/khoá), `--tech-600` (blockchain) | |
| Cỡ chữ | `--fs-2xs/xs/sm/base/md/lg/xl/2xl` | ≤1199px tự tăng 1 bậc (13/15px) |
| Khoảng cách | `--space-1…8` (4/8/12/16/20/24/32) và alias `--sp-*` | |
| Bo góc | `--radius-sm/md/lg/xl/full` | thẻ `--radius-md`, modal `--radius-lg/xl` |
| Z-index | `--z-sticky:20`, `--z-header:30`, `--z-backdrop:40`, `--z-drawer:50`, `--z-modal:60`, `--z-popover:99999`, `--z-toast:100000` | popup phải **cao hơn** 1055 của BootstrapVueNext |

Quy tắc chữ: nội dung chính ≥ 15px trên điện thoại; nhãn in hoa ≤ 12px; **không** dùng
quá 3 cỡ chữ trong một khối. Số liệu dùng `font-variant-numeric: tabular-nums`.

### 5.3 Breakpoint & khung nội dung (chuẩn của dự án)

| Tên | Khoảng | Bố cục |
|---|---|---|
| Điện thoại | < 576px | 1 cột, thẻ danh sách, nút chính full-width |
| Điện thoại lớn | 576–767.98 | 1 cột |
| Máy tính bảng | 768–991.98 | 2 cột thẻ, bộ lọc thu gọn |
| Tablet ngang | 992–1199.98 | 2–3 cột, **vẫn là cảm ứng** |
| Desktop | ≥ 1200px | bảng đầy đủ, 3 cột |
| Desktop rộng | ≥ 1400px | khung rộng hơn, 3–4 cột |

- Khung nội dung: **720px** (form đọc) · **960–1100px** (app) · **1240px** (lưới thẻ).
- Thiết bị cảm ứng nhận diện bằng `@media (pointer: coarse)` — **không** dựa vào bề
  ngang: iPad nằm ngang rộng 1366px nhưng vẫn cần vùng chạm lớn và bộ lọc thu gọn.
- Ngưỡng chuyển **bảng → thẻ** là 1200px (bảng 5–7 cột cần ≥ 780px, không vừa 768px).

### 5.4 Khung một trang danh sách (copy nguyên thứ tự)

```
<PageHeader>            tiêu đề + 1 câu phụ nói rõ trang để làm gì + nút chính
<EfFocusStrip>          dải số liệu ngắn: 1 số lớn + 2–3 số phụ (chỉ số thật)
<EfFilterPanel>         bộ lọc; <1200px hoặc pointer:coarse thì thu sau nút "Bộ lọc"
  ├── ô tìm kiếm (debounce 300ms)
  └── EfSelect / EfDatePicker cho từng tiêu chí
<table>  ≥1200px
<.ef-mcard> danh sách thẻ <1200px   (cùng dữ liệu, không phải bản rút gọn nội dung)
<EfPagination>          ≤576px đặt position: static (không sticky che thẻ cuối)
```

Trạng thái bắt buộc có đủ 4: **đang tải** (skeleton đúng chiều cao thật), **rỗng** (nói
vì sao + việc cần làm), **lỗi** (câu tiếng Việt + nút "Thử lại"), **có dữ liệu**.

Số liệu trên `EfFocusStrip`: các ô phụ **phải cộng lại đúng bằng tổng**. Nếu không,
người dùng thấy "20 lô" mà ba ô đều 0 và mất tin (lỗi đã từng xảy ra).

### 5.5 Bảng → thẻ

- Bảng: `<th>` chữ hoa 12px, `--ink-500`; dòng cao ≥ 44px; cột mã dùng `font-mono`.
- Thẻ (`.ef-mcard`): `head` (mã + badge trạng thái) → `meta` (2–4 cặp nhãn/giá trị) →
  `actions` (nút cao 40px, nút chính chiếm ≥ 60% bề ngang).
- Mỗi thẻ có **một hành động chính** đúng việc người dùng mở trang ra để làm (ví dụ công
  nhân: "Ghi nhật ký"), không chỉ toàn "Xem chi tiết".

### 5.6 Nhập liệu

| Cần | Dùng | Không dùng |
|---|---|---|
| Chọn 1/nhiều, có nhóm | `EfSelect` (Teleport + fixed, tự bật tìm kiếm khi >8 mục) | `<select>` |
| Chọn ngày / ngày giờ | `EfDatePicker` (lịch Teleport, hiển thị dd/MM/yyyy, phát ISO) | `<input type=date>` |
| Danh sách > 200 mục | `EfSearchSelect` (tìm tại chỗ) | `EfSelect` |

- Mọi ô nhập: `font-size: 16px` khi `pointer: coarse`, `min-height: 44px` nếu là điểm
  chạm chính; luôn có `<label for>` thật, không chỉ placeholder.
- Validate ngay trên client khi có thể (email, độ dài mật khẩu, hai lần nhập), nhưng
  **vẫn** phải xử lý lỗi server.
- Nút submit: khoá khi đang gửi + đổi chữ ("Đang lưu…"), hiện lỗi ngay dưới form.

### 5.7 Popup / dropdown — kiến trúc bắt buộc

Mọi lớp nổi (select, lịch, dropdown, tooltip) nằm trong `Modal` hoặc khung có
`transform`/`filter` sẽ bị cắt nếu render tại chỗ. Chuẩn:

1. `Teleport to="body"`.
2. `position: fixed` + toạ độ lấy từ `getBoundingClientRect()` của phần tử neo.
3. Bề rộng popup = bề rộng neo; `max-height: 320px`; tự lật lên khi thiếu chỗ
   (neo theo `bottom` khi lật, không theo `top` — nếu không sẽ hở 35–38px).
4. `z-index: var(--z-popover)` (> 1055 của BootstrapVueNext) + `pointer-events: auto`.
5. Đóng khi: Esc, click ra ngoài, chọn xong, cuộn/resize (tính lại toạ độ).
6. **Không** đặt `transform`, `filter`, `backdrop-filter`, `perspective`, `contain` trên
   `.modal*`, `.offcanvas*` — làm hỏng `position: fixed` của con.

### 5.8 Cuộn trang — bẫy nghiêm trọng nhất

App shell đặt `html, body { height: 100%; overflow: hidden }` để sidebar/topbar đứng yên
và chỉ vùng nội dung cuộn. Hệ quả: **mỗi layout cấp trang phải tự làm vùng cuộn**, nếu
không nội dung dài sẽ bị cắt vĩnh viễn (đã xảy ra 2 lần: trang truy xuất công khai mất
chân trang; khu công nhân 6204px chỉ thấy 844px).

```css
/* Layout cấp trang (không nằm trong .ef-shell) */
.page-layout {
  height: 100dvh;          /* không dùng 100vh trên iOS */
  overflow-y: auto;
  overscroll-behavior: contain;
  display: flex;
  flex-direction: column;
}
.page-layout__top { position: sticky; top: 0; z-index: var(--z-header); }
```

Trang cuộn theo document (landing, tra cứu công khai): thêm class `ef-doc-scroll` vào
`<html>`/`<body>` khi mount và gỡ khi unmount.

Kiểm chứng: `scrollHeight > clientHeight` **và** cuộn được thật (`scrollTop` đổi),
**và** phần tử cuối cùng nằm trong khung sau khi cuộn hết. `scrollIntoView` không đủ.

### 5.9 Nội dung dài, mã, chuỗi kỹ thuật

| Trường hợp | Cách xử lý |
|---|---|
| Mã lô / mã nhà màng (có `-`) | bọc `.ef-nowrap` (`white-space: nowrap`) — nếu không sẽ bẻ thành `GH-` / `MWZ4BG1Q` |
| Chuỗi hash, URL | `word-break: break-all` + `font-mono` 12–13px |
| Hash tx trên bảng | rút gọn `0x3341aa…92f3` + `title` đầy đủ + link explorer |
| Nội dung ghi chú dài | căn trái, `overflow-wrap: anywhere`; ≤576px cho chiếm trọn bề ngang |
| Nhãn dài trong ô hẹp | cho xuống 2 dòng và **đặt `min-height` bằng nhau** để không lệch |

### 5.10 Lỗi API → câu tiếng Việt

`src/api/problem.ts`:

```ts
export const describeProblem = (error: unknown, fallback = 'Thao tác thất bại.'): string
export const isLockedProblem = (error: unknown): boolean
```

- Ánh xạ **theo `code`** (ổn định), không dò `message`.
- Thấy `message` toàn ký tự ASCII ⇒ là câu tiếng Anh của backend ⇒ trả `fallback`.
- Mã mới phải thêm vào `MESSAGES`. Thông điệp nói **việc cần làm**, không chỉ "lỗi".

### 5.11 Điều hướng & phân quyền (frontend)

- Route khai báo `meta: { roles: ['ADMIN'], title, breadcrumb }`; guard đọc `meta`, không
  hard-code danh sách route trong guard.
- **Không bao giờ redirect về chính route đang mở**, và không redirect tới route mà vai
  trò đó cũng không vào được — hai điều này tạo vòng lặp `VUE_ROUTER_R0009` làm trắng app:

```ts
function redirectHome(user) {
  const name = homeFor(user)
  if (to.name === name) return true                       // đừng tự quay lại
  const roles = router.resolve({ name }).meta.roles
  if (roles?.length && !hasRequiredRole(user, roles)) return true  // đừng đá sang trang cũng bị chặn
  return { name }
}
```

- Khi 401/phiên chết: xoá **cả** dấu hiệu phiên **và** hồ sơ trong store, rồi mới đẩy về
  `/login`. Chỉ xoá dấu hiệu phiên → store còn user → guard đá ngược về trang chủ → 401 →
  lặp vô hạn.

### 5.12 Trạng thái & phản hồi

- Nút nguy hiểm (xoá, khoá): xác nhận 1 bước, nêu hậu quả; nếu chặn được trước khi gọi
  API thì **chặn + giải thích bằng `title`** thay vì để server trả 409.
- Thao tác xong: toast ngắn nói **kết quả** ("Đã khoá tài khoản."), không phải
  "Thành công". Lỗi: toast/banner + nút thử lại.
- Khoá nút khi đang gửi; không cho bấm 2 lần.

---

## 6. Kiểm thử & bằng chứng (bắt buộc trước khi báo xong)

### 6.1 Lệnh tối thiểu

```bash
# Frontend
cd frontend
npx vue-tsc --noEmit -p tsconfig.app.json     # 0 lỗi
npx vitest run                                # tất cả pass
npm run build                                 # build xanh

# Backend
cd backend && ./mvnw -q -DskipTests package   # build xanh
# rồi deploy local và curl từng nhánh 200/201/400/403/404
```

### 6.2 Audit giao diện bằng script (Playwright, không ước lượng)

Script tối thiểu phải đo, ở **mỗi** bề ngang (390 / 768 / 1024 / 1440):

1. `document.documentElement.scrollWidth - innerWidth > 1` → tràn ngang (liệt kê thủ phạm).
2. Mọi `a|button|input|select|label[for]` có `height < 40` khi `pointer: coarse`.
3. Mọi `input|textarea|select` có `font-size < 16` khi cảm ứng.
4. Phần tử cuộn: `scrollHeight > clientHeight` và `scrollTop` đổi được.
5. Phần tử `fixed|sticky` có che nội dung cuối trang hay không.
6. Ảnh chụp `fullPage` để **một bộ đọc ảnh độc lập** nhận xét bố cục (bắt lỗi mà số đo
   không thấy: khối lệch, mảng trống, chữ răng cưa).

### 6.3 Kiểm thử API thật (curl)

Luôn kiểm cả **nhánh quyền** và **nhánh dữ liệu xấu**, không chỉ happy path:

```bash
curl -s -b cookie.txt .../v1/users/page          # 200 + totalElements
curl -s -b cookie_engineer.txt .../v1/users/page # 1008 (đúng quyền)
curl -s -X PATCH .../v1/users/2/status -d '{"active":false}'   # tự khoá mình → 1008
```

### 6.4 Ghi lại bằng chứng

Mỗi vòng sửa để lại một file `docs/ux-visual/verification/<chủ-đề>.md` gồm: vấn đề đo
được (số liệu), thay đổi, bảng đo lại, lệnh đã chạy. Ảnh và script để trong `.audit/`.

---

## 7. Triển khai

### 7.1 Vòng lặp phát triển (local)

```bash
export JAVA_HOME=$HOME/.jdks/jbr-21.0.10
./mvnw -q -DskipTests package
cp target/<app>.war $WILDFLY/standalone/deployments/
# chờ log: WFLYSRV0016: Replaced deployment "…"
# frontend: npm run dev  (proxy /api → backend)
```

### 7.2 Production (Docker + nginx)

- Backend: WAR bind-mount vào `/opt/<app>/backend/deployments/ROOT.war`; restart container
  để WildFly deploy lại.
- Frontend: thư mục `dist` tĩnh do nginx phục vụ (`root …/frontend/dist`); `index.html`
  phải fallback về SPA khi vào đường dẫn con.
- **Trước khi thay**: sao lưu WAR + `dist` cũ (đường rollback), ghi lại mốc thời gian.
- **Sau khi thay**: kiểm

```bash
curl -o /dev/null -w "%{http_code}" https://<domain>/                    # 200
curl -o /dev/null -w "%{http_code}" https://<domain>/api/v1/<mới>         # 401 (có mặt, cần quyền)
# 401 = endpoint tồn tại; 404 = bản deploy chưa có route đó
docker logs <container> | grep -Ei "Deployed|ERROR" | tail
grep -o 'assets/index-[^"]*\.js' dist/index.html     # hash bundle khớp bản build
```

- Không đụng container/nginx của ứng dụng khác trên cùng máy.
- Nếu thay đổi có migration: chạy migration trước, backup DB, và nói rõ thứ tự rollback.

---

## 8. Checklist trước khi nói "xong"

- [ ] Đã chạy: type-check, unit test, build (cả hai phía nếu có sửa)
- [ ] Đã đo 390 / 768 / 1024 / 1440: không tràn ngang, chạm ≥ 40px, ô nhập ≥ 16px
- [ ] Đã thử cuộn tới phần tử cuối cùng
- [ ] Trạng thái rỗng / lỗi / đang tải đều có và đúng tiếng Việt
- [ ] Nhánh quyền đã thử bằng tài khoản thiếu quyền
- [ ] Không còn chuỗi tiếng Anh lộ ra UI
- [ ] File đã sửa ≤ 500 dòng; không thêm dependency
- [ ] Đã ghi tài liệu bằng chứng + nói rõ phần **chưa** kiểm chứng được
- [ ] Đã nêu bước tiếp theo cụ thể

---

## 9. Dùng cho dự án khác — giữ gì, đổi gì

**Giữ nguyên (đã kiểm chứng, dùng lại được ngay):** §2 nguyên tắc · §4 chuẩn backend ·
§5.1 luồng dữ liệu · §5.3 breakpoint · §5.4 khung trang danh sách · §5.7 popup ·
§5.8 cuộn · §5.10 lỗi tiếng Việt · §5.11 guard · §6 kiểm thử · §7 triển khai ·
§8 checklist · **L1** bảng lỗi trong `AGENT-LESSONS.md`.

**Phải đổi theo dự án mới:**

1. **Token màu & font** trong `styles/index.css` (giữ *tên* token, đổi *giá trị*).
2. **Ngưỡng breakpoint** nếu thiết kế mục tiêu khác — nhưng vẫn phải đo ở 4 bề ngang.
3. **Vai trò & `homeFor()`**, tên bảng / `entity` / `action` của audit log.
4. **Khung nội dung** (720/1100/1240) theo mật độ dữ liệu của dự án.
5. **Quy trình deploy** (§7) theo hạ tầng thật: Docker, systemd hay PaaS.

**Khi bắt đầu dự án mới, làm 3 việc này trước:** chốt bảng token + breakpoint vào
`styles/tokens.css` và §5.2–5.3; dựng 3 component lõi `EfSelect` / `EfDatePicker` /
`EfFilterPanel` (nguồn của phần lớn lỗi mobile); viết script audit Playwright (§6.2)
**trước** khi làm trang đầu tiên để mỗi vòng sửa đều có số đo.

---

## 10. Phụ lục

**`AGENT-LESSONS.md`** (cùng thư mục) chứa hai phần tách riêng để mỗi file dưới 500 dòng:

- **L1 — Bảng lỗi đã từng gặp:** 14 triệu chứng → nguyên nhân thật → cách sửa. Tra khi
  gặp hiện tượng lạ (trắng trang, không cuộn, popup vô hình, mã bị bẻ dòng…).
- **L2 — Dặn dò người làm dự án:** cách giao việc, dữ liệu/môi trường, bảo mật khi
  deploy, cách dùng nhiều AI đánh giá, và checklist 15 phút trước dự án mới.

**`ai-playbook/`** (cùng thư mục) là bộ quy trình dùng lại cho **dự án khác**: 8 bước từ
khảo sát đến vận hành, luật bắt buộc cho AI, mẫu prompt và 5 mẫu tài liệu (BRD, ADR,
hợp đồng API, biên bản kiểm chứng, AGENT.md). Dự án này là một lần áp dụng bộ đó;
khi mở dự án mới thì copy thư mục `ai-playbook/` sang rồi làm theo `ai-playbook/README.md`.
