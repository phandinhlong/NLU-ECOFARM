> ⚠️ **TÀI LIỆU NÀY ĐÃ CŨ.** Hướng "Field Ledger" mô tả bên dưới đã được thay bằng hướng
> "Tự điển khổ lớn". Nguồn sự thật hiện tại là `DESIGN.md` và `src/styles/index.css`.
> Giữ file này chỉ để tham khảo lịch sử, không dùng làm chuẩn để code.

---

# EcoFarm — Design System

> Hướng thiết kế: **Field Ledger** — một bảng điều hành vận hành nông trại yên tĩnh, mật độ cao.
> Một màu xanh thực vật duy nhất giữ vai trò hành động và bản sắc; màu trạng thái chỉ mang nghĩa.
> Độ nổi (elevation) được khai báo **một lần** bằng đường viền hairline; bóng đổ chỉ dành cho lớp phủ.

Nguồn sự thật duy nhất của hệ thống là `src/styles/index.css`. Mọi màn hình dùng lại token và
primitive trong file này; không màn hình nào tự định nghĩa màu, cỡ chữ hay khoảng cách riêng.

---

## 1. Nguyên tắc

1. **Một hành động chính mỗi ngữ cảnh.** Trong một màn hình chỉ có đúng một nút `primary` đặc.
2. **Đường viền thay cho bóng đổ.** Bề mặt phẳng, phân tầng bằng `--line`; bóng chỉ cho modal,
   dropdown, popover.
3. **Một thang chữ, hai trọng lượng.** 400 cho nội dung, 500–600 cho tiêu đề và số liệu.
4. **Màu có vai trò, không có trang trí.** Xanh = thương hiệu + hành động. Hổ phách = cần chú ý.
   Đỏ = lỗi/từ chối. Xanh lam = thông tin. Không dùng màu để "làm đẹp".
5. **Mật độ có nhịp.** Khoảng cách chỉ lấy từ thang 4px; không có `13px`, `18px` tuỳ hứng.
6. **Tiếng Việt là công dân hạng nhất.** Line-height 1.5 cho thân bài, 1.25 cho tiêu đề, không
   chữ in hoa cho câu dài, `letter-spacing` chỉ dùng cho nhãn nhỏ.

---

## 2. Token

### 2.1 Mực & nền

| Token | Giá trị | Dùng cho |
|---|---|---|
| `--ink-900` | `#14201a` | Tiêu đề, số liệu, nội dung chính |
| `--ink-700` | `#33413a` | Nội dung phụ quan trọng, giá trị bảng |
| `--ink-500` | `#5c6b62` | Nhãn, mô tả, metadata |
| `--ink-400` | `#78867d` | Chú thích mờ, placeholder |
| `--ink-300` | `#9aa79f` | Đường dẫn ít dùng, số thứ tự mờ |
| `--ground` | `#f5f7f4` | Nền ứng dụng (hơi ngả xanh, không xám lạnh) |
| `--surface` | `#ffffff` | Bề mặt panel, sidebar, topbar |
| `--surface-2` | `#fafbf9` | Đầu bảng, khối phụ trong panel |
| `--surface-3` | `#f1f4ef` | Trạng thái disabled, vùng chờ |
| `--line` | `#e3e8e2` | Hairline mặc định |
| `--line-strong` | `#ccd5cd` | Viền input, viền hover |

### 2.2 Xanh thực vật (bản sắc + hành động)

`--brand-800 #0c452b` · `--brand-700 #0f5233` · `--brand-600 #14603c` · `--brand-500 #1b7a4b`
· `--brand-300 #7fb695` · `--brand-100 #d8e9dc` · `--brand-050 #eaf3ec`

- `--brand-600` là màu hành động chính (nút primary, mark thương hiệu).
- `--brand-700` cho chữ link trên nền sáng (đạt tương phản AA).
- `--brand-050` cho trạng thái active của điều hướng và hàng đang chọn.

### 2.3 Trạng thái

| Vai trò | 600 | 050 | 700 | Dùng cho |
|---|---|---|---|---|
| Success | `#0e7a5f` | `#e5f4ef` | `#0a5d47` | Đã duyệt, đạt QC, đã neo |
| Warning | `#9a5b0b` | `#fbf1e2` | `#7d4a09` | Chờ duyệt, sắp hết hạn |
| Danger | `#a9261f` | `#fbeceb` | `#8c1f19` | Từ chối, lỗi, đã thu hồi |
| Info | `#2b5b86` | `#eaf1f7` | `#244c71` | Ghi chú trung tính, hướng dẫn |

Màu hổ phách `--amber-600 #b45309` là điểm nhấn phụ (dưa lưới), chỉ dùng cho nhãn/chi tiết nhỏ,
không bao giờ làm nền lớn.

### 2.4 Chữ

