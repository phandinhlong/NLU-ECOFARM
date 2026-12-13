# EcoFarm — Design System of Record

> Nền sáng, xanh nông nghiệp, tương phản cao. Thiết kế cho người lớn tuổi đọc
> ngoài trời hoặc trong nhà kính, trên điện thoại và laptop.
> Nguồn sự thật duy nhất của mã là `src/styles/index.css`. Tài liệu này mô tả nó.

## 1. Nguyên tắc

1. **Nền sáng, chữ đậm.** Panel trắng trên nền trắng-xanh. Không có mảng tối lớn.
2. **Màu phải trả tiền thuê.** Màu chỉ xuất hiện khi mang nghĩa trạng thái, và luôn kèm chữ.
3. **Đường kẻ gánh thứ hạng.** Phân cấp bằng đầu treo, độ đậm và đường kẻ.
4. **Không góc bo.** `border-radius: 0` trên toàn hệ.
5. **Chữ đủ lớn.** Thân bài 17px; không chữ nào dưới 12px.
6. **Chạm được.** Mọi phần tử tương tác ≥ 44px trên thiết bị cảm ứng.
7. **Cái gì chưa chốt thì in bằng chì.** Bản ghi nháp dùng mực nhạt hơn nhưng vẫn đọc rõ.

## 2. Token màu

### 2.1 Mực & nền

| Token | Giá trị | Dùng cho |
|---|---|---|
| `--ink-900` | `#14211a` | Tiêu đề, số liệu |
| `--ink-700` | `#2b3a31` | Nội dung bảng |
| `--ink-500` | `#4d5e53` | Nhãn, metadata |
| `--ink-400` | `#66786b` | Chú thích mờ |
| `--ink-300` | `#8b9a90` | Đường dẫn ít dùng |
| `--ink-pencil` | `#62746a` | Bản ghi còn nháp |
| `--ground` | `#ffffff` | Nền ứng dụng |
| `--surface` | `#ffffff` | Panel, thẻ |
| `--surface-2` | `#eef4ea` | Đầu bảng, khối phụ |
| `--surface-3` | `#f3f8f1` | Khối phụ / nền nút disabled |
| `--line` | `#b9ccae` | Đường kẻ mảnh |
| `--line-strong` | `#8fa883` | Viền input, đường kẻ mạnh |

### 2.2 Xanh hành động

`--brand-800 #0f3d26` · `--brand-700 #12522f` · `--brand-600 #14653c` (nút primary)
· `--brand-500 #1d8a52` · `--brand-300 #7cbf9a` · `--brand-100 #cfe6d8` · `--brand-050 #e8f4ec`

Liên kết: `--bs-link-color: #1f4f82`.

### 2.3 Bốn màu in (plate)

Chỉ dùng trong khung có viền hoặc trên dấu trạng thái nhỏ.

| Vai trò | 600 | 700 | Nền `050` |
|---|---|---|---|
| Đã duyệt / đã neo | `#22805a` | `#1a6b47` | `#e7f6ee` |
| Chờ xử lý / sắp hết hạn | `#a86e14` | `#8a5a10` | `#fdf4e3` |
| Từ chối / lỗi / thu hồi | `#c0362a` | `#9c2a1e` | `#fdecea` |
| Thông tin | `#2a6aa8` | `#1f4f82` | `#eaf2fb` |

Viền khung: `--plate-rule #aec1a5`.

### 2.4 Tương phản đã đo (WCAG)

| Cặp | Tỷ lệ |
|---|---|
| Chữ chính trên nền | 15.38 |
| Chữ chính trên panel | 16.64 |
| Nhãn phụ trên panel | 6.90 |
| Nhãn mờ trên panel | 4.70 |
| Chữ trắng trên nút xanh | 7.10 |
| Mục nav đang xem | 10.83 |
| Trạng thái đạt / chờ / lỗi / tin | 6.49 / 5.91 / 7.60 / 8.40 |
| Dòng nháp | 4.97 |

