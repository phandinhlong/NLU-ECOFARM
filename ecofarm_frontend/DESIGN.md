# EcoFarm — Design System of Record

> Hướng thiết kế: **Tự điển khổ lớn** — màn hình là một trang tra cứu in trên giấy kem.
> Mực đen làm mọi việc mà màu thường làm; màu bị giam vào nơi nó mang nghĩa.
> Nguồn sự thật duy nhất của mã là `src/styles/index.css`. Tài liệu này mô tả nó.

Bối cảnh sử dụng quyết định mọi thứ dưới đây: nhân viên nông trại dùng dưới **ánh sáng
nhà kính ban ngày** trên điện thoại, trên tablet ở nhà kho, và trên laptop ở văn phòng.
Vì vậy nền sáng, tương phản cao, không hiệu ứng trang trí.

---

## 1. Nguyên tắc

1. **Giấy và mực.** Nền là giấy kem, chữ là mực khắc. Không chuyển sắc, không bóng đổ
   (bóng chỉ dành cho lớp phủ: modal, dropdown).
2. **Màu phải trả tiền thuê.** Màu chỉ xuất hiện khi nó mang nghĩa trạng thái, và luôn
   kèm chữ. Không có mảng màu trang trí, không chip nền màu để "cho đẹp".
3. **Đường kẻ gánh thứ hạng.** Phân cấp bằng đầu treo, độ đậm, kiểu chữ và đường kẻ —
   không bằng một thang cỡ chữ dài.
4. **Không góc bo.** Dấu in không có góc bo. `border-radius: 0` trên toàn hệ.
5. **Trạng thái là giao diện.** Nhìn một dòng là biết nó đang ở đâu trong vòng đời, và
   nó còn sửa được hay không.
6. **Cái gì chưa chốt thì in bằng chì.** Bản ghi nháp dùng mực chì; bản ghi đã duyệt
   dùng mực đậm. Đây là tín hiệu "còn sửa được", không phải màu nhấn.

---

## 2. Token

### 2.1 Mực & giấy

| Token | Giá trị | Dùng cho |
|---|---|---|
| `--ink-900` | `#191713` | Tiêu đề, số liệu, nội dung chính |
| `--ink-700` | `#33302a` | Nội dung bảng, giá trị |
| `--ink-500` | `#5c574c` | Nhãn, metadata |
| `--ink-400` | `#7a7365` | Chú thích mờ |
| `--ink-300` | `#9a9384` | Đường dẫn ít dùng |
| `--ink-pencil` | `#a9a294` | **Chỉ** cho bản ghi còn nháp |
| `--ground` | `#eee7d5` | Nền ứng dụng (giấy kem) |
| `--surface` | `#f7f2e6` | Panel, thẻ |
| `--surface-2` | `#f1ead9` | Đầu bảng, khối phụ |
| `--surface-3` | `#e7dfc9` | Lề vai (sidebar), vùng chờ |
| `--line` | `#d5cbb2` | Đường kẻ mảnh mặc định |
| `--line-strong` | `#b6ab8e` | Viền input, đường kẻ mạnh |

### 2.2 Mực hành động

Không có "màu thương hiệu". Hành động chính là **mực khắc đen**.

`--brand-800 #0d0c0a` · `--brand-700 #191713` · `--brand-600 #191713` (nút primary)
· `--brand-500 #3b3830` · `--brand-300 #8c8577` · `--brand-100 #ded5bd` · `--brand-050 #e3dac2`

Liên kết dùng ultramarine `--bs-link-color: #2b4a8c` — màu duy nhất được phép ngoài trạng thái,
vì liên kết là một tham chiếu chéo có nghĩa.

### 2.3 Bốn màu in (plate)

Chỉ dùng **bên trong một khung có viền** hoặc trên một dấu trạng thái nhỏ.

| Vai trò | 600 | 700 | Nền `050` |
|---|---|---|---|
| Đã duyệt / đã neo | `#2f6b52` | `#234f3d` | `#e4e0cd` |
| Chờ xử lý / sắp hết hạn | `#8a6a16` | `#6f5410` | `#e9e2c9` |
| Từ chối / lỗi / thu hồi | `#b8452f` | `#8e3524` | `#ece0d3` |
| Thông tin / chờ xác nhận | `#2b4a8c` | `#223a6b` | `#e3e1cd` |

Viền khung: `--plate-rule #b6ab8e`.

### 2.4 Chữ

- `--font-sans: "Literata", "Iowan Old Style", Palatino, Georgia, serif` — một giọng chữ cho
  toàn bộ giao diện. Literata có đủ dấu tiếng Việt.
- `--font-mono` — chỉ cho mã lô, hash Merkle, txHash, số liệu cần cột đều.
- Cỡ chữ: `--fs-2xs 11` · `--fs-xs 12` · `--fs-sm 13` · `--fs-base 14` · `--fs-md 15`
  · `--fs-lg 18` · `--fs-xl 22` · `--fs-2xl 28`.
