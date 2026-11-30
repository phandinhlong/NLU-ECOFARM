# Đánh giá 360° — trang Ghi nhật ký canh tác (`/batches/:id/log`)

Lượt 2: sửa các lỗi còn lại sau lượt trước, đánh giá lại từ 8 góc nhìn.
Ảnh đo: `.audit/final-390.png`, `.audit/final-768.png`, `.audit/final-1918.png`.

## Lỗi tìm được trong lượt này (đều là lỗi đo được, không phải cảm tính)

| # | Lỗi | Bằng chứng đo | Mức |
|---|---|---|---|
| G1 | Nav đáy co còn **78px** thay vì 1100px; nhãn "Chi tiết lô" bị bẻ đôi | `navBox.w = 78`, mỗi item 38px | P2 |
| G2 | Cột giá trị timeline chỉ **43px** → "07:00:00 29/11/2026" bị bẻ giữa token | `.ef-timeline__val w = 43`, `lines = 2` | P1 |
| G3 | Nút Lưu rộng **736–900px** (hết bề ngang cột) trông như thanh chứ không như nút | `saveW 736` @768 | P3 |
| G4 | Hàng hành động "trôi" dưới thẻ, không có đường phân cách | ảnh 1918 | P3 |
| G5 | Chip ở tablet rơi **5 + 1** (một chip mồ côi) | `rows = 2, perRow = 5` | P2 |
| G6 | CSS chip của lượt trước **không có hiệu lực**: media query nằm trước định nghĩa `.ef-chip-btn` | `padding` vẫn 16px thay vì 10px | P2 (lỗi ngầm) |
| G7 | Trang không có **`<h1>`** (cây tiêu đề bắt đầu từ `h2`) | `h1 = 0` | P3 (a11y) |
| G8 | Hai nút chỉ có biểu tượng rộng **41px** (< 44px) | `w = 41` | P3 (a11y) |
| G9 | Nút Lưu disabled gần như vô hình (xám trên xám) | contrast thấp, không viền | P3 |

## Nguyên nhân gốc của từng lỗi

- **G1:** `.ef-log__nav` là flex item của `.ef-log` (flex column). `margin: 0 auto` trên item
  **co nó về max-content** khi không khai báo `width`. → thêm `width: 100%` + `max-width: 420px`
  (thanh 2 mục không nên rộng 1100px).
- **G2:** `.ef-timeline__data { grid-template-columns: minmax(90px,auto) 1fr }` — cột nhãn
  `auto` ăn theo max-content của "Thu hoạch dự kiến" nên bóp cột giá trị còn 43px; cộng thêm
  `overflow-wrap: anywhere` bẻ giữa token. → đổi sang tỉ lệ `1fr / 1.15fr` + `overflow-wrap: normal`
  + canh phải + `tabular-nums`; và cột phụ dùng `compact` (bỏ bảng số liệu) vì 250px không đủ.
- **G5/G6:** thứ tự CSS — media query đặt **trước** `.ef-chip-btn` nên bị rule gốc ghi đè.
  → chuyển 2 block media query xuống sau `.ef-chip-btn.is-active`.
- **G7–G9:** thiếu chủ đích, không phải do layout.

## Đã sửa
1. `LogLayout.vue`: `width:100% + max-width:420px` cho nav; tiêu đề thành `<h1>`; `min-width:44px`
   cho nút icon; bo góc/viền nav gọn.
2. `EventTimeline.vue`: thêm prop `compact` (bỏ bảng số liệu) — dùng cho cột phụ.
3. `BatchLogView.vue`: sidebar `compact + limit 3`; nút Lưu `width:auto; min-width:280px`
   canh phải; hàng hành động có đường phân cách; trạng thái disabled có viền + chữ rõ.
4. `styles/index.css`: sửa grid `.ef-timeline__data`, chuyển media query chip xuống đúng chỗ,
   lưới chip 2 cột (điện thoại) / 3 cột (≥420px) / 1 hàng (từ tablet).

## Đo lại sau khi sửa

