# Verification — lượt chỉnh giao diện theo phản hồi người dùng

Bảy điểm người dùng nêu, mỗi điểm một mục: nguyên nhân → sửa ở đâu → đo lại.

## F14 (P1) — Toast không tự ẩn
**Hiện tượng:** "Đã duyệt sự kiện." hiện ra rồi nằm mãi, phải bấm × mới mất.
**Nguyên nhân:** `ToastContainer.vue` chỉ chạy thanh `toast__progress` theo `duration`
bằng CSS; **không có `setTimeout` nào phát `remove`** nên store không bao giờ bị dọn.
**Sửa:** thêm bảng timer trong `ToastContainer.vue` — mỗi toast có `duration > 0` được
hẹn giờ phát `remove`; timer bị xoá khi toast đóng tay hoặc component unmount.
**Đo:** `tests/unit/components/ToastContainer.spec.ts` (4 test mới) — phát `remove` sau
đúng `duration`, không hẹn giờ khi `duration = 0`, dọn timer khi toast bị đóng trước hạn,
mỗi toast một timer riêng. `vitest` 46/46 PASS.

## F15 (P1) — Số quả của lô sai (2 thay vì 12)
**Hiện tượng:** trang Kích hoạt in "quy mô 2 quả", "2 tem (1 tem/trái)" cho lô
`DL-GHMWZ4836A-010826`, trong khi bảng "Lô đã xuất" cùng lô ghi `0/12 đã in`.
**Nguyên nhân:** `unitCount = proofBundle.leaves.length` — đó là số **lá bằng chứng
Merkle** (sự kiện/neo chuỗi), không phải số trái.
**Sửa:** `unitCount` lấy từ `GET /batches/{id}/qr/codes` (mỗi tem = một trái), chỉ gọi
khi lô đã chốt dữ liệu; lô chưa kích hoạt hiển thị **"Chưa xác định"** thay vì đoán.
**Đo:** `node .audit/count4.cjs` → câu đối soát "… quy mô **12 quả**"; ô "Quy mô xuất kho"
= `12 quả`, "Mã QR in tem" = `12 tem (1 tem/trái)`.

## F16 (P2) — Cột "Thụ phấn → thu hoạch" trông như hai cột hỏng
**Hiện tượng:** ở `/varieties`, nhãn cột xuống dòng nằm sát mũi tên sắp xếp nên đọc thành
"THỤ PHẤN" + "THU HOẠCH" (một cột trống, một cột số).
**Nguyên nhân:** nhãn dài + `class="ef-nowrap"` nhưng **`.ef-nowrap` chưa từng được định
nghĩa** trong `src/styles/index.css` (dead class dùng ở 5 view).
**Sửa:** định nghĩa `.ef-nowrap { white-space: nowrap }`, đổi nhãn thành
**"Thu hoạch sau thụ phấn"** (khớp câu ở `BatchListView`).
**Đo:** header render một dòng `THU HOẠCH SAU THỤ PHẤN`; mọi `thead th` cao đều nhau
(46px @1440, 65px @768); `docW = 0`.

## F17 (P2) — Không có điểm nhấn màu ở dải số liệu và chi tiết lô
- `EfFocusStrip`: ô phụ không truyền `tone` rơi về màu chữ thường. Nay ô phụ mặc định
  lấy **màu nhấn của dải** (`--focus-accent`), số chính của dải "nông vụ" tô xanh accent;
  tone `muted` đổi sang `--ink-700` để số vẫn đọc được.
- `BatchDetailView`: hero có **nền pha màu + viền trái 4px theo trạng thái lô**
  (`--bdt-accent`), hai ô số liệu quyết định (Ngày canh tác, Nhật ký) in **cỡ 16px màu
  accent**, mốc đang diễn ra có nhãn dạng viên thuốc màu accent.
**Đo:** `node .audit/focus.cjs` — cả 7 trang có dải đều có ít nhất 3 giá trị mang màu
nhấn (xanh/ hổ phách/ đỏ theo ngữ nghĩa). Ảnh `.audit/v-detail.png`: nền pha xanh, viền
trái xanh, "80 ngày" và "1 sự kiện" tô xanh, "Kiểm định" là viên thuốc xanh.

## F18 (P2) — Trường xóa mềm nói quá nhiều
**Sửa:** cả 3 form (`VarietyView`, `CertificateView`, `GreenhouseView`): nhãn
`Trạng thái dữ liệu (is_active)` → **`Trạng thái`**, lựa chọn `Đang sử dụng (true)` /
`Xóa mềm (false)` → **`Đang sử dụng` / `Đã xóa`**, xoá hẳn đoạn giải thích dài.

## F19 (P2) — Tệp chứng nhận không bấm được
**Hiện tượng:** cột "Tệp" in khoá thô `certs/playwright-updated.pdf` (backend trả
`downloadUrl = null` cho 20/20 dòng) nên không xem được chứng chỉ.
**Sửa:** số chứng nhận và ô tệp thành nút mở modal **"Chi tiết chứng nhận"** (số, loại,
nhà màng, hiệu lực, trạng thái hiệu lực + trạng thái dữ liệu, tệp đính kèm); khi
`downloadUrl` có thì hiện liên kết "Mở tệp chứng nhận", khi không thì nói rõ
"Tệp chưa có liên kết tải trên máy chủ". Thêm tiện ích `.ef-linklike`.
**Đo:** `node .audit/verify4.cjs` → modal hiện `Chi tiết chứng nhận / Số chứng nhận
CERT-MWZ48JCJ / Loại VietGAP / Nhà màng GH-MWZ4836…`.

## F20 (P3) — Tên cột lô không thống nhất
**Sửa:** mọi bảng có cột mã lô dùng chung nhãn **"Mã lô"**: `/batches` (trước là "Lô"),
`/shipments` ("Lô"), `/events/review` ("Lô"); `/batches/exported` đã đúng từ trước.
**Đo:** `node .audit/verify5.cjs` — cả 7 bảng ở 1440 và 768 đều in `MÃ LÔ`, `docW = 0`.

## Hồi quy
`vue-tsc` sạch · `npm test` **46/46 PASS** · `npm run build` PASS · không có pageerror ở
8 route đã đi qua.
