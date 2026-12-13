# A — Minimal: nhốt phần tử absolute vào vùng cuộn

- **Thay đổi:** thêm `position: relative` cho `.ef-main-content` (MainContent.vue). Chỉ một dòng CSS.
- **Vì sao đủ:** `span.visually-hidden` đang `position: absolute` sẽ lấy `<main>` làm gốc, bị `overflow-y: auto` cắt → không kéo dài `<html>` nữa.
- **Trước/Sau:** `pageScrollY 433 → 0`. Thanh phân trang vẫn nằm trong vùng cuộn của `<main>` (phải cuộn mới thấy).
- **File:** `src/components/layout/MainContent.vue`.
- **Effort:** 5 phút. **Rủi ro:** thấp (không đổi bố cục).
- **Tiêu chí:** đạt "pageScrollY = 0", **không** đạt "pager trong màn hình".
