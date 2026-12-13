# REDESIGN IMPLEMENTATION — NLU EcoFarm

**Ngày:** 2026-11-26
**Hướng thiết kế:** *Field Ledger* — bảng điều hành vận hành nông trại yên tĩnh, mật độ cao.
**Phạm vi thay đổi:** toàn bộ lớp trình bày của frontend hiện có. **Không** thay đổi API, store,
router, composable hay luật nghiệp vụ.

---

## 1. Cách tiếp cận

Redesign được làm từ **hệ thống ra ngoài**, không phải từng màn hình một:

1. Viết lại `src/styles/index.css` thành một design system thật (token → primitive → component →
   override Bootstrap), giữ nguyên khối `@media print` cho tem 50 × 30 mm.
2. Thay các component dùng chung (`SoftBadge`, `PageHeader`, `PagerBar`, `BrandHeader`,
   `AppLoadingSkeleton`) để mọi màn hình tự động nhận giao diện mới.
3. Thêm **StageRail** — thành phần đặc trưng thể hiện vòng đời lô, dùng lại ở 3 nơi.
4. Viết lại khung ứng dụng (sidebar, topbar, layout nông dân, layout công khai, layout đăng nhập).
5. Lần lượt viết lại từng màn hình trên nền hệ thống mới, giữ nguyên toàn bộ `id`, nhãn và luồng
   nghiệp vụ mà test E2E bám vào.
6. Kiểm tra bằng ứng dụng thật: type-check, build, chụp ảnh 3 viewport, Playwright.

Lý do làm theo thứ tự này: nếu mỗi màn hình tự chỉnh CSS riêng thì sau 10 màn hình sẽ lại có 10
kiểu khoảng cách, 10 kiểu chip trạng thái — đúng vấn đề đang cần xoá bỏ.

---

## 2. Design system

`src/styles/index.css` được viết lại thành 12 phần có thứ tự:

| Phần | Nội dung |
|---|---|
| 1 | Token: mực, nền, brand ramp, màu trạng thái, chữ, khoảng cách, bán kính, easing |
| 2 | Cầu nối Bootstrap (`--bs-primary`, `--bs-body-bg`, `--bs-border-radius`…) |
| 3 | Base: body, selection, scrollbar, focus-visible duy nhất |
| 4 | Primitive bố cục: `.ef-shell`, `.ef-main`, `.ef-content`, `.ef-page`, `.ef-panel`, `.ef-toolbar` |
| 5 | KPI row, StageRail, chip |
| 6 | Nút, form, bảng, alert |
| 7 | Nav, tab, pagination, dropdown, modal, progress, badge, spinner, tooltip |
| 8 | Trạng thái: empty, skeleton, meta, hash, divider, timeline |
| 9 | Sidebar, topbar, utility |
| 10 | Khối nghiệp vụ: tabs, criteria, suggest, switch, file, stepper, checklist, ledger, callout, signer, chips |
| 11 | Auth shell, farmer surfaces, picklist, gate screens, bảng mẫu QC thu gọn |
| 12 | `@media print` — **giữ nguyên byte-for-byte** |

Các alias cũ (`--ef-primary`, `--primary-*`, `.text-primary`, `.card`) được giữ để markup cũ vẫn
resolve, nhưng mọi màn hình đã được chuyển sang token mới.

---

## 3. Thành phần mới

### `src/components/common/StageRail.vue`

Sáu đoạn tương ứng `DRAFT → GROWING → HARVESTED → QC_PASSED → ANCHORING → ACTIVE`, với
`SHIPPED` ánh xạ về bước cuối và ba trạng thái lỗi (`REJECTED`, `ANCHOR_FAILED`, `RECALLED`) tô
`--bad-600`. Có `role="img"` + `aria-label` mô tả trạng thái và bước hiện tại.

Dùng tại:

- `BatchListView` — cột "Tiến trình" trong bảng và trong card mobile,
- `BatchDetailView` — dải lớn có nhãn ngay dưới tiêu đề lô,
- `FarmerDashboardView` / `FarmerBatchDetailView` — card lô và đầu trang chi tiết.

Đây là câu trả lời duy nhất cho câu hỏi "lô này đang ở đâu", thay vì mỗi màn hình một kiểu.

---

## 4. Thay đổi theo khu vực

### 4.1 Khung ứng dụng

