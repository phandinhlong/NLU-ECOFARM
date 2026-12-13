# 01 — KHẢO SÁT & CHỐT PHẠM VI

Mục tiêu: biết chính xác phải làm gì trước khi viết dòng mã đầu tiên.
Đầu ra: `docs/brd.md` + danh sách actor/quyền + danh sách màn hình + tiêu chí nghiệm thu.

Thời gian chuẩn: 1–3 giờ cho một hệ thống nhỏ. Làm tắt bước này thì phần lớn thời gian
sau đó dùng để sửa lại những thứ chưa ai yêu cầu.

---

## 1. Bộ câu hỏi bắt buộc (hỏi theo nhóm, không hỏi lan man)

### 1.1 Bài toán
1. Ai là người dùng? Họ đang làm việc đó bằng cách nào (Excel, giấy, phần mềm cũ)?
2. Việc gì đang đau nhất? Cụ thể: mất bao nhiêu thời gian, sai bao nhiêu phần trăm?
3. Nếu hệ thống chỉ làm được **một** việc, đó là việc nào?

### 1.2 Phạm vi
4. Ba việc **phải có** trong phiên bản đầu?
5. Ba việc **cố tình không làm** (quan trọng ngang câu 4 — ghi vào tài liệu)?
6. Có bao nhiêu người dùng, bao nhiêu bản ghi/năm? (quyết định phân trang, index, cache)
7. Có cần chạy ngoại tuyến, hay dùng điện thoại là chính?

### 1.3 Dữ liệu
8. Dữ liệu đang có ở đâu, bao nhiêu bản ghi, có phải nhập lại từ file cũ?
9. Có dữ liệu nào **không được xoá** vì lý do pháp lý/đối soát?
10. Một bản ghi quan trọng nhất gồm những trường nào? Trường nào bắt buộc?

### 1.4 Quyền và trách nhiệm
11. Có những vai trò nào? Mỗi vai trò **được làm** và **bị cấm** làm gì?
12. Ai được xoá? Ai được duyệt? Ai chỉ được xem?
13. Có thao tác nào cần hai người (làm và duyệt) không?

### 1.5 Vận hành
14. Chạy ở đâu: máy của công ty, VPS, cloud? Có tên miền chưa?
15. Ai là người bấm deploy? Có cần duyệt trước khi lên production không?
16. Sao lưu thế nào, giữ bao lâu, ai chịu trách nhiệm khôi phục?

### 1.6 Ràng buộc
17. Công nghệ bắt buộc (trường yêu cầu, công ty đã dùng) hay tự chọn?
18. Có yêu cầu ngôn ngữ, múi giờ, tiền tệ, định dạng số khác nhau giữa các vùng?
19. Có tiêu chuẩn bảo mật phải theo (dữ liệu cá nhân, thanh toán, y tế)?

Nếu người đặt hàng trả lời "tùy em": chọn phương án đơn giản nhất, **ghi rõ đã chọn gì**
và đưa vào mục "giả định" của BRD để họ phủ nhận nếu sai.

---

## 2. Đầu ra: `docs/brd.md`

Dùng mẫu `10-TEMPLATES/brd.md`. Tối thiểu phải có:

| Mục | Nội dung |
|---|---|
| Bối cảnh | 5 câu: ai, đang làm gì, đau ở đâu, muốn gì, đo bằng gì |
| Actor & quyền | Bảng: vai trò × hành động chính × màn hình được vào |
| Danh sách chức năng | Bảng: mã CN, tên, actor, mức ưu tiên (bắt buộc/nên có/để sau) |
| Luồng chính | Mỗi luồng 5–9 bước, viết như kể chuyện, không dùng thuật ngữ kỹ thuật |
| Quy tắc nghiệp vụ | Đánh số BR-01, BR-02… (ví dụ: "BR-03: không thu hoạch khi chưa kiểm định đạt") |
| Dữ liệu mẫu | 5–10 bản ghi thật (đã ẩn thông tin nhạy cảm) |
| Không làm | Danh sách rõ ràng |
| Giả định | Những chỗ AI tự quyết, để người đặt hàng phủ nhận |
| Tiêu chí nghiệm thu | Viết dạng "khi… thì…", kiểm được bằng mắt hoặc bằng lệnh |

