# Problems — cụm vấn đề (đã gộp theo nguyên nhân gốc)

## Cluster 1 — `shell-double-scroll` (P0)
- **Nguyên nhân gốc:** một `span.visually-hidden` đặt `position: absolute` không có tổ tiên định vị, nên thoát khỏi `overflow-y: auto` của `<main>` và kéo dài `<html>` lên 1333px; cộng thêm `body { overflow: hidden auto }` → trang có thanh cuộn thứ hai bên cạnh thanh cuộn của `<main>`.
- **Findings:** F1, F2, F3.
- **Bề mặt ảnh hưởng:** mọi trang trong app shell (mọi route dùng DefaultLayout).
- **Tiêu chí nghiệm thu:** `document.scrollingElement.scrollHeight - innerHeight = 0` ở 1440×900 và 768×1024 trên `/batches`; `.ef-pagination` luôn `bottom <= innerHeight`.

## Cluster 2 — `duplicate-stat-numbers` (P2)
- **Nguyên nhân:** `leadHint` của `EfFocusStrip` trên trang lô tự liệt kê lại 3 con số đã là 3 ô phụ.
- **Findings:** F4. **Tiêu chí:** dòng phụ không chứa lại bất kỳ con số nào trong `items`.

## Cluster 3 — `table-cell-typography` (P2)
- **Nguyên nhân:** `.ef-daycount` dùng `--fs-lg` (18px) trong bảng 14px; cột "Công nhân" in số trần không đơn vị, không theo quy ước "—".
- **Findings:** F5, F6. **Tiêu chí:** mọi ô số trong bảng dùng 12–14px, `tabular-nums`; ô rỗng hiển thị "—".

## Deferred (không sửa lượt này)
- F7 StageRail chỉ có vạch nhạt khi lô ở trạng thái Nháp — nên có nhãn bước hiện tại; cần thiết kế lại component rail cho bảng.
- F8 hàng 11 chip lọc — nên gom nhóm hoặc thu thành dropdown "Trạng thái" khi màn hình < 1280px.
- F9 vùng chạm của link mã lô 14px — chấp nhận cho link trong ô bảng; sẽ xử lý cùng lúc với việc tăng chiều cao hàng.

## Cluster 4 — `exported-anchor-filter` (P1)  → đã sửa
- **Nguyên nhân gốc:** hai định nghĩa "đã neo" cùng tồn tại. Dải điểm nhấn đếm theo
  `publicTxHash` (chuỗi công khai), còn bộ lọc và cột bảng dùng `anchorStatus`
  (sổ cái nội bộ, luôn `CONFIRMED`). Bộ lọc "Chưa neo" vì thế trả rỗng dù có 18 lô.
- **Findings:** F10. **Tiêu chí:** số dòng của từng lựa chọn lọc phải khớp với ô đếm
  tương ứng trong dải điểm nhấn. Chi tiết: `verification/exported-anchor-filter.md`.

## Cluster 5 — `activation-batch-picker` (P1)  → đã sửa
- **Nguyên nhân gốc:** ô chọn lô dùng `<select>` native nên chỉ chở được chuỗi mã lô —
  không trạng thái, không tìm kiếm — trong khi quyết định của trang là "lô này neo được
  chưa"; và khối đối soát in số liệu VietGAP hằng số (`Brix 0°Bx`, `17/14 ngày`,
  modal: `14.2° Bx`, `Âm tính`) cho mọi lô, kể cả lô Nháp.
- **Findings:** F11, F12. **Tiêu chí:** tìm được lô trong ≤ 3 ký tự gõ; mỗi dòng nêu
  rõ trạng thái + kết luận neo; mọi con số trong câu đối soát lấy từ QC/public trace,
  thiếu dữ liệu thì ghi "chưa có số liệu". Chi tiết:
  `verification/activation-batch-picker.md`.

## Ghi nhận (backend, không sửa ở frontend)
- **F13:** `GET /api/v1/batches/{id}/tasks` trả **403** cho SYSTEM_ADMIN (thấy trên
  `/batches/:id`). UI đã hiển thị alert "Không tải được công việc: …" nên đây là việc
  phân quyền phía backend, không phải lỗi im lặng.

## Lượt 2 (theo phản hồi người dùng) → cả 7 cụm đã sửa
| Cụm | Mức | Nguyên nhân gốc |
|---|---|---|
| `toast-no-autodismiss` | P1 | Toast chỉ có thanh progress CSS, không có `setTimeout` phát `remove`. |
| `activation-unit-count` | P1 | Số quả lấy từ `proofBundle.leaves` (lá Merkle), không phải số tem/trái. |
| `variety-pollination-column` | P2 | Nhãn cột dài + `.ef-nowrap` chưa được định nghĩa → xuống dòng như hai cột. |
| `focus-strip-accent` | P2 | Ô phụ không truyền `tone` rơi về màu chữ thường; hero chi tiết lô không có nền/viền màu. |
| `soft-delete-wording` | P2 | Lộ chi tiết kỹ thuật (`is_active`, `true/false`) + đoạn giải thích dài. |
| `certificate-file-viewer` | P2 | `downloadUrl` luôn null, ô tệp chỉ in khoá thô, không bấm được. |
| `batch-column-label` | P3 | Cùng một cột mang ba nhãn khác nhau: Lô / Mã lô / Mã. |

Chi tiết và số đo: `verification/ui-pass-2.md`.

## Cluster 6 — `log-page-mobile` (P0)  → đã sửa
- **Nguyên nhân gốc:** `html, body { overflow: hidden }` dành cho app shell, nhưng
  `LogLayout` không có vùng cuộn riêng → ở 390×844 nội dung 1046px bị cắt, hai trường cuối
  và nút Lưu không thể tới. Cộng thêm thẻ "Hình ảnh thực địa" chỉ có nút disabled (142px),
  nav đáy trùng với nút back, và nút Lưu nằm cuối biểu mẫu.
- **Findings:** F21 (không cuộn), F22 (thẻ chết + nhãn trùng), F23 (CTA ngoài tầm với).
- **Tiêu chí:** cuộn được tới trường cuối ở 390×844; nút Lưu luôn trong khung nhìn; nhãn
  chip không bị cắt; không còn khối chỉ chứa nút disabled.
- Chi tiết & số đo: `verification/batch-log-page.md`.

## Cluster 7 — `log-page-polish` (P1–P3) → đã sửa
- **G1** nav đáy co 78px vì flex item có `margin:auto` mà thiếu `width`.
- **G2** cột giá trị timeline 43px do `grid-template-columns: minmax(90px,auto) 1fr` +
  `overflow-wrap: anywhere` → bẻ giữa token giờ/ngày.
- **G5/G6** media query chip đặt trước `.ef-chip-btn` nên bị ghi đè (chip mồ côi ở tablet).
- **G7–G9** thiếu `h1`, hai nút icon rộng 41px, nút Lưu disabled không đọc ra là nút.
- Chi tiết + đánh giá 8 góc nhìn: `verification/batch-log-page-2.md`.
