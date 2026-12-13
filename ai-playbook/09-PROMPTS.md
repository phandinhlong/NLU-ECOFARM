# 09 — MẪU PROMPT

Copy nguyên khối, chỉ thay phần `<...>`. Mỗi prompt nên giao **một** việc.
Prompt tốt có 4 phần: bối cảnh · việc cần làm · ràng buộc · cách báo xong.

---

## 0. Prompt mở đầu một dự án mới

```
Bạn là kỹ sư phần mềm làm việc trong repo này.

Trước khi làm bất cứ gì, đọc theo thứ tự:
docs/ai-playbook/README.md
docs/ai-playbook/00-RULES.md
AGENT.md (nếu có)

Sau đó trả lời đúng 3 dòng:
1. Bạn đang ở bước nào trong quy trình.
2. Bước tiếp theo cần làm là gì.
3. Bạn cần tôi cung cấp thông tin gì để làm bước đó.

Không viết mã ở lượt này.
```

---

## 1. Prompt khảo sát (bước 1)

```
Bối cảnh: <hệ thống cho ai, đang làm bằng gì>.
Việc cần làm: hỏi tôi để chốt phạm vi phiên bản đầu, theo docs/ai-playbook/01-DISCOVERY.md.

Ràng buộc:
- Hỏi theo nhóm, mỗi lượt tối đa 6 câu, ưu tiên câu trả lời làm thay đổi thiết kế.
- Không hỏi những gì tôi đã nói.
- Chỗ nào tôi trả lời "tùy bạn", hãy chọn phương án đơn giản nhất và ghi vào mục "giả định".

Báo xong khi: tạo được docs/brd.md theo 10-TEMPLATES/brd.md, kèm bảng actor × quyền,
danh sách màn hình, và danh sách "không làm" (≥3 dòng). Dán lại mục "giả định" cho tôi xem.
```

---

## 2. Prompt kiến trúc (bước 2)

```
Đầu vào: docs/brd.md.
Việc cần làm: đề xuất kiến trúc và tạo bộ khung chạy được cho <hệ thống>.

Ràng buộc:
- Ràng buộc công nghệ: <bắt buộc dùng gì / được tự chọn>.
- Trình bày 2 phương án kèm ưu/nhược và khuyến nghị; chờ tôi chọn rồi mới làm.
- Sau khi chọn: tạo docs/adr/0001-kien-truc.md, cây thư mục hai đầu,
  endpoint GET /health, trang "hello", .env.example đầy đủ.
- App phải dừng ngay khi thiếu biến môi trường bắt buộc.

Báo xong khi: cả hai đầu chạy được bằng lệnh tôi copy-paste được, và bạn dán lệnh + đầu ra.
```

---

## 3. Prompt dữ liệu (bước 3)

```
Đầu vào: docs/brd.md, docs/adr/0001-kien-truc.md.
Việc cần làm: thiết kế schema cho <danh sách miền nghiệp vụ>.

Ràng buộc:
- Theo docs/ai-playbook/03-DATA.md: cột chuẩn, quy ước tên, khoá ngoại rõ ON DELETE,
  số tiền/khối lượng dùng NUMERIC, ngày giờ TIMESTAMPTZ, bảng cấm xoá cứng phải ghi rõ.
- Viết docs/schema.md (sơ đồ + mô tả từng bảng) TRƯỚC khi viết migration.
- Migration đánh số, chạy được từ DB trống, không sửa file đã chạy.
- Seed idempotent, chạy 2 lần không nhân đôi.

Báo xong khi: dán lệnh dựng DB từ 0 + đầu ra; dán EXPLAIN ANALYZE của truy vấn danh sách chính.
```

---

## 4. Prompt một API (bước 4)

```
Việc cần làm: làm endpoint <VERB /api/v1/...>.

Đầu vào: <mô tả nghiệp vụ 2–3 câu>, docs/brd.md mục quy tắc <BR-xx>, docs/schema.md.
Ràng buộc:
- Theo docs/ai-playbook/04-BACKEND.md: Resource → Facade → Service → Repository,
  @RequireRoles rõ ràng, DTO vào/ra riêng, vỏ response thống nhất, mã lỗi số + tiếng Anh,
  audit log cho thao tác ghi, phân trang cho danh sách.
- Kiểm cả quyền theo vai trò VÀ quan hệ dữ liệu (được phân công hay không).
- Cập nhật docs/api-contract.md cùng lúc, không để sau.

Báo xong khi: chạy curl đủ 4 nhánh 200/400/403/404 và dán đầu ra; nêu rõ bạn đã thử
bằng tài khoản nào; chạy lại toàn bộ test cũ.
```

---

## 5. Prompt một màn hình (bước 5)

```
Việc cần làm: màn hình <tên> cho vai trò <vai trò>, dùng API <danh sách endpoint>.

Ràng buộc:
- Theo docs/ai-playbook/05-FRONTEND.md: dùng token, không viết mã màu trực tiếp.
- Ưu tiên 390px: nội dung chính trong màn đầu, không tràn ngang, nút ≥ 40px,
  ô nhập ≥ 16px, bộ lọc thu gọn sau nút "Bộ lọc" khi pointer: coarse.
- ≥1200px dùng bảng; dưới ngưỡng đó dùng thẻ, mỗi thẻ một hành động chính.
- Đủ 6 trạng thái: đang tải (skeleton) · rỗng (có câu hướng dẫn) · lỗi (có nút thử lại)
  · có dữ liệu · không có quyền (ẩn hành động) · dữ liệu dài (cắt + title).
- Câu lỗi dịch theo mã lỗi sang tiếng Việt, không hiển thị câu tiếng Anh của backend.

Báo xong khi: chụp ảnh 390 và 1440, đo scrollWidth và số nút < 36px, dán bảng số đo
vào docs/verification/<tên>.md.
```

