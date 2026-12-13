# Native popup không còn lệch + trang Kiểm định trên điện thoại

## 1. Nguyên nhân gốc

Danh sách của `<select>` và lịch của `<input type="date">` do **trình duyệt/hệ điều
hành vẽ**, không nằm trong cây DOM. Khi tổ tiên của ô nhập có `transform`,
`filter`, `backdrop-filter`, `contain`, `will-change` hoặc `perspective` thì trình
duyệt tạo **containing block** mới và đặt popup theo toạ độ sai → popup văng ra
ngoài Modal, lệch sang trái màn hình.

Đo được trong mã cũ:

| Nơi | Thuộc tính gây lỗi |
|---|---|
| `Modal.vue` → `.modal-overlay` | `backdrop-filter: blur(3px)` |
| `Modal.vue` → `@keyframes slideUp` | `transform: translateY(16px) scale(0.98)` |
| `index.css` → `.modal-overlay` | `backdrop-filter: blur(3px)` |
| BootstrapVueNext `.modal.fade .modal-dialog` | `transform: translate(0, -50px)` |

## 2. Lớp 1 — sửa CSS gốc

- Bỏ `backdrop-filter` ở mọi lớp phủ modal, thay bằng nền mờ đặc
  `rgba(15, 23, 42, 0.68)`.
- Modal căn giữa **hoàn toàn bằng Flexbox** (`align-items` + `justify-content`);
  animation chỉ còn `opacity`, không còn `transform`.
- Thêm khối chặn cứng: `.modal, .modal-dialog, .modal-content, .modal-body,
  .modal-overlay, .modal-header, .modal-footer, .offcanvas, .offcanvas-body {
  transform/filter/backdrop-filter/perspective/contain: none !important;
  will-change: auto !important }`.
- Thêm token `--z-popover: 80` (modal là 60) và nâng `--z-toast` lên 90.

## 3. Lớp 2 — thay toàn bộ `<select>` và `<input type="date">`

Hai component mới, đều **Teleport ra `<body>`** và định vị bằng
`getBoundingClientRect()` (`position: fixed`):

- `EfSelect.vue` — combobox thống nhất: rộng đúng bằng ô, cao tối đa 320px, tự
  lật lên khi dưới không đủ chỗ (neo theo `top` hoặc `bottom`), tìm kiếm tự bật
  khi > 8 dòng (bỏ dấu tiếng Việt), nhóm, chọn nhiều, xoá lựa chọn, bàn phím.
- `EfDatePicker.vue` — lịch thống nhất: hiển thị `dd/MM/yyyy` (và
  `dd/MM/yyyy HH:mm` khi `mode="datetime"`), giá trị trao đổi với API vẫn là ISO
  `YYYY-MM-DD`, chặn ngày theo `min`/`max`, có "Hôm nay"/"Xoá".

Kiểm tra: `document.querySelectorAll('select').length = 0` và
`input[type=date|datetime-local] = 0` trên **mọi trang** ở cả 390px và 1440px.

Định dạng: ô hiển thị `15/11/2026`, payload gửi API
`{"greenhouseId":1306,"varietyId":1303,"sowDate":"2026-11-15"}`.

## 4. Kết quả đo popup (Playwright)

Mọi popup phải: bám ô ≤12px, nằm trong khung, `z-index` > modal.

```
390px  /batches /varieties /certificates /events/review /shipments /batches/exported /qc-harvest
1440px (như trên)
→ 27/27 popup ở trang danh sách: bám đúng ô, trong khung

390px & 1440px, popup TRONG MODAL:
  tạo lô (1 ô) · sửa lô (1 ô) · chứng nhận (4 ô) · phiếu xuất (1 ô)
→ 8/8: bám đúng ô, trong khung, z-index 80 > modal 60
```

Trước khi sửa, một số popup lật lên bị lệch **35–38px** vì neo theo `top` trong
khi chiều cao lịch nhỏ hơn chiều cao dự phóng; đã đổi sang neo `bottom` khi lật lên.

## 5. Trang Kiểm định & thu hoạch trên điện thoại (thiết kế lại)

| Trước | Sau |
|---|---|
| Bảng 5 mẫu × 4 cột: ô nhập bị bóp còn vài chục px, gõ số rất dễ sai | **5 thẻ mẫu**: `Mẫu #01` + trạng thái "Đã nhập/Chưa nhập", 2 ô nhập cạnh nhau (Brix · kg), ô mô tả vỏ full-width; viền xanh khi đã nhập |
| 3 chỉ số xếp lưới 2 cột, "°Bx"/"kg" rơi xuống dòng một mình, ô thứ ba để lại ô trống | 3 hàng gọn: nhãn trái — số phải (không tách đơn vị), ghi chú xuống dòng riêng |
| Hai tab "Ghi nhận QC / Thu hoạch" dồn phải, nửa hàng trống | Chia đôi bề ngang, mỗi tab cao 44px |
| Nút "Xuống phần nhập liệu" trong tiêu đề (vô dụng trên điện thoại) | Ẩn dưới 1200px |
| Thanh lưu dính đáy còn 2 nút, chữ nhỏ | Thanh lưu cố định đáy, 1 nút chính full-width + tiến độ "Đủ 5/5 mẫu…"; đã đo: thẻ cuối kết thúc y=480, thanh lưu bắt đầu y=542 → không che nội dung |
| Ô "Lô canh tác" là `<select>` gốc 20+ dòng | Ô tìm kiếm trong trang (gõ `47JW9` → 1 kết quả) |
| Ngày thu hoạch / thời gian thu hoạch là `<input type=date>` | `EfDatePicker` (hiển thị dd/MM/yyyy) |

## 6. Hồi quy
`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS ·
`roles-smoke` 0 lỗi · `mob-full` (320/360/390 × 4 role) 0 cảnh báo ·
CRUD giống/nhà màng OK · lọc bằng EfSelect OK · chọn nhiều công nhân OK
("2 mục đã chọn").

## 7. Dữ liệu test đã tạo
1 lô mới (`sowDate 2026-11-15`) trong lúc kiểm payload ISO — có thể xoá trong
danh sách lô.

## 8. Chưa kiểm
Máy thật iOS/Android (chỉ mô phỏng `pointer: coarse` + kích thước thật); trình
duyệt Safari (EfSelect dùng `color-mix` — đã có giá trị dự phòng cho viền/nền).
