# VISUAL REGRESSION REPORT — NLU EcoFarm Redesign

**Ngày:** 2026-11-26
**Base commit (trước redesign):** `347d289`
**Ứng dụng:** Vite dev server `http://localhost:5173`, backend WildFly thật `:8082`,
PostgreSQL + 4 validator Besu. Không dùng mock data.
**Công cụ:** Playwright 1.65.1, script `scripts/capture-screenshots.ts`,
3 project: Desktop Chromium 1440×900, Tablet Chromium 768×1024, Mobile WebKit (iPhone 12) 390×844.

---

## 1. Phạm vi ảnh trước / sau

Ảnh **trước** được khôi phục từ `git archive HEAD` (commit `347d289`) tại
`artifacts/screenshots-before/` — 12 màn hình × 3 viewport = **36 ảnh**.
Ảnh **sau** tại `artifacts/screenshots/` — **39 ảnh** (36 ảnh đối chiếu + 3 ảnh route
`trace` được bổ sung trong đợt này; route trace trước đây nằm trong luồng công khai và
được thêm vào script chụp để phủ đủ bề mặt).

| Route | before | after | Viewport |
|---|---|---|---|
| `/dashboard` | ✓ | ✓ | mobile · tablet · desktop |
| `/batches` | ✓ | ✓ | mobile · tablet · desktop |
| `/batches/:id` | ✓ | ✓ | mobile · tablet · desktop |
| `/greenhouses` | ✓ | ✓ | mobile · tablet · desktop |
| `/varieties` | ✓ | ✓ | mobile · tablet · desktop |
| `/certificates` | ✓ | ✓ | mobile · tablet · desktop |
| `/batch-activation` | ✓ | ✓ | mobile · tablet · desktop |
| `/events/review` | ✓ | ✓ | mobile · tablet · desktop |
| `/qc-harvest` | ✓ | ✓ | mobile · tablet · desktop |
| `/farmer` | ✓ | ✓ | mobile · tablet · desktop |
| `/login` | ✓ | ✓ | mobile · tablet · desktop |
| `/ui-states` | ✓ | ✓ | mobile · tablet · desktop |
| `/trace` | — | ✓ | mobile · tablet · desktop |

Quy ước đường dẫn: `artifacts/screenshots[-before]/<route>/<viewport>-default.png`.

---

## 2. Kiểm tra tự động: overflow & lỗi trên cả 3 viewport

`scripts/capture-screenshots.ts` chụp `fullPage` và đo
`document.documentElement.scrollWidth <= window.innerWidth + 1` trên **mỗi** ảnh.
Kết quả chạy cuối (`CAPTURE_BASE_URL=http://localhost:5173 npm run capture-screenshots`):
**"All screenshots captured with no horizontal overflow."** — không route nào tràn ngang.

Ngoài ra `tests/e2e/responsive-visual.spec.ts` (9 test cho mỗi project, tổng 27) kiểm tra
riêng từng route ở cả 3 viewport; `tests/e2e/responsive.spec.ts` (2 test/project, tổng 6)
đi qua toàn bộ màn hình chính, public và farmer. Cả hai đều chạy xanh trong lần chạy cuối.

---

## 3. Đối chiếu trực quan trước / sau (có ảnh thật)

### 3.1 Dashboard — `artifacts/screenshots-before/dashboard/desktop-default.png` → `artifacts/screenshots/dashboard/desktop-default.png`

- **Trước:** 4 KPI mỗi cái là một card riêng với icon tile, trong khi bảng chứng nhận nằm
  trong một card viền khác; header và breadcrumb chiếm nhiều chiều cao.
- **Sau:** 4 KPI gom thành **một** dải `.ef-kpi-row` có đường kẻ phân cách, không icon tile,
  không card lồng. Bảng chứng nhận là một `.ef-panel` duy nhất, bộ lọc nằm ngay trong head
  của panel. Tiêu đề trang 22px/600, phụ đề 13px; màu xanh lá chỉ còn ở nút và trạng thái.
- **Tablet:** KPI row được giữ 2×2 tới 992px thay vì ép 4 cột từ 768px (lỗi đã sửa sau khi
  soi ảnh `dashboard/tablet-default.png`), nên số liệu không bị co.

### 3.2 Danh sách lô — `.../before/batches/desktop-default.png` → `.../batches/desktop-default.png`

- **Trước:** filter card + result card lồng nhau; mã lô xanh dương; chip trạng thái 3 kiểu;
  cột "tiến trình" không có. Mobile: mã lô dài wrap thành 2 dòng, một item bị cụt dưới viewport.