| Token | Cỡ | Dùng cho |
|---|---|---|
| `--fs-2xs` | 11px | Nhãn bảng in hoa, chip nhỏ |
| `--fs-xs` | 12px | Nhãn form, metadata, ghi chú |
| `--fs-sm` | 13px | Thân bảng, mô tả panel |
| `--fs-base` | 14px | Thân bài mặc định |
| `--fs-md` | 15px | Đoạn văn dài, nội dung công khai |
| `--fs-lg` | 18px | Tiêu đề khối trong trang |
| `--fs-xl` | 22px | Tiêu đề trang (`.ef-page-title`) |
| `--fs-2xl` | 28px | Tiêu đề trang công khai / landing |

Font: system sans (Segoe UI / Roboto / Noto Sans) — hiển thị tiếng Việt chuẩn trên mọi nền tảng.
Mono: `ui-monospace` cho mã lô, hash, TxHash.

### 2.5 Khoảng cách & bán kính

Thang 4px: `4 · 8 · 12 · 16 · 20 · 24 · 32 · 40`.

| Ngữ cảnh | Giá trị |
|---|---|
| Padding trang | 20px (mobile) → 24/32px (≥lg) |
| Padding panel | 16px → 20px |
| Khoảng cách giữa panel | 16px (`--sp-4`) |
| Khoảng cách giữa field trong form | 12px |
| Padding ô bảng | 11px 16px |
| Bán kính | 6 (chip) · 8 (input/nút) · 10 (panel nhỏ) · 14 (panel) · 18 (lớp phủ) |

---

## 3. Primitive bố cục

| Class | Vai trò |
|---|---|
| `.ef-shell` | Khung ứng dụng: sidebar + main |
| `.ef-main` | Cột nội dung, chừa chỗ sidebar ở ≥992px |
| `.ef-content` | Vùng cuộn chính, padding theo breakpoint |
| `.ef-page` | Giới hạn nội dung 1240px, canh giữa |
| `.ef-page-head` | Hàng tiêu đề trang: tiêu đề + phụ + actions |
| `.ef-page-title` | H1 22px/600, `-0.018em` |
| `.ef-page-sub` | Mô tả 13px, `--ink-500` |
| `.ef-breadcrumb` | Đường dẫn ngăn cách bằng `/` |
| `.ef-panel` | Bề mặt duy nhất: viền hairline, radius 14, không bóng |
| `.ef-panel__head/__title/__sub/__body/__foot` | Cấu trúc panel |
| `.ef-section-title` | Tiêu đề khối trong panel |
| `.ef-toolbar` | Bộ lọc đặt **trên trang**, không nằm trong card |
| `.ef-stack` | Cột dọc, gap 12px |
| `.ef-grid-2` | Lưới 1 cột → 2 cột ≥768px |
| `.ef-meta` | Lưới nhãn/giá trị tự co (150px) |
| `.ef-kv` | Hàng khoá–giá trị có hairline |
| `.ef-divider` | Đường chia 1px |

---

## 4. Thành phần

### 4.1 Nút

| Variant | Nền | Chữ | Dùng cho |
|---|---|---|---|
| `primary` | `--brand-600` | trắng | Hành động chính (1/ngữ cảnh) |
| `secondary` | `--brand-050` | `--brand-700` | Hành động phụ có tính xác nhận (Lọc dữ liệu) |
| `outline-primary` | trắng | `--brand-700` | Hành động phụ có tính thương hiệu |
| `outline-secondary` | trắng | `--ink-700` | Hành động trung tính, huỷ |
| `outline-danger` | trắng | `--bad-600` | Từ chối, xoá |
| `link` | trong suốt | `--ink-500` | Hành động nội tuyến (Đính chính) |

Chiều cao: 36px (mặc định) · 30px (`size="sm"`) · 44px (`size="lg"`). Bán kính 8px.
Disabled: giữ nguyên độ tương phản chữ, đổi nền sang `--surface-3`, `cursor: not-allowed`.

### 4.2 Chip trạng thái — `.ef-chip`

Một thành phần duy nhất thay cho badge Bootstrap, `bg-*-subtle` và các pill tự chế trước đây.

```
.ef-chip--success | --warning | --danger | --info | --brand | --muted
```

Có chấm tròn `::before` (tắt bằng `:dot="false"`). Chữ 12px/500, padding 2px 8px, radius 6px.
Trạng thái **luôn** được diễn đạt bằng chữ + màu, không chỉ màu.

### 4.3 StageRail — dấu ấn của hệ thống

Chuỗi vòng đời lô được đọc **giống hệt nhau** ở ba nơi: danh sách lô, đầu trang chi tiết lô và
stepper kích hoạt.

```
DRAFT → GROWING → HARVESTED → QC_PASSED → ANCHORING → ACTIVE
```

Sáu đoạn 4px (6px ở `size="lg"`), khoảng cách 3px. Đoạn đã qua = `--brand-600`; đoạn hiện tại =
`--brand-600` + nhãn đậm; đoạn lỗi (`REJECTED`, `ANCHOR_FAILED`, `RECALLED`) = `--bad-600`;
đoạn chưa tới = `--line`. Có `role="img"` + `aria-label="Trạng thái lô: … bước n/6"`.

### 4.4 Bảng

