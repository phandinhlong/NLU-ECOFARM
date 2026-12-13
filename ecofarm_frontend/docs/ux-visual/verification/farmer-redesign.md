# Làm lại giao diện vai trò NÔNG DÂN (điện thoại + máy tính để bàn)

Ba màn hình của công nhân: `/farmer` (lô của tôi), `/farmer/batches/:id` (chi tiết
lô), `/batches/:id/log` (ghi nhật ký).

## Lỗi nghiêm trọng đã sửa: không cuộn được

`src/styles/index.css` đặt `html, body { overflow: hidden }` cho app shell, nên
`FarmerLayout` phải tự làm vùng cuộn (như `LogLayout` đã làm). Trước đây không có:

| Màn | Nội dung | Khung nhìn | Kết quả |
|---|---|---|---|
| 390px | 6204px | 844px | chỉ thấy 3 thẻ đầu, 17 thẻ còn lại **không tới được** |
| 768px | 3231px | 1024px | mất 2/3 danh sách |
| 1440px | 2173px | 900px | mất hơn nửa danh sách |

Sửa: `.ef-farmer { height: 100dvh; overflow-y: auto; overscroll-behavior: contain }`.
Đo lại: cả 3 màn hình đều cuộn được, thẻ cuối tới được, chân thanh Lưu cách nav 42px.

## Trang "Lô của tôi" — thiết kế lại

Trước: 20 thẻ cao ~275px, không tìm kiếm, không lọc, muốn ghi nhật ký phải mở
chi tiết rồi mới bấm (3 lần chạm). Nay:

1. **Dải số liệu** (EfFocusStrip): tổng lô · đang canh tác · còn nháp · đã qua thu
   hoạch. Ba ô phụ **cộng lại đúng bằng tổng** — trước đây "Đã xong" chỉ đếm
   ACTIVE/SHIPPED nên một công nhân toàn lô đã kiểm định thấy "20 lô" mà cả ba ô
   đều 0. Gợi ý dưới số lớn: "N lô sắp thu hoạch trong 14 ngày".
2. **Tìm kiếm + chip lọc trạng thái**: từ 768px nằm chung một hàng với ô tìm kiếm;
   dưới 576px chip cuộn ngang (6 nhóm không vừa 358px). Chip chỉ hiện trạng thái
   thật sự có trong danh sách.
3. **Thẻ lô gọn** (~150px thay vì 275px): mã lô **không bị bẻ dòng** (`white-space:
   nowrap` + ellipsis + `title`), tiến trình, 3 dòng meta có icon, và **hai nút**:
   `Ghi nhật ký` (hành động chính, 40px, vô hiệu khi lô đã khoá) + `Chi tiết`.
   Từ 2 chạm còn 1 chạm để tới biểu mẫu ghi nhật ký.
4. Ô tìm kiếm cao 44px (mặc định `.ef-input` chỉ 30px — quá nhỏ để chạm).
5. Bố cục: 1 cột < 768px · 2 cột 768–1199px · 3 cột ≥1200px. Khung nội dung
   1100px, nới **1240px** từ 1400px (trước để trống ~185px mỗi bên trên 1440px).

## Trang chi tiết lô

- **Nút "Ghi nhật ký" lên đầu trang** (trước nằm trong khối nhật ký ở cuối, phải
  cuộn mới thấy). Trên điện thoại nút chiếm trọn bề ngang.
- Danh sách nhật ký giới hạn 5 mục gần nhất + liên kết "Xem toàn bộ nhật ký".
- Giá trị dài (nội dung ghi chú) chiếm trọn bề ngang thẻ trên điện thoại thay vì
  bị dồn vào cột ~150px rồi bẻ 3 dòng răng cưa.
- Mã nhà màng bọc trong `.ef-nowrap`: hết cảnh "GH-" cuối dòng, "MWZ4BG1Q" đầu dòng.

## Thanh tiến trình 6 bước (StageRail)

- Nhãn xếp theo **lưới 6 cột trùng đúng 6 đoạn thanh** (trước dùng
  `justify-content: space-between` nên nhãn "Kiểm định" lệch hẳn sang phải so với
  đoạn của nó).
- Mọi nhãn cao đúng 2 dòng để không nhãn nào lơ lửng.
- **Dưới 576px bỏ 6 nhãn**, thay bằng một câu "Bước 4/6 · Đạt kiểm định" — 6 nhãn
  trên 390px xuống 2 dòng so le, đọc rất mệt.

## Bỏ thanh điều hướng đáy

Thanh đáy chỉ có **một** mục ("Lô của tôi") nhưng chiếm 55px chiều cao và che nội
dung. Đã bỏ; đệm đáy của vùng nội dung trả về 32px. Các trang con đều có liên kết
quay lại ("← Lô của tôi").

## Đo lại (Playwright, dữ liệu thật của công nhân — 20 lô)

| Breakpoint | Tràn ngang | Mục chạm < 40px | Cuộn |
|---|---|---|---|
| 390×844 (cảm ứng) | không | 0 | OK, thẻ cuối tới được |
| 768×1024 (cảm ứng) | không | 0 | OK |
| 1024×768 (cảm ứng) | không | 0 | OK |
| 1280×800 (chuột) | không | 0 mục cần thiết | OK |
| 1440×900 (chuột) | không | — | OK |

`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · `roles-smoke` (6 vai trò)
không lỗi.

## Ghi chú

- Nhãn "Nhà mạng"/"Ngày thụ phấn"/"Đạt kiểm định" trong mã nguồn đúng chính tả;
  các chữ "Nhã mạng", "Ngày thu phân", "Chưa kích hoạt" trong một số ảnh đánh giá
  là do bộ đọc ảnh nhận sai dấu.
- Ảnh chụp và số đo nằm trong `.audit/farmer/` và các script `farmer-*.cjs`.
