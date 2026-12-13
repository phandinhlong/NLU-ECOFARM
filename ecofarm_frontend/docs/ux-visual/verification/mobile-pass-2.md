# Điện thoại / tablet — lượt 2: bộ lọc, canh chữ, ô chọn dài, dấu hiệu bấm được

Đo bằng Playwright trên dev server, đăng nhập thật (ADMIN, QC, PACKER, FARMER).

## 1. Trang "Duyệt nhật ký canh tác" — bộ lọc

Đo lại sau lượt trước: ở 985 / 761 / 390px bảng lọc đều `display: none` (đã gấp);
chỉ còn một `<select>` hiện ra ngoài — đó là ô "10 / trang" của thanh phân trang,
không phải bộ lọc.

Bổ sung theo đúng câu "điện thoại hoặc tablet thì thu gọn": quy tắc gấp giờ áp cho
**mọi thiết bị cảm ứng** (`pointer: coarse`), không chỉ theo bề ngang, vì iPad nằm
ngang rộng 1366px vẫn là tablet:

| Thiết bị | Bảng lọc |
|---|---|
| Tablet cảm ứng 1280×800 | **gấp** |
| Desktop không cảm ứng 1280×800 | mở (như cũ) |
| 985 / 761 / 390px | gấp |

## 2. Chữ bị lệch trong dải số liệu (ảnh `pasted-image-1955`)

Dải "CHỨNG NHẬN CÒN HIỆU LỰC" xếp các ô phụ bằng flex 45%: ô thứ ba rơi xuống
hàng dưới, các ô so le nhau về chiều cao nên nhãn/số lệch hàng.

Nay ở ≤576px dùng **grid chia đều**: đo trên `/certificates` — 4 ô đều
`y=288, w=75`, cùng hàng, nhãn tối đa 2 dòng.

Lưới 3 chỉ số QC (`Độ ngọt / Trọng lượng / Cách ly`) trước để lại **một ô trống**
cạnh chỉ số thứ ba; nay ô lẻ cuối chiếm hết hàng (đo: `#2 w=356` thay vì 176).

## 3. Ô chọn danh sách dài (ảnh `pasted-image-3974`, `pasted-image-7107`)

Hai ảnh cho thấy danh sách chọn gốc của trình duyệt hiện **tách khỏi ô chọn**, nằm
ngoài khung trang. Trong trình duyệt tôi không dựng lại được lỗi này (bố cục trang
ở 985px đo được trải đủ 0..985px, không có cột lệch); khả năng cao ảnh chụp qua
công cụ phản chiếu màn hình nên danh sách gốc được vẽ ở toạ độ hệ điều hành.

Dù nguyên nhân nào, cách bỏ hẳn nhóm lỗi này là **không dùng `<select>` cho danh
sách dài**. Đã làm:

- Component mới `EfSearchSelect.vue`: ô chọn nằm trong trang, có ô tìm kiếm (bỏ
  dấu tiếng Việt), điều khiển bằng bàn phím, mỗi dòng hiện mã + tên phụ, chỉ vẽ
  tối đa 60 dòng và báo "còn N dòng nữa — gõ thêm để lọc".
- Trang **Kiểm định & thu hoạch**: ô "Lô canh tác" (20+ lô) đổi sang ô tìm kiếm.
  Đo: gõ `47JW9` → 1 kết quả `DL-GHMWZ47JW9-010826`, chọn xong trang nạp đúng lô,
  0 lỗi console.
- Hộp thoại **Tạo lô dưa mới**: "Nhà màng" (1.226 dòng) và "Giống dưa" (1.225
  dòng) đổi sang ô tìm kiếm. Đo: gõ `VAR-MWZ4BKNT` → đúng 1 giống.

Lưu ý: huy hiệu hình **giọt nước màu xanh** nằm ở mép phải trong các ảnh **không
phải thành phần của ứng dụng** (không có phần tử nào như vậy trong mã) — đó là
tiện ích nổi của điện thoại/trình duyệt.

## 4. Dấu hiệu "bấm được" (ảnh `pasted-image-6134`)

Trước đây mã lô, số chứng nhận là link/nút nhưng tô màu chữ đậm như nhãn thường.

- Mã trong thẻ danh sách: **màu teal thương hiệu + gạch chân** (đo:
  `rgb(21,128,61)`, `text-decoration: underline`).
- Thẻ dẫn tới trang chi tiết có thêm **mũi tên ›** ở góc phải (đo: có phần tử
  `.ef-mcard--link` ở danh sách lô).
- `.ef-linklike` (số chứng nhận, "Xem tệp", tên sự kiện…) vốn đã màu teal, nay
  đi kèm gạch chân khi trỏ vào.

## 5. Quét lại

```
node .audit/mob-full.cjs  → == HẾT: không còn cảnh báo nào ==   (320/360/390 × 4 role)
node .audit/touch.cjs     → == hết ==                            (vùng chạm, iPhone 13)
node .audit/roles-smoke.cjs → >>> không có lỗi
```
`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS.

## 6. Chưa kiểm
Máy thật; ảnh chụp của bạn cho thấy khung trang bị lệch sang phải — nếu vẫn thấy
hiện tượng danh sách chọn rời khỏi khung trên máy thật, cho tôi biết tên trình
duyệt và cách bạn chụp màn hình để kiểm lại đúng môi trường.
