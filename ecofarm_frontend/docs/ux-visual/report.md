# UX Visual — báo cáo lượt audit `/batches`

## Phạm vi
- **Audit:** `/batches` (Quản lý lô dưa), 3 khung hình 1440×900 · 768×1024 · 390×844, trạng thái có dữ liệu.
- **Công cụ:** `layout-audit.js` + `geometry-audit.js` (Playwright `page.evaluate`), ảnh chụp Playwright, 4 lượt `look_at_image` (không vượt ngân sách 5 ảnh/trang).
- **Coverage gaps:** 9 route còn lại chưa audit trong lượt này (danh sách trong `run-history.json`).

## Phát hiện theo mức độ
- **P0 (2):** document cuộn thêm 433px dù app shell cao 900px; một `span.visually-hidden` absolute thoát khỏi vùng cuộn của `<main>`.
- **P1 (1):** thanh phân trang ở y=1320 — ngoài màn hình, phải cuộn trong `<main>` mới bấm được.
- **P2 (3):** dải điểm nhấn lặp lại 3 con số; `.ef-daycount` 18px trong bảng 14px; cột "Công nhân" in số trần thiếu đơn vị.
- **P3 (3, hoãn):** 5/10 dòng có cột Tiến trình chỉ là vạch nhạt; hàng 11 chip lọc dày; link mã lô cao 14px.

## Đã sửa (3 cụm, tất cả ở tầng hệ thống)
1. **shell-double-scroll** — chọn B ("một mô hình cuộn + pager dính đáy") thay vì A (chỉ hết cuộn kép) và C (đổi cấu trúc bảng 7 trang). Kết quả đo: `pageScrollY 433 → 0`, `scrollHeight 1333 → 900`, pager luôn `bottom = 900` kể cả khi đã cuộn 400px.
2. **duplicate-stat-numbers** — bỏ phần liệt kê lại 12/5/3 trong `leadHint`.
3. **table-cell-typography** — `.ef-daycount` về 14px; cột Công nhân in `n người` / `—`.

## Vì sao chọn phương án đó
Xem `decisions/`. Tóm tắt: A rẻ nhưng chỉ sửa triệu chứng; C là đích dài hạn nhưng phải bỏ `overflow-x` của `.ef-table-wrap` ở 7 trang; B đạt cả hai tiêu chí với 3 file.

## Kiểm chứng
`verification/*.md` — 9 tiêu chí, tất cả PASS. `vue-tsc` sạch, `npm run build` PASS, `vitest` 42/42. Không hồi quy ở `/login`.

## Còn lại / chưa kiểm
- Chưa kiểm trạng thái **empty**, **loading**, **error** của `/batches` bằng ảnh chụp riêng.
- Chưa kiểm role khác (FARMER/QUALITY_CONTROL) trên cùng trang.
- Ba cụm P3 để lại (StageRail, chip row, link mã lô) — ghi ở `problems.md`.
- Không kiểm hành vi bàn phím (tab order) trong lượt này.

## Đạt tốt, giữ nguyên
- Một CTA chính duy nhất, nút phá huỷ đỏ nhạt không lấn át.
- 0 tràn ngang, 0 vi phạm tương phản ở cả 3 khung hình.
- Thang chữ 5 bậc; bảng có sắp xếp 3 trạng thái và chọn 10/25/50 dòng.
