# <Việc được kiểm> — kiểm chứng <dd/mm/yyyy>

> Mẫu: copy thành `docs/verification/<việc>-<ngày>.md`. Đây là **bằng chứng**, không phải
> lời kể. Viết xong tự đọc lại: có câu nào không kèm lệnh/ảnh không?

- Người kiểm: <tên/AI> · Môi trường: dev | staging | prod · Phiên bản: <commit/ngày>
- Tài khoản đã dùng: <vai trò → email>

---

## 1. Đã kiểm

| # | Nội dung | Cách kiểm | Kết quả |
|---|---|---|---|
| 1 |  | lệnh / thao tác trên giao diện |  |
| 2 |  |  |  |

Ví dụ dòng đạt yêu cầu:

| 3 | Danh sách 20 dòng/trang | mở /batches, đếm dòng | 20 dòng, tổng 137 lô |
| 4 | Vai trò nông dân chỉ thấy lô được giao | đăng nhập farmer@, đếm | 4/137 lô |
| 5 | API chặn đóng gói xem danh sách người dùng | curl bằng packer@ | 403 + mã 1008 |

---

## 2. Đo giao diện

| Breakpoint | Tràn ngang | Nút < 36px | Ô nhập < 16px | Ghi chú |
|---|---|---|---|---|
| 390 × 844 | không / TRÀN |  |  |  |
| 768 × 1024 |  |  |  |  |
| 1200 × 900 |  |  |  |  |
| 1440 × 900 |  |  |  |  |

Ảnh: `verify/<việc>-390.png`, `-768.png`, `-1200.png`, `-1440.png`

---

## 3. Kiểm API (dán đầu ra thật)

```bash
# 200 — thành công
$ <lệnh>
<đầu ra rút gọn>

# 400 — dữ liệu sai
$ <lệnh>
<đầu ra>

# 403 — thiếu quyền (dùng tài khoản nào)
$ <lệnh>
<đầu ra>

# 404 — không tồn tại
$ <lệnh>
<đầu ra>
```

---

## 4. Kiểm tự động

| Bộ test | Lệnh | Kết quả |
|---|---|---|
| Backend unit | `./mvnw test` | <x> test, 0 lỗi |
| Frontend unit | `npm test` | <y> test, 0 lỗi |
| Kiểu dữ liệu | `npm run type-check` | sạch |
| Build | `npm run build` | PASS |

---

## 5. Chưa kiểm được

| Nội dung | Vì sao |
|---|---|
| Safari thật trên iPhone | chỉ mô phỏng bằng Chromium |
| Dữ liệu > 10.000 bản ghi | chưa có môi trường tương ứng |

(Bắt buộc có mục này. Không có nghĩa là hoặc đã kiểm hết — hiếm khi đúng — hoặc đang
che phần chưa làm.)

---

## 6. Lỗi phát hiện & đã sửa trong đợt này

| Lỗi | Nguyên nhân | Đã sửa |
|---|---|---|
|  |  |  |

---

## 7. Rủi ro còn lại

- ...
