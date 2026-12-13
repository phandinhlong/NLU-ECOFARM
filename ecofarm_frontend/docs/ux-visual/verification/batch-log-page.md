# Đánh giá & sửa — trang Ghi nhật ký canh tác (`/batches/:id/log`)

## Chấm điểm trước khi sửa

| Hạng mục | Điểm | Ghi chú |
|---|---|---|
| Bố cục desktop | 3/5 | Cột phụ nhồi cả timeline dài; form bị đẩy xuống |
| Bố cục mobile | 1/5 | **Không cuộn được**, trường cuối bị cắt; nút Lưu nằm ngoài tầm với |
| Thông tin thừa | 2/5 | Thẻ "Hình ảnh thực địa" chỉ có 1 nút disabled (142px) |
| Thứ bậc thị giác | 3/5 | Việc phải làm đầu tiên bị chìm dưới tiêu đề rời và thẻ trống |
| **Tổng** | **4/10** | Nội dung đúng, nhưng trên thiết bị nhỏ thì không dùng được |

## Nguyên nhân gốc (đo được)

1. **Trang không cuộn được (P0).** Toàn app đặt `html, body { height: 100%; overflow: hidden }`
   cho app shell. `LogLayout` là layout riêng nhưng **không có vùng cuộn nào**, nên ở
   390×844 nội dung cao **1046px** bị cắt: 2 trường cuối và nút Lưu không thể tới.
   Đo: `bodyH 1046, bodyOverflow hidden, window.scrollY = 0 sau khi scrollTo`.
2. **Thẻ chết chiếm 142px.** "Hình ảnh thực địa" chỉ chứa nút `Đính kèm ảnh (sắp có)` disabled.
3. **Lặp dữ liệu.** Header thẻ "Thời điểm ghi nhận" in lại đúng giá trị ô nhập bên dưới;
   tiêu đề section "Loại công việc" + "Bắt buộc" chiếm một dải riêng.
4. **Nhãn trùng.** Loại việc `FERTILIZE_IRRIGATE` có trường `appliedAt` nhãn "Thời điểm",
   trùng nhãn ô thời điểm của form → hai ô cùng tên.
5. **Nav đáy trùng đường đi.** Chỉ 2 mục: "Nhật ký" = trang đang mở, "Chi tiết lô" = nút
   back ở header. Chiếm 54px + safe-area mà không thêm lối đi nào.
6. **Chip vỡ dòng / bị cắt.** 6 chip flex ở 390px rơi thành 3 hàng (130px); khi ép 3 cột
   thì nhãn bị cắt thành "Thu…", "Tưới…".
7. **Nút Lưu xa.** Nằm cuối trang sau toàn bộ biểu mẫu; ở tablet 768 nút ở y=641–660.

## Đã sửa

| # | Sửa | File |
|---|---|---|
| 1 | `.ef-log` thành vùng cuộn riêng (`height: 100dvh; overflow-y: auto`) | `layouts/LogLayout.vue` |
| 2 | Xoá thẻ "Hình ảnh thực địa", thay bằng **một dòng ghi chú** trong thẻ dữ liệu | `views/batches/BatchLogView.vue` |
| 3 | Bỏ giờ lặp ở header thẻ; gộp "Loại công việc" + "Bắt buộc" vào một thẻ | idem |
| 4 | Ô thời điểm đổi nhãn thành **"Thời điểm ghi nhận"** | idem |
| 5 | Nav đáy chỉ hiện từ desktop (`≥992px`); mobile dùng nút back ở header | `layouts/LogLayout.vue` |
| 6 | Chip: lưới **2 cột** (nhãn đủ chữ) ở điện thoại, 3 cột từ 420px, 1 hàng từ tablet | `styles/index.css` |
| 7 | **Thanh Lưu cố định đáy** ở mobile/tablet + khoảng chừa 76px để không che trường cuối | `views/batches/BatchLogView.vue` |
| 8 | Băng nhận diện lô 1 dòng gọn trên mobile (95px → 62px) | idem |
| 9 | Cột phụ desktop: timeline **3 sự kiện gần nhất** + link "Xem tất cả" (prop `limit`) | `components/batch/EventTimeline.vue` |
| 10 | Header mobile: ẩn avatar/tên/vai trò, Đăng xuất chỉ còn biểu tượng, bỏ màu đỏ để không tranh chỗ với nút Lưu xanh | `layouts/LogLayout.vue` |

## Đo lại

| Chỉ số | Trước | Sau |
|---|---|---|
| Cuộn được trên 390×844 | **không** (nội dung 1046px bị cắt) | có — `.ef-log` cuộn 202px khi biểu mẫu 5 trường |
| Thẻ "Hình ảnh thực địa" | 142px | 0 (một dòng chú thích ~18px) |
| Nhãn chip bị cắt | 6/6 ở 390px | 0/6 |
| Chiều cao dải chip @390 | 130px | 130px (2 cột, đủ chữ) / 84px @768 / 38px @1440 |
| Nút Lưu trong khung nhìn | không (y≈751 @390) | **luôn có** — thanh cố định, trường cuối cách thanh 161px |
| Nav đáy trên mobile | 54px + safe-area | 0 |
| `docW` (tràn ngang) | 0 | 0 |

Ảnh: `.audit/logfinal-390.png`, `.audit/logscroll-390.png`, `.audit/logdesk.png`.

## Còn lại (cố ý không sửa)

- Khoảng trống ~150px giữa nội dung và thanh Lưu khi **chưa chọn loại việc** — hệ quả của
  thanh CTA cố định; khi chọn loại việc (3–5 trường) khoảng trống này biến mất.
- Ô `datetime-local` hiện định dạng `mm/dd/yyyy` theo locale trình duyệt, không theo
  `vi-VN`. Đây là giới hạn của input native, muốn đổi phải thay bằng date-picker riêng.
- Chưa kiểm trên thiết bị thật (chỉ Playwright 390/414/768/1440).

## Hồi quy
`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · 0 pageerror.