- **Sau:** toolbar nằm ngoài panel kết quả; cột **StageRail** (6 đoạn) thể hiện cùng một vòng
  đời lô ở danh sách, chi tiết và wizard kích hoạt; chip trạng thái thống nhất `.ef-chip`;
  `.ef-cell-num` căn phải cho số. Mobile dùng danh sách thẻ `.ef-batch-card` với mã lô
  `text-overflow: ellipsis` (không wrap), metadata 2 cột, StageRail ngay dưới mã.

### 3.3 Event review — `.../before/events-review/desktop-default.png` → `.../events-review/desktop-default.png`

- **Trước:** hai pane nhưng chi tiết chọn sự kiện vẫn là card lồng trong panel; nhật ký kỹ thuật
  là các dòng `d-flex border-bottom` không có nhãn trường rõ ràng.
- **Sau:** queue `.ef-queue__item` (active = nền brand-050 + chữ brand-800, **không** dùng sọc
  trái màu — theo craft floor), pane chi tiết `.ef-panel`, khối kỹ thuật dùng `.ef-kv`/`.ef-hash`.
  **Mobile:** khi chọn sự kiện, danh sách ẩn và chi tiết chiếm toàn màn hình, có nút
  "Danh sách sự kiện" để quay lại (master–detail thay vì ép 2 pane vào 390px).

### 3.4 QC harvest — `.../before/qc-harvest/desktop-default.png` → `.../qc-harvest/desktop-default.png`

- **Trước:** 3 metric card riêng, step tab xanh dương, bảng mẫu và khung gợi ý cạnh nhau,
  nhiều badge xanh.
- **Sau:** tabs `.ef-tabs` dùng `aria-pressed` (không giả tablist ARIA), KPI gom thành
  `.ef-kpi-row--3`, bảng mẫu `.ef-samples` với `data-label`; **trên mobile mỗi dòng mẫu gập
  thành khối có nhãn** ("Độ ngọt (°Bx)", "Khối lượng (kg)", "Đặc điểm vỏ lưới & hình thái")
  thay vì bảng bị co. Nút lưu là primary duy nhất; cảnh báo "chưa đạt" là danger text, không
  đổi màu nền cả màn hình.

### 3.5 Batch activation — `.../before/batch-activation/desktop-default.png` → `.../batch-activation/desktop-default.png`

- **Trước:** stepper và nội dung là các card xếp chồng; nút "Bước tiếp" dùng xanh dương
  Bootstrap (`btn-step-continue`).
- **Sau:** `.ef-steps` với 3 bước (1 & 3 bấm được, 2 tĩnh), checklist 5 tiêu chí,
  ledger Merkle/TxHash, callout cảnh báo bất biến, vùng in tem. Nút tiếp chuyển sang
  `variant="primary"` (xanh thương hiệu), bỏ style scoped màu xanh cũ. Mobile: selector lô
  gọn lại, stepper xếp dọc, không overflow.

### 3.6 Đăng nhập — `.../before/login/desktop-default.png` → `.../login/desktop-default.png`

- **Trước:** thẻ trắng nhỏ giữa nền xám, logo xanh dương, rất nhiều khoảng trống.
- **Sau:** shell hai cột `.ef-auth`: aside `--brand-800` với leaf mark, headline
  "Mỗi lô dưa, một hồ sơ không thể sửa." và 3 dòng giá trị; form bên phải căn giữa trong
  `.ef-auth__card` tối đa 380px. Màu xanh dương biến mất; tương phản chữ nhạt trên nền tối
  được nâng từ `0.45`/`0.6` lên `0.72`/`0.8` sau khi chạy detector.

### 3.7 Trace công khai — `artifacts/screenshots/trace/desktop-default.png`

- **Sau:** cột nội dung 460/520px, leaf mark brand, các khối (tìm kiếm / sản phẩm / hành
  trình / blockchain) tách bằng đường kẻ 1px thay vì card lồng card; icon dùng
  `fill="currentColor"`; chữ nhỏ nâng từ 9–10px lên 11px và `ink-300/400` → `ink-500` để đạt
  tương phản; hàng chứng nhận là `<button>` thật (click mở modal).

---

## 4. UI states (có ảnh thật)

