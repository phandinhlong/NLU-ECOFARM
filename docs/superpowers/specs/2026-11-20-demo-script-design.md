# Thiết kế kịch bản demo EcoFarm

- **Ngày:** 2026-11-20
- **Mục đích:** Kịch bản demo sản phẩm cho người dùng cuối, không phải demo kỹ thuật.
- **Đối tượng:** Người quản lý/người dùng hệ thống và người tiêu dùng quét QR.
- **Thời lượng dự kiến:** 25–30 phút, demo live.
- **Hướng đã chọn:** A — “Hành trình một trái dưa”.

## 1. Mục tiêu

Sau buổi demo, người xem phải kể lại được 3 điều bằng ngôn ngữ của họ:

1. Hệ thống là **một nơi để quản lý toàn bộ vụ dưa**: nhà màng, giống, chứng nhận, lô, nhật ký, kiểm định, đóng gói.
2. Mỗi trái dưa có **một tem QR** dẫn đến hồ sơ công khai của cả lô.
3. Hồ sơ đó **không thể bị sửa lén** vì đã được “niêm phong” trên sổ cái điện tử.

## 2. Không nằm trong phạm vi

- Không demo code, API, database, kiến trúc.
- Không đọc các chuỗi hash, Merkle root, số block, txHash trước khán giả.
- Không dùng các từ: API, backend, frontend, JWT, RBAC, outbox, Merkle, hash, smart contract, enum.
- Không demo các phần chưa có màn hình: xuất kho, xác nhận nhận hàng, audit log, đối soát.
- Không hứa tính năng đính kèm ảnh (nút hiện đang tắt với nhãn “sắp có”).

## 3. Nguyên tắc ngôn ngữ

Mỗi màn hình được gọi bằng **việc nó làm**, không gọi bằng tên kỹ thuật:

| Tên trên màn hình | Cách gọi khi demo |
|---|---|
| Tổng quan hệ thống | “Bảng điều khiển chung” |
| Nhà màng | “Nơi trồng” |
| Giống dưa | “Loại dưa đang trồng” |
| Chứng nhận VietGAP | “Giấy chứng nhận còn hiệu lực” |
| Quản lý lô dưa | “Danh sách các vụ dưa” |
| Chi tiết lô | “Hồ sơ của một vụ” |
| Ghi nhật ký canh tác | “Sổ tay ghi việc ngoài đồng” |
| Duyệt nhật ký | “Người phụ trách kiểm tra lại” |
| Kiểm định & Thu hoạch | “Đo độ ngọt, cân nặng và xác nhận hái” |
| Kích hoạt lô & In tem | “Chốt hồ sơ và làm tem” |
| Melon Origin Pass | “Thẻ nguồn gốc trái dưa” |
| Xác thực dữ liệu Blockchain | “Dấu niêm phong điện tử” |

Phép so sánh xuyên suốt:

- **Lô dưa** = một “lớp học” gồm nhiều trái dưa cùng trồng một đợt.
- **Nhật ký canh tác** = “sổ đầu bài” của lớp.
- **Duyệt nhật ký** = người phụ trách ký xác nhận.
- **Tem QR** = “căn cước” của trái dưa.
- **Sổ cái điện tử** = cuốn sổ được niêm phong; sửa một dòng là dấu niêm phong lộ ngay.

## 4. Dàn ý 8 cảnh