- Thân bài 15px (`--bs-body-font-size: 0.9375rem`), line-height 1.5.
- Nhãn nhóm và tiêu đề cột: IN HOA, `letter-spacing: 0.06–0.08em`, màu `--ink-500`.

### 2.5 Khoảng cách & hình

Thang 4px: `--sp-1 4` · `--sp-2 8` · `--sp-3 12` · `--sp-4 16` · `--sp-5 20` · `--sp-6 24`
· `--sp-8 32` · `--sp-10 40`.
Bán kính: tất cả `0`. Bóng: chỉ `--shadow-pop` cho lớp phủ.

---

## 3. Thành phần

### Chip trạng thái (`.ef-chip`)
Hộp chữ nhật, viền kẻ mảnh trung tính `--plate-rule`, nền trong suốt. Dấu vuông 6px màu
`currentColor` + **chữ trạng thái tiếng Việt**. Màu nằm ở dấu và chữ, không ở nền.
Trạng thái không bao giờ chỉ dựa vào màu.

### Điều hướng (`.ef-sidebar`, `.ef-nav a.nav-link`)
Sidebar là **lề vai**: nền `--surface-3`, đóng bằng một đường mực `--ink-900` 1px bên phải.
Mục đang xem là **vết mực đầu treo** (`box-shadow: inset 3px 0 0 var(--ink-900)`), không
phải viên nền màu.

### Bảng (`.table`)
Đầu bảng nền `--surface-2`, chữ IN HOA 11px. Ô: `padding: 11px 16px`, đường kẻ dưới `--line`.
Bảng trong vùng làm việc siết còn `12px` ngang. Mã lô in ở `--fs-sm`; tên giống là thông tin
phụ và là thứ duy nhất được phép xuống dòng.

### Chữ dẫn đầu trang (`.ef-guidewords`)
Trên đường kẻ đầu cột, in "MỤC ĐẦU <mã đầu> ——— <mã cuối> MỤC CUỐI" theo dòng đầu và dòng
cuối đang hiển thị. Trả lời "tôi đang ở khoảng nào" mà không cần dò.

### Lề vai mục lục (`.ef-shoulder`, `.ef-plate`)
Khung viền `--plate-rule` ở lề phải, chứa mục lục trạng thái đang có trong trang kèm số lượng;
bấm để lọc. Đây là **nơi duy nhất** trên màn hình được phép có màu ngoài dấu chip.
Chỉ hiện từ 1440px trở lên — dưới ngưỡng đó lề vai ẩn hẳn thay vì chèn ép vùng đọc.

### Số liệu canh tác (`.ef-daycount`)
Số lớn `--fs-lg`, `font-variant-numeric: tabular-nums` — số ngày kể từ khi xuống giống.

---

## 4. Trạng thái & nhãn

Nhãn tiếng Việt sống trong `src/api/types/*.ts`, không bao giờ hardcode trong template.

- `STATUS_META` (batch.ts) — trạng thái lô, kèm `tone` và `locked`.
- `anchorStatusLabel` (batch.ts) — trạng thái neo chuỗi. Backend trả enum thô
  (`PENDING`, `SUBMITTED`, `CONFIRMED`, `FAILED`); hàm này dịch sang tiếng Việt và giữ
  nguyên giá trị lạ để lỗi tích hợp còn thấy được.
- `TASK_STATUS_LABELS`, `REVIEW_STATUS_LABELS`, `CHAIN_STATUS_LABELS`,
  `GREENHOUSE_STATUS_LABELS`, `CERT_TYPE_LABELS`.

**Không được in enum thô ra giao diện.** Toàn bộ UI tiếng Việt; tên thương hiệu
"EcoFarm / Melon Trace" là ngoại lệ đã cam kết.

---

## 5. Responsive

| Độ rộng | Bảng lô dưa | Lề vai |
|---|---|---|
| ≥ 1440px | 7 cột | hiện |
| 1280–1439px | 7 cột | ẩn |
| 768–1279px | 4 cột (Lô, Nhà màng, Ngày canh tác, Trạng thái) | ẩn |
| < 768px | thẻ (`.ef-mcard`) | ẩn |

Ba cột bị ẩn ở dải giữa (`.ef-col-wide`: Xuống giống, Tiến trình, Công nhân) vẫn còn đủ
dữ liệu ở màn chi tiết lô và trên thẻ điện thoại. Ngưỡng này là **số đo**, không phải cảm tính:
bảng 7 cột cần 950px, bảng 4 cột cần 646px.

Trên điện thoại: mục tiêu chạm ≥ 44px; menu điều hướng là drawer.

---

## 6. Ràng buộc cứng

- **CSS in tem 50×30mm** cho máy Zebra ZD230 (`StickerPreview.vue`) là bất khả xâm phạm.
- Hợp đồng API không đổi; không dùng mock data hay trang giả để làm ảnh chụp đẹp.
- Mọi route, quyền theo vai trò, validation đang chạy phải tiếp tục chạy.
- `prefers-color-scheme: dark` hiện chỉ đổi vài biến; sản phẩm được thiết kế và nghiệm thu
  ở chế độ sáng.