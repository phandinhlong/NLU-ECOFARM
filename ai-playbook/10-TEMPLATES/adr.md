# ADR <số 4 chữ số> — <tên quyết định>

> Mẫu: copy thành `docs/adr/0001-<ten>.md` rồi điền. Mỗi lần đổi kiến trúc, dữ liệu,
> cách tính số liệu, hoặc chọn thư viện lớn thì viết một ADR. Ngắn mới được viết.

- **Ngày**: <dd/mm/yyyy>
- **Trạng thái**: đề xuất | đã chấp nhận | đã thay thế bởi ADR-<số>
- **Người quyết định**: <tên>

---

## 1. Bối cảnh

Chuyện gì đang xảy ra khiến phải quyết. Ràng buộc cụ thể: thời gian, người, dữ liệu,
môi trường chạy, yêu cầu từ bên ngoài.

Ví dụ: *"Cần hiển thị danh sách 12.000 mã tem cho bộ phận đóng gói. Hiện API trả toàn
bộ trong một lần, trình duyệt treo sau 3 giây, có lô 100.000 tem."*

---

## 2. Các phương án đã cân nhắc

| # | Phương án | Ưu | Nhược | Chi phí |
|---|---|---|---|---|
| A |  |  |  |  |
| B |  |  |  |  |
| C | Không làm gì |  |  |  |

---

## 3. Quyết định

Chọn **<A/B/C>** vì: <1–3 câu, lý do quyết định, không phải liệt kê lại ưu nhược>.

---

## 4. Hệ quả

**Được:**
- ...

**Mất / phải chịu:**
- ...

**Việc phải làm kèm theo:**
- [ ] (ví dụ: cập nhật docs/api-contract.md, thêm index, sửa màn hình X)

---

## 5. Cách kiểm chứng quyết định đúng

Nêu số đo cụ thể và thời điểm xem lại.

Ví dụ: *"Sau khi đổi, danh sách 12.000 tem phải tải trang đầu < 1 giây (đo bằng
Network tab). Xem lại sau 1 tháng; nếu vẫn chậm thì chuyển sang tìm kiếm phía server
có index."*

---

## 6. Liên quan

- ADR khác: <số>
- Mã nguồn: <đường dẫn chính>
- Ghi chú kiểm chứng: `docs/verification/<file>.md`