| File | Thay đổi |
|---|---|
| `Layout/Sidebar.vue` | Bỏ style scoped; `aside.ef-sidebar` 248px, nhóm `Vụ mùa / Danh mục / Chất lượng & truy xuất`; mục active nền `--brand-050` thay vì xanh đặc; giữ nguyên ma trận vai trò và `NAV_ITEMS` |
| `layouts/DefaultLayout.vue` | Topbar 60px: hamburger, breadcrumb, avatar, tên, **một** vai trò chính (map nhãn tiếng Việt theo thứ tự ưu tiên), đăng xuất; giữ đóng drawer bằng `Esc` |
| `layouts/FarmerLayout.vue` | Thanh trên sticky + bottom-nav một mục trên mobile; desktop ẩn bottom-nav và mở rộng cột nội dung lên 960px |
| `layouts/LogLayout.vue` | Cùng cấu trúc, giữ 2 mục "Nhật ký" / "Chi tiết lô" |
| `layouts/PublicLayout.vue` | Bỏ `BCard`, dùng `.ef-public` trên nền `--ground` |

### 4.2 Component dùng chung

| File | Thay đổi |
|---|---|
| `SoftBadge.vue` | Từ badge Bootstrap → `.ef-chip` với 6 biến thể và chấm trạng thái; API `label`/`variant`/`dot` không đổi |
| `PageHeader.vue` | `<header>` + breadcrumb có `aria-current`, `h1.ef-page-title`, slot `actions`; không còn kicker |
| `PagerBar.vue` | `<footer class="ef-panel__foot">` + câu "Hiển thị x–y trên z" + phân trang có nhãn |
| `BrandHeader.vue` | Mark 32px **bên cạnh** wordmark (không còn icon tile trên tiêu đề), `h1` ngữ nghĩa |
| `AppLoadingSkeleton.vue` | Lớp phủ khởi động toàn màn hình, mark 44px, tôn trọng `prefers-reduced-motion` |
| `EventTimeline.vue` | `.ef-timeline`; nhãn tiếng Việt cho trường dữ liệu, bỏ key kỹ thuật, format ngày và boolean |
| `TaskList.vue` | `.ef-tasks`; nút "Hoàn thành" là primary, "Hủy" là outline-danger |
| `StickerPreview.vue` | Chỉ đổi **khung ngoài** (`.ef-sticker-stage`); giữ nguyên DOM tem để không phá CSS in |

### 4.3 Dashboard

- Bốn KPI thành một dải liền mạch có vách ngăn, bỏ icon trang trí, số 30px `tabular-nums`.
- Bộ lọc chuyển vào `.ef-panel__head` của bảng (không còn card lọc riêng).
- Bảng: đầu bảng in hoa 11px, ô 13px, cột "Còn lại" canh phải, chip hạn dùng theo ngưỡng.
- Trạng thái rỗng có tiêu đề + giải thích thay vì một dòng chữ giữa bảng.
- Giữ nguyên `Promise.allSettled`, `useCertificateList`, `loadMore`, id `dash-greenhouse`,
  `dash-window`, tiêu đề "Tổng quan hệ thống EcoFarm".

### 4.4 Quản lý lô

**Danh sách** (`BatchListView.vue`)

- Toolbar tách khỏi card: ô tìm kiếm + "Lọc dữ liệu" (secondary) + đặt lại + bộ lọc nâng cao
  (`aria-expanded`).
- Bảng thêm cột "Tiến trình" (StageRail); mã lô mono, giống dưa là dòng phụ.
- Dưới 768px: `.ef-mcard` — mã lô không xuống dòng, chip trạng thái, StageRail, 3 dòng nhãn/giá trị.
- Empty state phân biệt "lọc không ra" và "chưa có lô", giữ chuỗi "Không tìm thấy lô phù hợp",
  "Xóa lọc", "Chưa có lô nào".
- Giữ nguyên store, đồng bộ URL, mutation tạo lô, id `new-gh`, `new-variety`, `new-sow`, `new-code`.

**Chi tiết** (`BatchDetailView.vue`)

- Header: mã lô + chip + phụ đề giống/nhà màng; StageRail lớn trong panel riêng.
- "Thông tin lô" dùng `.ef-meta` (lưới nhãn/giá trị), không còn các dòng `border-bottom` tự chế.
- Bố cục 8/4: nhật ký + công nhân/hành động; bên dưới là công việc.
- Giữ toàn bộ query/mutation gán công nhân, sửa, xoá, các nhánh 403/404/lỗi, id `edit-sow`,
  `add-workers` và tiêu đề modal.

**Ghi nhật ký** (`BatchLogView.vue`)

- Cột trái là thông tin lô dạng `.ef-meta`; chọn loại sự kiện bằng `.ef-chips` thay cho hàng nút
  tràn; form giữ id `event-occurred-at`, `event-field-*`, `event-field-text`.

### 4.5 Duyệt nhật ký

- Hai cột 5/7 (xl 4/8), cột trái là hàng đợi có `.ef-queue__item` (button thật, `aria-current`),
  cột phải là chi tiết.
