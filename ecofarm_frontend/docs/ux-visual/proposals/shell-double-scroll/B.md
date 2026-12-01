# B — Restructure: app-shell một mô hình cuộn + phân trang dính đáy

- **Thay đổi:**
  1. `html, body { height: 100%; overflow: hidden }` — tài liệu không bao giờ cuộn.
  2. `.ef-main-content { position: relative }` để nhốt phần tử absolute (gốc rễ của F3).
  3. `.ef-pagination { position: sticky; bottom: 0 }` — thanh phân trang luôn nằm trong màn hình, kể cả khi bảng dài.
- **Trước/Sau:** hai thanh cuộn → một thanh cuộn duy nhất (vùng nội dung); pager `top 1320` → luôn `bottom = 900`.
- **Wireframe:**
  ```
  ┌─────────┬──────────────────────────────┐
  │ sidebar │ header                       │
  │  (cao   │ breadcrumb                   │
  │  100vh) │ ┌ nội dung (cuộn) ─────────┐ │
  │         │ │ strip / filters / table  │ │
  │         │ └──────────────────────────┘ │
  │         │ [ pager — sticky đáy ]       │
  └─────────┴──────────────────────────────┘
  ```
- **File:** `src/styles/index.css`, `MainContent.vue`, `EfPagination.vue`.
- **Effort:** 20 phút. **Rủi ro:** trung bình — phải kiểm trang auth và modal không bị khoá cuộn.
- **Tiêu chí:** pageScrollY = 0 ở mọi viewport; pager luôn trong màn hình; không hồi quy ở `/login`.
