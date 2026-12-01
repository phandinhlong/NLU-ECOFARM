# Lượt sửa cho điện thoại (đo thật ở 320 / 360 / 390px)

Mọi số dưới đây là kết quả đo bằng Playwright trên dev server đang chạy
(`http://localhost:5173`), profile Pixel 5 / iPhone 13, đăng nhập thật bằng 4 tài
khoản (ADMIN, FARMER, QC, PACKER). Không có số liệu ước lượng.

## 0. Lỗi chặn hẳn: trang "Ghi nhật ký canh tác" trắng trang

Trước: `GET /src/views/batches/BatchLogView.vue` trả **500** với
`"Element is missing end tag"` — Vue không biên dịch được, trang chỉ còn khung.
Nguyên nhân: khi chuyển khối đính kèm ảnh vào lưới 2 cột, thiếu một thẻ đóng.
Đã sửa; nay `vue-tsc` sạch, `npm run build` PASS, trang render đủ.

## 1. Bảng 5–7 cột bị bóp ở màn điện thoại

`/events/review` ở 390px (trước khi sửa): cột "Sự kiện" rơi xuống **mỗi dòng một
âm tiết**, cột "Thời điểm" vỡ thành **4 dòng** (`22:12:` / `00` / `29/11/` / `2026`),
nhãn "Chờ duyệt" bị **cắt mất chữ cuối ở mép phải**, và **hàng nút Duyệt / Từ chối /
Xem nằm ngoài màn hình**.

Đo bề ngang tối thiểu của bảng so với vùng nội dung:

| Trang | Bảng cần | Nội dung có ở 768px | Ở 1024px |
|---|---|---|---|
| `/varieties` | 922px | 736px | 724px |
| `/greenhouses` | 897px | 736px | 724px |
| `/certificates` | 858px | 736px | 724px |
| `/shipments` | 832px | 736px | 724px |
| `/events/review` | 781px | 736px | 724px |

⇒ Cả 5 trang chuyển sang **thẻ (card) dưới 1280px**, bảng chỉ hiện từ 1280px
(vùng nội dung khi đó 980px ≥ 922px nên vừa khít). Thẻ dùng lại đúng mẫu
`.ef-mcard` của danh sách lô: mã + trạng thái, các dòng meta, hàng nút thao tác
cao ≥40px.

## 2. Các lỗi nhỏ khác tìm được khi thu nhỏ màn hình

| Lỗi | Bằng chứng đo | Sửa |
|---|---|---|
| Thanh phân trang dính đáy **che hàng nút của thẻ cuối** | `.ef-pagination{position:sticky}` | `position: static` ở ≤576px |
| Câu "Hiển thị 1–10 trên 20+ … · còn dữ liệu chưa tải" **rộng 336px**, đẩy cả trang cuộn ngang ở 360px | `span` không co, `white-space: nowrap` | cho xuống dòng ở ≤576px |
| Nhãn role ở đáy menu bị cắt: "KIỂM ĐỊNH CHẤT LƯỢ…" | `scrollWidth > clientWidth` | cho phép 2 dòng |
| Ô chọn lô ở trang kích hoạt cắt mất mã lô `DL-NM01-141126` | `text-overflow: ellipsis` | mã lô + dòng phụ xuống dòng ở ≤576px |
| iOS **tự phóng to trang** khi chạm ô nhập (chữ 14px) | `.form-control` = 14px | 16px trên thiết bị cảm ứng (`pointer: coarse`) |
| Nút chạm quá nhỏ: "Xem tất cả" 18px, mã chứng nhận 21px, breadcrumb 21px | đo `getBoundingClientRect().height` | vùng chạm ≥40px trên thiết bị cảm ứng |
| 1/3 màn hình là điều hướng: header 45 + breadcrumb 69–99 + tiêu đề 132 = **282px** | `getBoundingClientRect().top` của thẻ đầu | ẩn breadcrumb ở ≤768px (menu ☰ và nút quay lại đã có), tiêu đề 20px → còn **198px** |

## 3. Bố cục lại trang nhật ký canh tác

Trước: 3 thẻ ngang hàng không rõ bắt đầu từ đâu; chip đang chọn **tô đặc màu
thương hiệu** nên trông như nút hành động chính, tranh chỗ với nút Lưu; ô
"Ghi chú" chỉ cao một dòng; nút Lưu **lơ lửng** giữa nền; nửa dưới trang trống.

Sau:
- **Đánh số 3 bước**: 1 Loại công việc → 2 Thời điểm & chi tiết → 3 Lưu.
- Thẻ bước 2 **chỉ mở sau khi chọn loại việc**; trước đó chỗ trống được lấp bằng
  "Nhật ký gần đây" trên điện thoại (trước đây chỉ có ở cột phụ desktop).
- Chip đang chọn dùng **nền nhạt + viền đậm** (giữ nguyên vai trò trạng thái,
  nhường sức nặng thị giác cho nút Lưu).
- Trường số/ngày chia **2 cột trên desktop**, ô ghi chú là **textarea 3 dòng**.
- Nút Lưu nằm trong **thanh chân có viền**, kèm câu nhắc thay đổi theo tình
  trạng: "Chọn loại công việc ở bước 1 để lưu." → "Còn thiếu: …" → "Đủ thông
  tin, bấm lưu…". Trên điện thoại thanh này cố định đáy và **vẫn giữ câu nhắc**
  (trước đây bị ẩn, nên nút mờ mà không rõ vì sao).
- Mã lô ở cột phụ desktop được nâng lên thành tiêu đề nhận diện.

Đo lại: nội dung trang vừa **1 màn 844px** khi chưa chọn loại việc (trước đây
phải cuộn), và luồng lưu trên điện thoại chạy thật:
`201 POST /batches/1308/events` → `200 POST /event-attachments` → chuyển về
`/farmer/batches/1308`.

## 4. Kết quả quét lại

`node .audit/mob-full.cjs` — 3 bề ngang (320, 360, 390) × 4 role × toàn bộ route
của role đó, bắt `pageerror`, `console.error`, HTTP ≥400, tràn ngang, chữ bị cắt:

```
== HẾT: không còn cảnh báo nào nếu phía trên trống ==
```

Ngoại lệ duy nhất còn lại: ở **320px**, dòng phụ trong ô chọn lô
("Nhà màng NM-01 - Củ Chi,…") bị cắt — mã lô đã hiện đủ, dòng này là thông tin
phụ và vẫn đọc được khi mở danh sách.

Tablet 768px và desktop 1440px: bảng hiện đúng, không tràn, `vue-tsc` sạch,
`vitest` 46/46, `npm run build` PASS.

## 5. Chưa kiểm
Máy thật (iPhone/Android) — mọi phép đo ở trên là trình duyệt mô phỏng đúng
kích thước và `pointer: coarse`; xoay ngang; chế độ chữ lớn của hệ điều hành.