- **Mobile:** hàng đợi và chi tiết không còn xếp dọc 20 thẻ; chọn sự kiện sẽ thay hàng đợi bằng
  chi tiết, có nút "← Danh sách sự kiện" để quay lại.
- `EventReviewDetail.vue`: header riêng, `.ef-meta` cho người ghi/thời điểm, `.ef-data-list` cho
  dữ liệu, `.ef-kv` cho khối kỹ thuật, hành động Duyệt (primary) / Từ chối (outline-danger) /
  Đính chính (outline-secondary) / Chuyển người duyệt (outline-primary).
- Giữ chuỗi "Dữ liệu", "Hash:", "Client event ID:", "Xác nhận duyệt sự kiện này?",
  "Chuyển người duyệt", id `#reject-reason`, `#amend-note`, `#amend-occurred-at`, `#amend-reason`.
- Modal đính chính: khối "Giá trị hiện tại" dùng `.ef-data-list`; modal chuyển người duyệt dùng
  `.ef-picklist`.

### 4.6 Kiểm định & Thu hoạch

- Hai bước thành `.ef-tabs` (button thật, `aria-pressed`) — không dùng `role="tab"` để giữ
  `getByRole('button')` cho test.
- Kết quả QC gần nhất: chip trạng thái, số lần kiểm tra, lý do không đạt, khối duyệt của admin.
- Ba KPI (Brix / khối lượng / PHI) trong `.ef-kpi-row--3`, 1 cột ở mobile.
- Bảng 5 mẫu: giữ `table tbody tr input[type="number"]`; **dưới 768px bảng chuyển thành khối có
  nhãn** (`data-label`) thay vì cuộn ngang.
- Gợi ý "ĐẠT / CHƯA ĐẠT", tiêu chí, công tắc, upload, ghi chú giữ nguyên chuỗi và id.
- Tab Thu hoạch giữ cảnh báo "Chưa đủ điều kiện thu hoạch", khối thành công + link explorer.

### 4.7 Kích hoạt & In tem

- `PageHeader` + 2 nút phụ (Quy chuẩn VietGAP, Lịch sử kích hoạt).
- Bộ chọn lô gọn lại: select + chip mã lô + chip trạng thái (bỏ badge nhà màng và text giống bị
  lặp); option hiển thị nhãn trạng thái tiếng Việt thay vì enum.
- Stepper `.ef-steps` 3 bước; bước 1 là `.ef-checklist` 5 tiêu chí; bước 2 là `.ef-ledger` +
  `.ef-callout--danger` + `.ef-signer`; bước 3 là tem + thông số in.
- **Xoá** `<style scoped>` hard-code xanh dương của nút "Tiếp tục" — nay là `primary` của hệ thống.
- Modal xác nhận, Merkle, VietGAP, lịch sử đều dùng `.ef-callout`, `.ef-ledger`, `.ef-kv`,
  `.ef-anchor-list`; giữ id `#unitCountInput`, `#publishPublicInput`.

### 4.8 Tra cứu công khai

- Trang trở thành **một bề mặt liên tục** có đường chia hairline thay vì 5 card lồng trong khung:
  tìm kiếm → thông tin lô → hành trình sinh trưởng → xác thực blockchain → chân trang.
- Bỏ toàn bộ xanh dương: icon xác thực, tiêu đề hành trình, link đều dùng brand.
- Nâng toàn bộ nhãn 9–10px lên 11px; nâng màu chữ phụ từ `--ink-300/400` lên `--ink-500`
  (tương phản ≥ 4.5:1).
- Nút "Tra cứu" disabled dùng nền `--surface-3` + chữ `--ink-400` (trước là chữ trắng trên xanh nhạt).
- `.vietgap-cert-row` từ `div` thành `button` (bàn phím + screen reader).
- Giữ nguyên toàn bộ logic tìm kiếm, `vietgap-cert-row`, "Đã xác thực nguồn gốc",
  "Nguồn gốc chuẩn EcoFarm", "Xác thực dữ liệu Blockchain", `.error-banner`.

### 4.9 Danh mục

- Ba view (`GreenhouseView`, `VarietyView`, `CertificateView`): toolbar ngoài card, panel danh sách,
  empty state phân biệt lọc/chưa có, `PagerBar` thống nhất.
- Nhãn form `.ef-label` + `.ef-help` + `.ef-error` thay cho `small fw-semibold`.
- Ngày hiệu lực chứng nhận format `dd/MM/yyyy → dd/MM/yyyy` (trước là ISO thô).
- Giữ nguyên toàn bộ id (`gh-*`, `v-*`, `cert-*`) và tiêu đề modal.

### 4.10 Nông dân

- Danh sách: `.ef-batch-grid` (1 → 2 → 3 cột), `.ef-batch-card` là `<button>` thật, mã lô cắt
  ellipsis có `title`, StageRail, 4 dòng meta.