---

## 6. Prompt kiểm thử & biên bản (bước 6)

```
Việc cần làm: kiểm chứng thật <phạm vi> và viết biên bản.

Ràng buộc:
- Không dùng câu "đã kiểm tra" mà không có lệnh/ảnh kèm theo.
- Bắt buộc có đúng 3 mục: Đã kiểm (bảng nội dung · cách kiểm · kết quả) ·
  Chưa kiểm được (nêu lý do) · Lỗi phát hiện & đã sửa.
- Mỗi endpoint mới: curl đủ 200/400/403/404, kèm tài khoản đã dùng.
- Mỗi màn hình mới: ảnh ở ≥3 breakpoint + số đo tràn ngang, vùng bấm.

Báo xong khi: docs/verification/<tên>-<ngày>.md tồn tại, và bạn dán 5 dòng tóm tắt
kết quả vào câu trả lời.
```

---

## 7. Prompt deploy (bước 7)

```
Việc cần làm: đưa <hệ thống> lên <máy chủ/tên miền> và chuẩn hoá đường deploy.

Ràng buộc:
- Thứ tự bắt buộc: sao lưu → migration → đẩy bản mới → khởi động lại → kiểm tra sức khoẻ.
- Không gõ tay trên server: mọi bước nằm trong script hoặc CI.
- Docker: cổng chỉ mở trên 127.0.0.1, log có max-size, dữ liệu người dùng là volume ra ngoài.
- nginx: try_files cho SPA, client_max_body_size, X-Forwarded-*, cache cho asset.
- Viết .github/workflows/deploy.yml: verify → build → deploy, có backup và kiểm tra 200/401.
- Trước khi làm gì trên server thật, hỏi tôi xác nhận.

Báo xong khi: dán đầu ra kiểm tra (trang chủ 200, API 401, ổ đĩa, số lỗi trong log)
và nêu rõ bạn đã thử rollback hay chưa.
```

---

## 8. Prompt sửa lỗi từ ảnh chụp / mô tả ngắn

```
Ảnh chụp: <đường dẫn>. Màn hình: <tên>. Vai trò: <vai trò>.
Người dùng nói: "<nguyên văn lời phàn nàn>".

Việc cần làm:
1. Nêu giả thuyết nguyên nhân (tối đa 3), mỗi giả thuyết kèm cách kiểm trong 1 phút.
2. Kiểm bằng dữ liệu/đo đạc, không đoán. Dán số đo.
3. Chỉ sửa nguyên nhân đúng; không sửa thêm thứ khác.
4. Chụp lại ảnh sau khi sửa ở cùng breakpoint.

Nếu ảnh không đọc được hoặc thiếu thông tin, nói rõ và hỏi lại thay vì đoán.
```

---

## 9. Prompt dọn dẹp mã nguồn

```
Việc cần làm: dọn <phạm vi: bỏ comment / đổi thông báo lỗi / chuẩn hoá tên>.

Ràng buộc:
- Sao lưu mã nguồn trước khi sửa hàng loạt (tar).
- Không đổi hành vi: sau khi dọn, toàn bộ test phải xanh và build phải chạy.
- Với comment: chỉ xoá comment, không đụng chuỗi có `//` (URL), không đụng text block.
- Viết script dọn (idempotent) vào scripts/, không sửa tay từng file.
- Báo số file đã đổi và số ký tự đã bỏ; dán kết quả build + test.

Báo xong khi: build xanh, test xanh (đếm số test), và `grep` chứng minh đã sạch.
```

---

## 10. Prompt review trước khi bàn giao

```
Việc cần làm: review <phạm vi> như một người phản biện khó tính.

Kiểm theo thứ tự:
1. Quyền: mỗi endpoint có @RequireRoles + kiểm quan hệ dữ liệu chưa?
2. Dữ liệu: có chỗ nào tải hết rồi lọc, N+1, thiếu index, thiếu version?
3. Lỗi: có catch rỗng, log mỗi request, hay trả câu tiếng Anh ra giao diện?
4. Giao diện: tràn ngang, vùng bấm nhỏ, thiếu trạng thái rỗng/lỗi, popup bị cắt?
5. Vận hành: log, backup, CI, rollback đã có chưa?
6. Test: phần nào khẳng định mà không có bằng chứng?

Ra báo cáo: bảng (mức độ · file:dòng · vấn đề · cách sửa), sắp theo mức độ.
Không sửa gì ở lượt này.
```

---

## 11. Prompt khi AI đi sai hướng

```
Dừng lại. Bạn đang làm sai ở chỗ: <mô tả cụ thể>.

Làm lại theo cách này:
- Bỏ phần đã làm dở ở <đường dẫn>.
- Đọc lại docs/ai-playbook/<file>.md mục <số mục>.
- Nêu kế hoạch 5 dòng trước khi sửa, chờ tôi đồng ý.
```

Câu quan trọng nhất khi AI lặp lỗi: **"đọc log/mã nguồn đầy đủ rồi hãy thử lại"** —
thử biến thể thứ ba của cùng một cách chỉ làm mất thời gian.