---

## 3. Từ BRD ra danh sách màn hình

Mỗi actor × mỗi việc chính = một màn hình. Ghi thành bảng:

| Màn hình | Actor | Hành động chính | Dữ liệu cần | Trạng thái rỗng |
|---|---|---|---|---|
| Danh sách lô | Kỹ thuật | tìm, lọc, mở chi tiết | mã lô, giống, nhà màng, trạng thái | "Chưa có lô nào. Tạo lô đầu tiên" |
| Chi tiết lô | Kỹ thuật | ghi nhật ký, phân công | nhật ký, công nhân, chứng nhận | "Lô chưa có nhật ký" |

Cột **"Trạng thái rỗng"** hay bị bỏ. Không có nó thì màn hình trắng khi chưa có dữ liệu
và người dùng tưởng hệ thống hỏng.

---

## 4. Chốt quyền thành bảng thật

Đừng để quyền nằm rải rác trong đầu. Ghi một bảng duy nhất, dùng lại cho cả backend
(`@RequireRoles`) và frontend (menu, route guard):

| Hành động | ADMIN | Kỹ thuật | Nông dân | Kiểm định | Đóng gói | Khách |
|---|---|---|---|---|---|---|
| Xem danh sách lô | ✓ | ✓ | chỉ lô được giao | ✓ | ✓ | – |
| Tạo/sửa lô | ✓ | ✓ | – | – | – | – |
| Ghi nhật ký | – | – | ✓ | – | – | – |
| Duyệt nhật ký | ✓ | ✓ | – | – | – | – |
| Kiểm định chất lượng | – | ✓ | – | ✓ | – | – |
| In tem QR | – | ✓ | – | – | ✓ | – |
| Xem trang tra cứu | công khai | công khai | công khai | công khai | công khai | ✓ |

Quy tắc: **quyền là sự thật ở backend**. Frontend chỉ ẩn nút cho gọn mắt; API vẫn phải chặn.

---

## 5. Tiêu chí nghiệm thu viết được máy kiểm

Sai: "Trang chạy nhanh, giao diện đẹp."
Đúng:
- "Mở 390px không có thanh cuộn ngang, mọi nút bấm được cao ≥ 40px."
- "Danh sách 500 bản ghi: cuộn mượt, mỗi trang 20 dòng, đổi trang dưới 1 giây."
- "Người dùng không có quyền gọi API xoá → nhận 403 và giao diện không hiện nút xoá."
- "Sai mật khẩu 5 lần → khoá 15 phút, thông báo nói rõ còn bao lâu."

---

## 6. Cổng kiểm soát bước 1

- [ ] `docs/brd.md` có đủ 10 mục ở phần 2.
- [ ] Bảng actor × quyền đã được người đặt hàng xem.
- [ ] Danh sách "không làm" có ít nhất 3 dòng.
- [ ] Có 5–10 dữ liệu mẫu thật.
- [ ] Mỗi tiêu chí nghiệm thu kiểm được bằng mắt hoặc bằng lệnh.

Chưa qua cổng này mà đã viết mã = làm lại.

---

## 7. Lỗi đã trả giá

- **Bỏ qua "không làm"** → phạm vi phình, trễ hạn, không ai nhớ vì sao.
- **Không hỏi khối lượng dữ liệu** → viết danh sách tải hết, đến lúc có 10.000 dòng thì treo.
- **Không chốt quyền thành bảng** → mỗi màn hình chặn một kiểu, có chỗ hở.
- **Nghiệm thu bằng cảm nhận** → tranh cãi "đẹp chưa" thay vì "đúng chưa".
- **Không ghi giả định** → hiểu sai một câu, làm lại cả module.