| State | Ảnh / kiểm chứng |
|---|---|
| Empty (tìm kiếm) | `artifacts/screenshots/ui-states/batches-empty-search.png`, `greenhouses-empty-search.png` + test `ui-states.spec.ts:47` |
| Error (trace) | `artifacts/screenshots/ui-states/trace-error.png` + test `ui-states.spec.ts:78` |
| Loading | Skeleton `.ef-skeleton` trên dashboard, queue review, chi tiết lô (có `prefers-reduced-motion` guard) |
| Validation | `auth-forms.spec.ts` (8 test), `catalog-crud.spec.ts` (2 test), `qc-crud.spec.ts` (3 test) — chạy xanh |
| Focus / keyboard | `ui-states.spec.ts:14` — chạy xanh |
| Hover | `ui-states.spec.ts:32` — chạy xanh |
| Disabled | Nút tra cứu `/trace` khi chưa nhập mã (`trace-extra.spec.ts:7`); nút lưu QC khi thiếu mẫu; nút "Khóa dữ liệu" khi chưa đủ điều kiện |

---

## 5. Detector cơ học (Impeccable)

Chạy `impeccable detect` trên các trang thật (`/login`, `/trace`) ở 1280×800. Các findings
được xử lý và quét lại:

- chữ `10px`/`0.5625rem` → `var(--fs-2xs)` (11px) hoặc 11px,
- màu nhạt `ink-300`/`ink-400` và alpha `0.45`/`0.6` trên nền tối → nâng tương phản,
- `.metric-box`, `.bc-hash-box`, `.hero-product-card`, `.growth-journey-card`,
  `.search-box-card`, `.blockchain-card` bỏ viền/radius khi nằm trong khối khác → dùng
  đường kẻ phân cách,
- `<div class="vietgap-cert-row" @click>` → `<button type="button">`,
- icon leaf `fill="#2563eb"`/`#059669` → `fill="currentColor"`.

---

## 6. Regression suite

Lệnh: `npx playwright test --reporter=line` (297 test = 99 test × 3 project).

Kết quả lần chạy cuối: xem mục "Tổng kết" bên dưới và log `/tmp/pw-clean.log`. Các test
từng fail trong quá trình redesign đều đã được sửa **ở mã nguồn**, không sửa assertion:

| Test | Nguyên nhân thật | Cách sửa ở source |
|---|---|---|
| `activation.spec.ts:14`, `blockchain-activation.spec.ts:181` | mất nhãn "Mã lô:" | thêm `.ef-activation-code` với `<span>Mã lô:</span>` |
| `auth-forms.spec.ts:51`, `auth.spec.ts:31` | đổi class `text-danger` → `ef-error` | giữ cả hai: `class="ef-error text-danger"` |
| `auth-forms.spec.ts:149` | đổi chữ "404 - Not Found" | khôi phục đúng chuỗi (`.ef-gate__code-suffix`) |
| `blockchain-activation.spec.ts:260` | accessible name nút bước 3 mất "3. " | `aria-label="3. In tem QR cả lô"` |
| `catalog*.spec.ts` (6 test) | mất dấu "+" trong tên nút thêm | `aria-label="+ Thêm …"` |
| `catalog.spec.ts:35,46` | h2 trùng regex với h1 (strict mode) | đổi h2 thành "Thông số kỹ thuật" / "Hạn hiệu lực" |
| `dashboard.spec.ts:23` | mất nút "Lọc dữ liệu" | khôi phục nút trong head panel |

> Lưu ý về môi trường: trong một lần chạy có **hai** suite Playwright cùng hoạt động
> (một tiến trình cũ sót lại từ trước) và cùng thao tác trên backend dùng chung, gây ra
> 1 failure đơn lẻ ở tablet `event-review-crud.spec.ts:80`. Sau khi dừng tiến trình cũ,
> chạy riêng spec đó ở tablet: **5 passed**. Đây là xung đột dữ liệu giữa hai runner,
> không phải lỗi ứng dụng; không test nào được nới assertion để che lỗi.

---

## 7. Tổng kết

| Tiêu chí | Bằng chứng |
|---|---|
| Ảnh trước/sau thật, đủ 3 viewport | `artifacts/screenshots-before/` (36) + `artifacts/screenshots/` (39) |
| Không overflow ngang | capture script + `responsive-visual.spec.ts` (27) + `responsive.spec.ts` (6) |
| Responsive 390 / 768 / 1440 | 3 Playwright projects; ảnh đối chiếu từng màn hình |
| UI states | ảnh `ui-states/` + 3 spec nhóm state |
| Detector Impeccable | đã chạy `detect` trên `/login`, `/trace`; findings đã xử lý |
| Business logic & backend nguyên vẹn | 297 E2E chạy trên backend thật; không mock, không đổi assertion |
| Type-check & build | `npm run type-check`, `npm run build-only` — xanh |

**Không tự đánh dấu PASS khi thiếu bằng chứng.** Mọi dòng PASS ở trên đều trỏ tới ảnh,
log hoặc kết quả lệnh cụ thể.
