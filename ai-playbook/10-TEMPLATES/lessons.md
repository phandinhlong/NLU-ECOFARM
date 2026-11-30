# AGENT-LESSONS.md — lỗi đã trả giá của dự án <TÊN>

> Mẫu: copy thành `AGENT-LESSONS.md` ở gốc dự án. Chỉ **ghi thêm**, không sửa dòng cũ.
> Mỗi lần gặp lỗi mất > 30 phút, thêm một dòng vào L1. Cuối dự án, đọc lại bảng này.

---

## L1 — Bảng lỗi đã từng gặp

| Triệu chứng | Nguyên nhân thật | Cách sửa | Nơi áp dụng |
|---|---|---|---|
| Trắng trang, tab mạng nhấp nháy | vòng lặp điều hướng khi hết phiên | xoá phiên cũ trước khi điều hướng; không điều hướng về trang đang đứng | guard router |
| Không vuốt tới được cuối trang | container cao `100vh` + nội dung dài hơn | `height: 100dvh; overflow-y: auto` | layout |
| Menu/hộp chọn bị cắt | `overflow: hidden` của khung cha | render qua portal ra `body`, z-index riêng | component chọn |
| Mã dài bị bẻ đôi giữa từ | `overflow-wrap: anywhere` | `nowrap` + `ellipsis` + `title` | bảng/thẻ |
| Bảng tràn ngang ở tablet | 6 cột ở 768px | chuyển sang thẻ dưới 1200px | danh sách |
| Nút không bấm được trên điện thoại | vùng bấm < 36px, ô nhập < 16px | min 40px (cảm ứng), ô nhập ≥ 16px | form |
| Người dùng thấy câu lỗi tiếng Anh | hiển thị thẳng `message` của API | dịch theo mã lỗi ở client | xử lý lỗi |
| Danh sách chậm khi dữ liệu lớn | tải hết rồi lọc ở client | phân trang + tìm kiếm ở server | API danh sách |
| Số liệu lệch giữa 2 màn hình | hai nơi cùng tính một chỉ số | tính một nơi, nơi khác đọc lại (ADR) | báo cáo |
| Log phình hàng trăm MB | log mỗi request + DEBUG thư viện | chỉ log 4xx/5xx + request chậm; mức INFO | logging |
| Deploy xong vẫn thấy bản cũ | cache bundle/index.html | đổi tên file có hash, không cache HTML | nginx/CDN |
| F5 ở đường dẫn con ra 404 | thiếu `try_files` cho SPA | `try_files $uri $uri/ /index.html` | nginx |
| Upload > 1 MB lỗi 413 | thiếu `client_max_body_size` | đặt 20m | nginx |
| Không rollback được | deploy không sao lưu bản cũ | sao lưu có mốc thời gian trước mỗi lần đẩy | CI/script |
| (thêm dòng mới ở đây) | | | |

---

## L2 — Dặn dò người làm dự án

### Giao việc cho AI
- Mỗi vòng một mục tiêu; nêu **vai trò · màn hình · hành động chính**.
- Đưa ảnh chụp + mô tả hiện tượng, đừng đưa kết luận ("chỗ này lỗi CSS").
- Yêu cầu bằng chứng: lệnh đã chạy, ảnh, số đo. Không nhận câu "đã kiểm tra".
- Khi AI lặp lỗi lần thứ hai: bắt đọc mã nguồn/log đầy đủ, không thử biến thể thứ ba.

### Dữ liệu và môi trường
- Luôn có dữ liệu mẫu để AI tự kiểm chứng; không có dữ liệu thì AI sẽ bịa.
- Dữ liệu test phải dọn được; viết script có `--dry-run` trước khi xoá.
- Không cho AI chạy test phá dữ liệu trên môi trường có người dùng thật.

### Bảo mật và deploy
- Khoá, mật khẩu chỉ trong biến môi trường/secret, không trong mã, không trong hội thoại.
- Mọi lần đẩy lên production phải có sao lưu + đường rollback đã biết trước.
- Kiểm 401 ở API là dấu hiệu tốt: chứng minh API sống và đang chặn người lạ.

### Chuẩn bị 15 phút trước dự án mới
1. Tạo repo, `.gitignore`, `.env.example`.
2. Copy `ai-playbook/` vào `docs/`, chạy `bash docs/ai-playbook/init-project.sh`.
3. Điền `AGENT.md` (tên dự án, cổng, tài khoản mẫu, lệnh build).
4. Viết `docs/brd.md` phiên bản 0.1 — kể cả khi còn `?`.
5. Chốt 3 việc bắt buộc và 3 việc **không làm**.