| Cảnh | Thời lượng | Màn hình | Việc diễn ra | Thông điệp cho người xem |
|---|---|---|---|---|
| 0. Mở đầu | 2' | Tem QR thật + điện thoại | Đưa tem, hỏi “trái dưa này từ đâu?”, quét thử |“Người mua chỉ cần quét là biết.” |
| 1. Bảng điều khiển | 3' | Tổng quan | Xem số nhà màng, giống, chứng nhận, cảnh báo sắp hết hạn | “Quản lý nhìn được toàn cảnh trong một trang.” |
| 2. Hồ sơ nguồn gốc | 3' | Nhà màng → Giống → Chứng nhận | Mở một nhà màng, một giống, một chứng nhận | “Thông tin trên tem được lấy từ đây.” |
| 3. Lập lô & giao việc | 4' | Danh sách lô → Chi tiết lô | Mở lô đang canh tác, thêm công nhân, giao việc | “Một vụ dưa được lập hồ sơ và giao người phụ trách.” |
| 4. Ghi nhật ký | 5' | Lô của tôi → Ghi nhật ký | Đăng nhập nông dân, ghi một việc đơn giản (tưới nước/bón phân) | “Ngoài đồng chỉ cần chọn việc và bấm lưu.” |
| 5. Duyệt nhật ký | 3' | Duyệt nhật ký | Kỹ sư mở việc vừa ghi, xem và duyệt | “Ai ghi cũng có người chịu trách nhiệm kiểm tra.” |
| 6. Kiểm định & Thu hoạch | 4' | Kiểm định & Thu hoạch | Ghi Brix, cân nặng; xác nhận đạt; xác nhận thu hoạch | “Chỉ lô đạt chuẩn mới đi tiếp.” |
| 7. Chốt hồ sơ & In tem | 4' | Kích hoạt lô & In tem | Xem 5 tiêu chí, kích hoạt, xem tem QR | “Đủ điều kiện mới được làm tem.” |
| 8. Người mua quét tem | 5' | Thẻ nguồn gốc trên điện thoại | Quét tem, xem hành trình, Brix, chứng nhận, dấu niêm phong | “Tem không thể nói dối.” |
| 9. Kết thúc | 2' | Slide tóm tắt | 3 giá trị + Q&A | “Một nền tảng cho cả người bán và người mua.” |

Tổng: khoảng 35 phút nếu nói kỹ; bản demo chuẩn sẽ siết còn 27–30 phút.

## 5. Dữ liệu và tài khoản dùng trong demo

- **Lô đang canh tác:** `BCH-DEMO-GROW-001` — dùng cho cảnh giao việc, ghi nhật ký, duyệt.
- **Lô đã hoàn tất:** `BCH-DEMO-PUB-001` — dùng cho cảnh tem QR và trang người tiêu dùng.
- **Tài khoản chính:** `systemadmin@gmail.com` (đủ quyền quản trị/kỹ sư/QC/đóng gói).
- **Tài khoản nông dân:** `farmer@ecofarm.com` — mở sẵn ở cửa sổ riêng để không phải đăng xuất giữa buổi.
- **Tem QR:** in sẵn hoặc hiển thị ảnh QR trỏ tới `/t/QR-DEMO-PUB-001`.

## 6. Chuẩn bị trước buổi demo

- Backend, frontend, PostgreSQL chạy ổn định; đăng nhập sẵn 2 cửa sổ (quản trị + nông dân).
- Điện thoại kết nối cùng mạng, mở sẵn camera; có ảnh QR dự phòng trong điện thoại.
- Kiểm tra trước 3 việc: mở được trang tra cứu của `QR-DEMO-PUB-001`; ghi thử một nhật ký trên lô GROW; trang kích hoạt mở được tem của lô PUB.
- Nếu phần “dấu niêm phong” trả về trạng thái chưa sẵn sàng: **không mở mục đó**, chỉ nói “phần này dành cho đơn vị kiểm toán, hôm nay mình tập trung vào hồ sơ người mua nhìn thấy”. Tuyệt đối không nói “lỗi”.
- Có sẵn ảnh chụp màn hình trang kết quả QR để dự phòng nếu mạng yếu.

## 7. Kịch bản chi tiết sẽ gồm

1. Lời thoại mở đầu và chuyển cảnh cho từng cảnh.
2. Đường đi thao tác cụ thể: bấm vào đâu, nhập gì, chờ gì.
3. “Điều khán giả nên nhìn thấy” ở mỗi cảnh.
4. Câu hỏi tương tác để giữ người xem.
5. Phương án dự phòng khi mạng/chuông báo/QR gặp sự cố.
6. Bộ câu hỏi thường gặp và câu trả lời ngắn, không kỹ thuật.
7. Bảng từ điển “nói sao cho dễ hiểu” và danh sách từ cấm.

## 8. Tiêu chí thành công

- Người xem không hỏi “cái này là gì?” quá 2 lần.
- Ít nhất 1 người trong khán giả quét thử tem bằng điện thoại của họ.
- Kết thúc, người xem nhắc lại được “một nơi quản lý — một tem QR — một sổ cái không sửa được”.
