# Full audit: Select / Dropdown / DatePicker / Popup toàn dự án

## 1. Nguyên nhân chính của "mũi tên đổi trạng thái nhưng không thấy danh sách"

Đo trực tiếp trong DOM khi mở ô chọn bên trong modal:

```
popup z-index = 80
modal z-index = 1055   ← BootstrapVueNext
backdrop      = 1052
elementFromPoint(tâm popup) = DIV.modal-body     ← popup bị modal đè
```

Thang z-index riêng của dự án (modal 60, toast 70) **thấp hơn** modal của
BootstrapVueNext (1055), nên popup Teleport nằm **dưới** modal: vẫn tồn tại trong
DOM, vẫn có toạ độ đúng, nhưng bị modal vẽ lên trên → người dùng chỉ thấy mũi tên
đổi chiều.

Sau khi sửa:

```
--z-popover: 99999   (danh sách / lịch)
--z-toast:   100000  (toast — trước đây 90 cũng bị modal che)
elementFromPoint(tâm popup) = SPAN.ef-select__opt-label   ← popup nằm trên cùng
```

Kèm theo: thêm `pointer-events: auto` cho `.ef-select__pop`, `.ef-date__pop`,
`.ef-ss__pop` (nhiều thư viện modal gắn `pointer-events: none` cho `body`, phần
Teleport ra ngoài sẽ mất thao tác chạm nếu không khai báo).

## 2. Kiến trúc Portal & định vị (đã có, rà lại toàn bộ)

Cả 3 component popup đều: `Teleport to="body"`, `position: fixed`, toạ độ lấy từ
`getBoundingClientRect()` của ô kích hoạt, rộng đúng bằng ô, cao tối đa 320px, có
thanh cuộn, nền trắng đặc + viền + bóng, **tự lật lên** khi dưới không đủ chỗ
(neo theo `bottom` để khoảng cách luôn 6px), cập nhật khi `scroll` (capture) và
`resize`, đóng khi bấm ra ngoài hoặc `Esc`.

## 3. Bảng kiểm sau khi sửa

| Hạng mục | Kết quả đo |
|---|---|
| `<select>` còn trong code | **0** (`document.querySelectorAll('select').length = 0`) |
| `input[type=date\|datetime-local]` | **0** |
| Popup ở trang danh sách (390px & 1440px × 7 trang) | **27/27** bám ô ≤12px, trong khung |
| Popup **trong modal** (tạo lô, sửa lô, chứng nhận, phiếu xuất) | **8/8** bám ô, trong khung, z-index 99999 > modal 1055 |
| Bấm được thật trong modal (thêm công nhân, sửa nhà màng) | popup bấm trúng, chọn được (`Admin Test`, `Đang sử dụng`) |
| Định dạng ngày | hiển thị `15/11/2026` → API nhận `2026-11-15` |
| Đóng bằng Esc / bấm ngoài | hoạt động ở cả 3 component |
| Vue type-checker / test / build | sạch · 46/46 · PASS |
| Quét 320/360/390 × 4 role | 0 cảnh báo |
| Route smoke 4 role | 0 lỗi |

## 4. Lỗi xoá lô (409 Conflict) — đã chặn từ trước khi gọi API

`DELETE /api/v1/batches/1301` → `409 {"code":2010,"message":"Batch data is locked…"}`.
Backend chỉ cho xoá lô **DRAFT + chưa có nhật ký + chưa phân công**.

Đã sửa phía giao diện:

- Nút **Xoá** tự **disable** kèm lý do (`title`), ví dụ lô 1301:
  `disabled=true | "Lô đã có nhật ký canh tác nên không xoá được."`
- Lỗi API được dịch sang tiếng Việt qua `src/api/problem.ts` (ánh xạ theo `code`:
  1008, 1011, 1015, 2001, 2010, 2011, 2013) — không còn đẩy câu tiếng Anh
  "Batch data is locked; workers cannot be assigned" ra cho người dùng.