Tất cả ≥ 4.5:1 (AA cho chữ thường).

## 3. Chữ

- `--font-sans: "Roboto", system-ui, -apple-system, "Segoe UI", Arial, sans-serif`
- `--font-mono: "Roboto Mono", ui-monospace, SFMono-Regular, Menlo, Consolas, monospace`
  — chỉ cho mã lô, hash Merkle, txHash.
- Cỡ: `--fs-2xs 12` · `--fs-xs 12` · `--fs-sm 15` · `--fs-base 17` · `--fs-md 18`
  · `--fs-lg 18` · `--fs-xl 22` · `--fs-2xl 28`.
- Thân bài 17px (`--bs-body-font-size: 1.0625rem`), line-height 1.5.
- Nhãn nhóm và tiêu đề cột: IN HOA, `letter-spacing: 0.06–0.08em`, màu `--ink-500`.

## 4. Khoảng cách & hình

Thang 4px: `--sp-1 4` · `--sp-2 8` · `--sp-3 12` · `--sp-4 16` · `--sp-5 20` · `--sp-6 24`
· `--sp-8 32` · `--sp-10 40`.
Bán kính: tất cả `0`. Bóng: chỉ `--shadow-pop` cho lớp phủ.

## 5. Thành phần

**Chip trạng thái (`.ef-chip`)** — hộp chữ nhật, viền `--plate-rule`, nền trong suốt,
dấu vuông 6px màu `currentColor` + chữ tiếng Việt.

**Sidebar (`.ef-sidebar`)** — nền `#ffffff` (`--rail-bg`), viền phải `--line-rail`. Mục đang xem
là vạch xanh `inset 3px 0 0 var(--brand-600)`.

**Bảng (`.table`)** — đầu bảng `--surface-2`, chữ IN HOA 12px. Ô `padding: 11px 16px`;
trong vùng làm việc siết còn `10px` ngang. Mã lô 13px.

**Chữ dẫn đầu trang (`.ef-guidewords`)** — "MỤC ĐẦU <mã đầu> ——— <mã cuối> MỤC CUỐI"
trên đường kẻ 2px màu `--brand-600`.

**Lề vai (`.ef-shoulder`)** — khung viền ở lề phải, mục lục trạng thái bấm được.
Chỉ hiện từ 1440px.

**Thẻ di động (`.ef-mcard`)** — dạng thẻ dưới 768px; liên kết trong thẻ cao ≥ 44px.

## 6. Trạng thái & nhãn

Nhãn tiếng Việt sống trong `src/api/types/*.ts`, không hardcode trong template:
`STATUS_META`, `anchorStatusLabel`, `TASK_STATUS_LABELS`, `REVIEW_STATUS_LABELS`,
`CHAIN_STATUS_LABELS`, `GREENHOUSE_STATUS_LABELS`, `EVENT_TYPE_LABELS`, `CERT_TYPE_LABELS`.

**Không in enum thô ra giao diện.** Tên thương hiệu "EcoFarm / Melon Trace" là ngoại lệ.

## 7. Responsive

Bảng 7 cột cần ~950px; bảng 4 cột cần ~646px.

| Độ rộng | Bảng lô dưa | Lề vai |
|---|---|---|
| ≥ 1440px | 7 cột | hiện |
| 1280–1439px | 7 cột | ẩn |
| 768–1279px | 4 cột (`.ef-col-wide` ẩn 3 cột) | ẩn |
| < 768px | thẻ `.ef-mcard` | ẩn |

Chỉ vùng nội dung cuộn; sidebar và topbar đứng yên (`height: 100dvh` trên `.ef-shell`).

## 8. Ràng buộc cứng

- **CSS in tem 50×30mm** cho Zebra ZD230 là bất khả xâm phạm.
- Một trái = một tem = một mã QR riêng (`unitCount` tem, serial 1..N).
- Hợp đồng API không đổi; không mock data.
- Print CSS không được vỡ khi thêm hiệu ứng.