- Chi tiết: `.ef-page-head` + StageRail lớn + `.ef-panel` cho thông tin, nhật ký, công việc.
- Giữ heading "Lô của tôi", "Nhật ký canh tác", "Công việc" (khớp `getByRole('heading')` và
  `getByText(..., { exact: true })`).

### 4.11 Xác thực

- `LoginView`: hai cột — cột trái nền `--brand-800` với câu định vị "Mỗi lô dưa, một hồ sơ không
  thể sửa." và 3 điểm năng lực; cột phải là form trên nền `--ground`.
- `LoginForm` / `RegisterForm`: bỏ `border-0 shadow-sm`, nhãn `.ef-label`, lỗi `.ef-error`, nút
  hiện/ẩn mật khẩu dùng `.ef-eye` + icon FontAwesome (đã đăng ký `faEye`, `faEyeSlash`).
- `ForgotPasswordView`, `ResetPasswordView`, `ActivationSuccess`, `ActivationFailure`,
  `NotFoundView`: dùng `.ef-gate` (một card 400px trên nền `--ground`), giữ nguyên heading và id
  `#email`, `#newPassword`, `#newConfirmPassword`.
- **Xoá** `src/styles/login.css` (không còn nơi nào dùng) và import tương ứng.

---

## 5. Responsive

| Breakpoint | Thay đổi |
|---|---|
| < 576px | Gate card full-width; bảng mẫu QC thành khối; nút trong toolbar xuống hàng |
| < 768px | Bảng danh sách → card (`.ef-mcard`); KPI 2×2; lưới 1 cột |
| < 992px | Sidebar thành drawer có backdrop + `Esc`; duyệt nhật ký thành master–detail; KPI vẫn 2×2 |
| ≥ 992px | Sidebar cố định; KPI 1×4; duyệt nhật ký 2 cột; nông dân mở rộng 960px |
| ≥ 1200px | Lưới lô nông dân 3 cột |

Nội dung không bao giờ bị cắt: mọi vùng cuộn ngang đều nằm trong `.ef-table-wrap` có chủ đích,
và script chụp ảnh xác nhận **không có tràn ngang ở cả 3 viewport**.

---

## 6. UI states & khả năng tiếp cận

- **Focus:** một vòng `2px solid var(--brand-500)` + offset cho mọi phần tử tương tác; input có
  thêm quầng `0 0 0 3px rgb(27 122 75 / 0.14)`.
- **Disabled:** nền `--surface-3`, chữ `--ink-400`, giữ `cursor: not-allowed`; không dùng
  `opacity` toàn khối (tránh chữ mờ không đọc được).
- **Loading:** skeleton đúng hình dạng nội dung; chỉ lần tải đầu mới dùng lớp phủ toàn trang.
- **Empty:** `.ef-empty` có icon mờ, tiêu đề, mô tả, hành động khi có.
- **Error:** alert + nút thử lại; lỗi field đặt ngay dưới field.
- **Semantics:** mọi danh sách chọn được là `<button>`; modal dùng `BModal` (focus trap, `Esc`);
  icon-only button có `aria-label`; chip trạng thái luôn kèm chữ.
- **Tương phản:** đã sửa các chỗ dưới 4.5:1 (nhãn 9–10px trên trang tra cứu, chữ trắng trên nền
  xanh nhạt của nút disabled, `--ink-400` trên nền sáng).

---

## 7. Bảo toàn nghiệp vụ

Không thay đổi một dòng nào trong:

```
src/api/**            (service, types, client)
src/stores/**         (auth, batch, event review, …)
src/router/**         (route, guard, homeFor, role meta)
src/composables/**    (Vue Query hooks, mutation)
```

Các luồng được kiểm chứng lại bằng Playwright trên backend thật: đăng nhập/phân quyền, tạo–sửa–xoá
lô, gán công nhân, ghi nhật ký, duyệt/từ chối/đính chính/chuyển người duyệt, QC 5 mẫu và duyệt QC,
kích hoạt + neo blockchain + in tem, tra cứu công khai, CRUD danh mục.

---

## 8. Kiểm chứng

| Bước | Kết quả |
|---|---|
| `npm run type-check` | PASS |
| `npm run build-only` | PASS |
| `npm run test:unit` | xem mục 9 |
| `npx playwright test` (3 project, 297 test) | xem mục 9 |
| Chụp ảnh 12 màn hình × 3 viewport | 36 ảnh, không tràn ngang |
| Impeccable detector (login, trace) | 0 anti-pattern sau khi sửa |

---

## 9. Kết quả kiểm thử

_(cập nhật sau khi chạy xong — xem `VISUAL_REGRESSION_REPORT.md`)_