- Đầu bảng: 11px in hoa, `letter-spacing .06em`, nền `--surface-2`, không viền dọc.
- Ô: 13px, padding 11px 16px, hairline ngang 1px.
- Hover hàng: `#f7faf7`; hàng đang chọn: `--brand-050`.
- `.ef-cell-strong` (đậm), `.ef-cell-num` (canh phải, tabular), `.ef-cell-actions` (canh phải).
- `.ef-table-wrap` cuộn ngang khi hẹp; dưới 768px bảng danh sách được thay bằng card.

### 4.5 Form

- Nhãn `.ef-label` 12px/500 phía trên, không dùng placeholder thay nhãn.
- Input/select cao 36px, viền `--line-strong`, radius 8px.
- Focus: `0 0 0 3px rgb(27 122 75 / 0.14)` + viền `--brand-500`.
- Lỗi: `.ef-error` 12px `--bad-600`, đặt **ngay dưới field**, không dùng tooltip.
- Gợi ý: `.ef-help` 12px `--ink-500`.

### 4.6 Panel & khối

| Thành phần | Dùng cho |
|---|---|
| `.ef-kpi-row` / `.ef-kpi` | Dải KPI liền mạch có vách ngăn (2×2 → 1×4 ≥992px) |
| `.ef-empty` | Trạng thái rỗng: icon mờ + tiêu đề + mô tả + hành động |
| `.ef-skeleton` | Tải dữ liệu, có shimmer và tôn trọng `prefers-reduced-motion` |
| `.ef-timeline` | Nhật ký canh tác: rule dọc + chấm theo tone |
| `.ef-ledger` | Khối số liệu khoá–giá trị (Merkle, xác nhận) |
| `.ef-callout` / `--danger` | Cảnh báo nghiệp vụ không dùng alert |
| `.ef-checklist` | 5 tiêu chí kích hoạt, dấu đạt/không đạt |
| `.ef-steps` | Stepper 3 bước kích hoạt |
| `.ef-tabs` | Chuyển bước Ghi nhận QC / Thu hoạch |
| `.ef-chips` / `.ef-chip-btn` | Chọn nhanh loại sự kiện khi ghi nhật ký |
| `.ef-picklist` | Chọn người duyệt trong modal |
| `.ef-batch-card` | Card lô cho nông dân |
| `.ef-mcard` | Card danh sách dưới 768px |
| `.ef-gate` | Màn hình đăng nhập / 404 / kích hoạt tài khoản |

---

## 5. Bố cục ứng dụng

- **Sidebar** 248px, nền trắng, viền phải hairline. Nhóm theo chức năng: `Vụ mùa`, `Danh mục`,
  `Chất lượng & truy xuất`. Mục active: nền `--brand-050`, chữ `--brand-800`, icon cùng màu.
  Dưới 992px: drawer trượt, có backdrop, đóng bằng `Esc`.
- **Topbar** 60px: nút mở menu (mobile), breadcrumb `EcoFarm / <trang>`, avatar + tên + **một**
  vai trò chính, nút đăng xuất. Không nhồi thông báo, tìm kiếm toàn cục hay avatar menu khi
  chưa có chức năng thật.
- **Nội dung** tối đa 1240px, canh giữa; trên màn hình rộng không kéo bảng quá 1240px.

---

## 6. Trạng thái & khả năng tiếp cận

| Trạng thái | Cách thể hiện |
|---|---|
| Hover | Đổi nền 1 bậc (`--surface-2`), không đổi kích thước |
| Focus-visible | Vòng 2px `--brand-500` + offset 2px, áp dụng cho mọi phần tử tương tác |
| Active | Nền `--brand-050` / `--brand-100` |
| Disabled | Nền `--surface-3`, chữ `--ink-400`, không giảm opacity toàn khối |
| Loading | Skeleton đúng hình dạng nội dung, không spinner toàn trang (trừ lần tải đầu) |
| Empty | `.ef-empty` có tiêu đề + giải thích + hành động nếu có |
| Error | `BAlert variant="danger"` + nút thử lại; lỗi field đặt cạnh field |
| Success | Alert success hoặc chip, tự ẩn sau 4s với toast |

- Mọi input có `<label for>`; icon-only button có `aria-label`.
- Modal dùng `BModal` (focus trap, `Esc`), `centered`.
- Vùng chạm tối thiểu 44px trên mobile (nút 36px + padding vùng bấm).
- Tương phản: chữ thường trên nền trắng đạt ≥ 4.5:1; chữ trắng trên `--brand-600` đạt 7.4:1.
- Bảng cuộn ngang có `tabindex` mặc định của trình duyệt; mọi hành động đều có bản dùng bàn phím.

---

## 7. In tem (ràng buộc cứng)

Tem 50 × 30 mm là **hợp đồng in**, không phải bề mặt màn hình:

- `@media print` trong `index.css` chỉ đặt `@page` và kích thước `html, body`.
- `StickerPreview.vue` giữ nguyên cấu trúc DOM và tên class (`ef-sticker-card`, `ef-qr-box`,
  `ef-badge-micro`, …) vì `printSingleSticker()` trong `BatchActivationView.vue` dựng iframe từ
  `outerHTML` và chèn bộ CSS in riêng.
- Không đổi kích thước, font-size hay bố cục bên trong tem khi redesign màn hình.