| Chỉ số | 390 | 768 | 1918 |
|---|---|---|---|
| Cuộn được tới trường cuối | có (266px) | không cần | không cần |
| Nút Lưu trong khung nhìn | có | có | có |
| Hàng chip | 3 hàng × 2 | **1 hàng × 6** | 1 hàng × 6 |
| Nhãn chip bị cắt | 0/6 | 0/6 | 0/6 |
| Bảng số liệu bị bẻ token | không còn (compact) | — | — |
| Nav đáy | ẩn (đúng) | ẩn (đúng) | **420px, 2 tab đều nhau** |
| `h1` | 1 | 1 | 1 |
| Tràn ngang `docW` | 0 | 0 | 0 |

---

# Đánh giá theo 8 góc nhìn

Thang 10. Điểm "trước" là trạng thái trong ảnh người dùng gửi (1918×952), "sau" là bản hiện tại.

### 1. Người dùng thực địa (kỹ sư/công nhân, điện thoại) — **2 → 8**
Trước: trang **không cuộn được**, trường cuối và nút Lưu nằm ngoài tầm với; đây là lỗi chặn
hoàn toàn công việc. Sau: cuộn được, nút Lưu luôn ở đáy, chip chọn loại việc đủ chữ, băng
nhận diện lô 1 dòng. Trừ 2 điểm vì **chưa đính kèm được ảnh** (backend chưa có) — với công
việc đồng ruộng thì ảnh là bằng chứng quan trọng.

### 2. Desktop (≥1280) — **6.5 → 8.5**
Trước: timeline trong cột 250px bị bẻ chữ, nav đáy co 78px, hàng Lưu trôi. Sau: timeline gọn
(chỉ loại việc + trạng thái + giờ, có "Xem tất cả"), nav 420px cân, hàng Lưu có phân cách và
nút 280px canh phải. Trừ 1.5 điểm vì ở 1918px trang vẫn còn khoảng trống lớn phía dưới —
bản chất form ngắn, không phải lỗi bố cục, nhưng vẫn là điểm trừ thị giác.

### 3. Tablet (768–1024) — **5 → 8.5**
Trước: chip mồ côi 5+1, nút Lưu rộng hết cột. Sau: một hàng chip 6 mục, nút Lưu nằm trong
thanh cố định đáy đúng kiểu tablet. Trừ 0.5 vì ở 768 vẫn chưa dùng cột phụ (hợp lý).

### 4. Thứ bậc thị giác & tính hài hòa — **6 → 8.5**
Việc bắt buộc (chọn loại công việc) đứng đầu và có màu khi chọn; nút chính là điểm nhấn duy
nhất màu xanh đậm; mọi thẻ cùng bán kính/viền/khoảng cách; "Đăng xuất" đã hạ xuống nút viền
trung tính nên không tranh chấp với nút Lưu. Trừ 1.5 vì mật độ chữ trong thẻ "Thời điểm &
chi tiết" còn dày khi mở loại việc 5 trường (các nhãn đều 12px, không có nhóm).

### 5. Khả năng truy cập (a11y) — **5 → 8**
Đã có `h1`, mọi `input/select` đều có `<label for>`, chữ phụ 12px đạt tương phản **5.68:1**
(AA), vùng chạm 44px, nút icon có `aria-label`, chip có `aria-pressed`, `role=listbox` không
áp dụng (đây là nút, đúng hơn). Trừ 2 vì: chưa có skip-link, chưa có thông báo `aria-live`
riêng cho lỗi lưu (đang dùng `BAlert` — trình đọc màn hình có thể bỏ qua), và ô
`datetime-local` hiển thị `mm/dd/yyyy` theo locale trình duyệt.

### 6. Kỹ thuật & bảo trì — **7 → 8**
Sửa ở tầng hệ thống (`.ef-timeline__data`, `.ef-chips`) chứ không vá từng trang; thêm prop
`compact`/`limit` cho component thay vì tạo bản sao. Trừ 2 vì: `LogLayout` có hai chỗ ghi đè
CSS do đặc thù layout riêng (`overflow`, `.ef-log__bar .btn`), và **trang này chưa có test
tự động** — mọi kiểm chứng là đo Playwright thủ công.

### 7. Nội dung & ngôn ngữ — **6 → 8**
Bỏ câu lặp giờ, tách nhãn trùng "Thời điểm" → "Thời điểm ghi nhận", tiêu đề "Thời điểm &
chi tiết" khớp nội dung thật. Trừ 2 vì các nhãn trong timeline ("Kiểm định", "Đã ghi chuỗi")
vẫn dùng thuật ngữ kỹ thuật của backend và định dạng ngày trong ô nhập chưa theo `vi-VN`.