- Luồng xoá thật đã kiểm: lô nháp sạch → `200 DELETE /v1/batches/1311` → về danh sách.

## 5. Lỗi "bấm Sửa không có gì xảy ra"

Nguyên nhân là do **chọn nhầm nút** khi kiểm thử, không phải lỗi sản phẩm: modal
"Sửa lô" có `Hủy` (outline) và `Lưu` (primary). Kiểm lại đúng nút:

```
200 PATCH /api/v1/batches/1308  → đóng modal, dữ liệu cập nhật
```

Trên điện thoại, nút **Sửa** ở thẻ lô mở thẳng modal: `/batches/1311?edit=1` →
modal "Sửa lô" + ô ngày, 0 lỗi console.

## 6. Rà soát toàn bộ màn hình (không bỏ sót)

| Màn hình | Control đã kiểm |
|---|---|
| Quản lý lô dưa | bộ lọc (ngày từ/đến, sắp xếp, nhà màng), modal Tạo lô (nhà màng/giống/ngày), nút Xem/Sửa/Nhật ký trên thẻ |
| Chi tiết lô | Sửa lô (ngày), Thêm công nhân (chọn nhiều), Xoá, Gỡ công nhân, QR |
| Nhật ký canh tác | Thời điểm ghi nhận (datetime), trường chọn theo loại việc, đính kèm ảnh |
| Quản lý giống dưa / nhà màng / chứng nhận | bộ lọc trạng thái, form tạo-sửa (trạng thái, loại, ngày hiệu lực/hết hạn) |
| Duyệt nhật ký canh tác | lọc từ/đến ngày, trạng thái, nhà màng, sắp xếp; modal từ chối; đính chính |
| Phiếu xuất kho | lọc lô/trạng thái/ngày; modal tạo phiếu (chọn lô) |
| Lô đã xuất kho | lọc neo blockchain, tem QR, khoảng ngày |
| Kiểm định & thu hoạch | chọn lô (tìm kiếm), ngày thu hoạch, thời điểm thu hoạch |
| Kích hoạt & in tem | BatchPicker (combobox có tìm kiếm) |
| Dashboard | ô chọn nhà màng, khoảng thời gian |
| Thanh phân trang | số dòng mỗi trang |

## 7. Danh sách file đã sửa trong đợt này

1. `src/styles/index.css` — z-index mới (`--z-popover: 99999`, `--z-toast: 100000`), `pointer-events: auto` cho popup, khối chặn `transform/filter/backdrop-filter/contain` trên modal, thẻ dashboard gọn cho mobile/tablet, màu mã chỉ xanh khi thật sự là link.
2. `src/api/problem.ts` — **mới**: dịch mã lỗi API sang câu tiếng Việt.
3. `src/views/batches/BatchDetailView.vue` — khoá nút Xoá + lý do, thông báo lỗi tiếng Việt, mở thẳng modal Sửa qua `?edit=1`.
4. `src/views/batches/BatchListView.vue` — nút Xem/Sửa/Nhật ký trên thẻ lô ở điện thoại.
5. `src/components/common/EfSelect.vue`, `EfDatePicker.vue`, `EfSearchSelect.vue` — (đã tạo ở đợt trước) rà lại neo `top/bottom`, `Esc`, chọn nhiều, `pointer-events`.
6. `src/components/common/Modal.vue` — bỏ `backdrop-filter`/`transform`, căn giữa bằng flex.

## 8. Ghi chú
- Dữ liệu test: đã xoá lô nháp 1311 tạo ở đợt trước (`200 DELETE`). Lô 1301/1308
  giữ nguyên.
- **Chưa kiểm**: máy thật iOS/Android; Safari (dùng `color-mix` có giá trị dự phòng).
- Huy hiệu **giọt nước xanh** ở mép phải trong ảnh chụp của bạn không phải thành
  phần của ứng dụng (không có trong mã) — đó là tiện ích nổi của điện thoại/trình duyệt.
