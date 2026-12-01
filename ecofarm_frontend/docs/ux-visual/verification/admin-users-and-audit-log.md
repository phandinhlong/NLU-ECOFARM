# Quản trị người dùng & nhật ký hệ thống (vai trò ADMIN)

Thêm hai màn hình quản trị còn thiếu, làm cả backend lẫn frontend và kiểm thử
bằng API thật + trình duyệt thật.

## Backend

### Quản lý người dùng — `/v1/users` (chỉ ADMIN)

| Method | Path | Việc |
|---|---|---|
| GET | `/v1/users` | Giữ nguyên: ô chọn công nhân (phân trang con trỏ) |
| GET | `/v1/users/page` | Danh sách quản trị: `role`, `keyword`, `active`, `page`, `size` → trả `totalElements` |
| GET | `/v1/users/{id}` | Một tài khoản |
| POST | `/v1/users` | Tạo tài khoản + gửi email kích hoạt (mật khẩu do người dùng tự đặt) |
| PATCH | `/v1/users/{id}` | Đổi họ tên (email là định danh đăng nhập, không sửa) |
| PUT | `/v1/users/{id}/roles` | Gán lại toàn bộ vai trò |
| PATCH | `/v1/users/{id}/status` | Khoá / mở khoá |
| PUT | `/v1/users/{id}/password` | **Đặt mật khẩu trực tiếp** cho người dùng |
| POST | `/v1/users/{id}/resend-activation` | Gửi lại email kích hoạt |

Chốt an toàn:
- Không tự khoá tài khoản của mình (mất quyền truy cập ngay).
- Không tự bỏ vai trò ADMIN của mình.
- Không để hệ thống hết ADMIN đang hoạt động (`countActiveWithRole`).
- Mật khẩu đặt trực tiếp: 8–72 ký tự, **không** ghi vào nhật ký; tài khoản đang
  chờ kích hoạt sẽ được kích hoạt luôn.
- Mọi thao tác ghi đều vào `audit_logs`: `USER_CREATE`, `USER_UPDATE`,
  `USER_ROLES`, `USER_LOCK`, `USER_UNLOCK`, `USER_PASSWORD_RESET`,
  `USER_RESEND_ACTIVATION`.

### Nhật ký hệ thống — `/v1/audit-logs` (chỉ ADMIN)

| Method | Path | Việc |
|---|---|---|
| GET | `/v1/audit-logs` | Lọc `actorId`, `action`, `entity`, `from`, `to`, `keyword`, `page`, `size` |
| GET | `/v1/audit-logs/{id}` | Một bản ghi |
| GET | `/v1/audit-logs/filter-options` | Danh mục hành động + đối tượng đã từng có (đổ vào ô lọc) |

`keyword` tìm trong nội dung JSON **và** tên/email người thao tác (trước khi sửa
chỉ tìm trong JSON nên gõ tên người không ra kết quả).

## Frontend

- `/users` — bảng đầy đủ từ 1200px, danh sách thẻ dưới ngưỡng đó; bộ lọc
  (từ khoá, vai trò, trạng thái) nằm sau nút "Bộ lọc" theo chuẩn mobile/tablet
  của dự án; một hộp thoại duy nhất cho tạo/sửa/quyền/khoá/mật khẩu.
- `/audit-logs` — dòng thời gian có vạch màu theo nhóm hành động, lọc theo hành
  động/đối tượng/khoảng ngày/từ khoá, xem chi tiết, xuất CSV (tối đa 1000 dòng).
- Sidebar: nhóm mới "Quản trị" với 2 mục, chỉ ADMIN thấy; route khai báo
  `roles: ['ADMIN']`.

## Kiểm thử thật

API (curl, đăng nhập ADMIN):

```
POST /users            → 201 {"id":12,...,"active":false}
PATCH /users/12        → 200 đổi họ tên
PUT /users/12/roles    → 200 ["FARMER","PACKER"]
PATCH /users/12/status → 200 active:false → true
PUT /users/12/password → 200; đăng nhập bằng mật khẩu mới OK, mật khẩu cũ 1003
PATCH /users/2/status (tự khoá)      → 1008
PUT  /users/2/roles  (tự bỏ ADMIN)   → 1008
PUT  /users/12/password "123"        → 400 "Mật khẩu phải từ 8 đến 72 ký tự"
GET  /audit-logs?action=USER_PASSWORD_RESET → có bản ghi
GET  /audit-logs?keyword=system → 65 bản ghi (khớp tên người thao tác)
Engineer gọi /users/page và /audit-logs → 1008 (đúng quyền)
```

Trình duyệt (Playwright, thật):

```
tạo người dùng   : 12 → 13 dòng, toast "Đã tạo tài khoản…"
đặt mật khẩu     : toast OK, hộp thoại chuyển "Đang hoạt động"
khoá tài khoản   : hộp thoại "Đã khoá", bảng "Đã khoá", API active=false
xuất CSV         : tải được nhat-ky-he-thong-2026-11-29.csv
390 / 768 / 1440 : không tràn ngang, không lỗi console, nút chạm ≥ 40px
```

`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · `roles-smoke` không lỗi.

## Còn lại

- Ba tài khoản thử (`farmer.qa@ecofarm.com`, `qa.*@ecofarm.com`) đã được **khoá**;
  hệ thống chưa có API xoá người dùng nên muốn xoá hẳn phải làm trực tiếp trong DB.
- Bảng `qr_scan_logs` và nhóm `outbox_events`/`anchors` (sức khoẻ chuỗi) chưa có
  màn hình — để phát triển tiếp khi cần.