### 8. Hiệu năng — **8 → 8**
`limit=3` + `compact` giảm hẳn DOM của cột phụ; không thêm request nào mới ở trang này.
Trừ 2 vì trang vẫn gọi `GET /batches/{id}/qc` qua composable dùng chung (dữ liệu chỉ dùng để
hiển thị Brix trong câu đối soát ở trang khác) — chấp nhận được nhưng là request "miễn cưỡng".

**Điểm tổng (trung bình có trọng số theo mức độ ảnh hưởng công việc):**
trước **4.9/10** → sau **8.3/10**. Không đạt 9+ vì ba việc còn phụ thuộc backend/quyết định
sản phẩm: đính kèm ảnh, định dạng ngày `vi-VN`, và test tự động cho luồng ghi nhật ký.

## Còn lại (biết và chấp nhận)
- Khoảng trống lớn ở màn ≥1600px khi form ngắn — không sửa vì sẽ phải thêm nội dung không có.
- `datetime-local` hiển thị theo locale trình duyệt.
- Đính kèm ảnh: nút bị bỏ, chỉ còn một dòng chú thích; cần backend trước khi làm UI.
- Chưa kiểm bằng trình đọc màn hình thật hay thiết bị thật.

## Hồi quy
`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · smoke 11 route không lỗi ·
`docW = 0` ở 390/768/1000/1280/1918.

---

# Lượt 3 — theo ảnh 1918px người dùng gửi lại

## Điều tôi kiểm tra trước khi sửa (để không sửa sai chỗ)

| Nghi vấn trong ảnh | Kết luận sau khi đo | Xử lý |
|---|---|---|
| Chip "Đã ghi chuối" là lỗi chính tả | **Không phải** — source là `CONFIRMED: 'Đã ghi chuỗi'`; mô hình thị giác đọc nhầm dấu | không sửa |
| Header có 2 avatar trùng nhau | **Không phải** — chỉ có 1 `.ef-avatar` ("SA"); ảnh chụp nhìn thành hai vòng | không sửa |
| Thanh nav đáy "trôi" giữa trang | **Đúng, và là thừa**: nav chỉ có "Nhật ký" (= trang đang mở) và "Chi tiết lô" (= nút back) | **xoá hẳn nav**; nút back ghi rõ "Chi tiết lô" ở desktop (đo: `backW 44 → 99`) |
| Nút Lưu bị vô hiệu hoá trông yếu | Đúng, nhưng là chủ ý; đã tăng tương phản ở lượt 2 | giữ |
| Dải "Bắt buộc" nằm lẫn trong câu phụ | Đúng — khó thấy đâu là điều kiện bắt buộc | tách thành **badge hổ phách ở góc phải tiêu đề** |

## Hệ quả của việc bỏ nav
- Ở 1918px, trang kết thúc sạch sau hàng Lưu, không còn widget lơ lửng.
- `docH = innerH` ở cả 390/768/1918 → không có vùng cuộn thừa khi form ngắn.
- Đường đi không mất: nút back ở header (có nhãn khi ≥992px) và link "Xem tất cả" trong thẻ nhật ký.

## Điểm còn yếu, nói thẳng
1. **Khoảng trống dưới cùng ở màn rộng** (~35–40% chiều cao khi form ngắn) — form chỉ có 1–5 trường nên
   không có gì để lấp; muốn hết phải thêm nội dung không có thật (vi phạm nguyên tắc không bịa dữ liệu).
2. **Nút Lưu disabled vẫn là phần yếu nhất về thị giác** — đã có viền + chữ rõ nhưng bản chất là trạng thái chờ.
3. **Chưa có ảnh thực địa** (backend chưa có API) — chỉ còn một dòng chú thích.
4. **Chưa có test tự động** cho luồng ghi nhật ký: mọi số liệu ở đây là đo Playwright thủ công.

## Đo lại lượt 3
| Chỉ số | 390 | 768 | 1918 |
|---|---|---|---|
| Nav đáy | không có | không có | không có |
| Nút back | 44×44 icon | 44×44 icon | 99px có nhãn "Chi tiết lô" |
| Nút Lưu trong khung nhìn | có | có | có |
| `docW` | 0 | 0 | 0 |
| Cuộn dọc thừa | 0 | 0 | 0 |

`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS.
