# CHECKLIST — trước khi nói "xong"

In ra, dán cạnh màn hình. Không tick hết thì chưa xong, dù sản phẩm trông ổn.

---

## A. Trước khi bắt đầu (5 phút)

- [ ] Đã đọc `00-RULES.md` và `AGENT.md` của dự án.
- [ ] Đã biết mình đang ở bước nào trong 8 bước.
- [ ] Đã có `docs/brd.md` (không thì quay lại bước 1).
- [ ] Biết rõ: vai trò nào, màn hình nào, hành động chính nào của vòng này.
- [ ] Biết điều kiện xong của vòng này (1–3 gạch đầu dòng).

---

## B. Trong khi làm

- [ ] Chỉ sửa trong phạm vi vòng này (`git status` không có file lạ).
- [ ] File ≤ 500 dòng; quá thì tách.
- [ ] Không thêm thư viện mới nếu chưa hỏi.
- [ ] Không đổi schema/dữ liệu mà chưa có migration mới.
- [ ] Mọi thao tác ghi có audit log.
- [ ] Mọi endpoint mới có `@RequireRoles` + kiểm quan hệ dữ liệu.
- [ ] Mọi chỗ hiển thị lỗi dùng câu nói việc phải làm, không phải mã lỗi trần.

---

## C. Kiểm thử (bắt buộc, không thoả hiệp)

- [ ] Unit test backend xanh — dán số test.
- [ ] Unit test frontend xanh — dán số test.
- [ ] `type-check` + `build` frontend chạy thật, không chỉ dev server.
- [ ] Endpoint mới: curl đủ 200 / 400 / 403 / 404, kèm tài khoản đã dùng.
- [ ] Giao diện: ảnh ở 390 / 768 / 1200 / 1440.
- [ ] Đo: `scrollWidth` không vượt `innerWidth`; không nút < 36px ở vùng cảm ứng.
- [ ] Trạng thái rỗng và trạng thái lỗi đã xem bằng mắt.
- [ ] Vai trò thấp nhất: chỉ thấy đúng phần của mình.
- [ ] Chạy lại bộ test cũ — vẫn xanh.

---

## D. Bằng chứng

- [ ] `docs/verification/<việc>-<ngày>.md` có đủ 3 mục:
      Đã kiểm · Chưa kiểm được · Lỗi phát hiện & đã sửa.
- [ ] Không có câu "em đã kiểm tra" nào thiếu lệnh hoặc thiếu ảnh.
- [ ] `docs/api-contract.md` / `docs/schema.md` đã cập nhật cùng lượt.
- [ ] ADR mới nếu có đổi kiến trúc, dữ liệu, hoặc cách tính số liệu.

---

## E. Trước khi commit

- [ ] `git diff` đã đọc lại toàn bộ, không có `console.log`, không có mã debug.
- [ ] Không có `.env`, khoá, mật khẩu trong diff.
- [ ] Không có file sinh tự động đáng lẽ phải ignore (ảnh chụp, build, node_modules).
- [ ] Commit message theo `type(scope): việc đã làm`, tiếng Anh hoặc tiếng Việt thống nhất.
- [ ] Không có `Co-Authored-By` tự sinh nếu dự án không đặt.

---

## F. Trước khi deploy production

- [ ] Job verify (test + type-check) xanh.
- [ ] Migration mới tương thích ngược (rollback còn dùng được).
- [ ] Đã có backup bản đang chạy, có mốc thời gian.
- [ ] Thay đổi cấu hình môi trường đã nằm trong `.env` trên server, không sửa tay trong mã.
- [ ] Người chịu trách nhiệm biết lần deploy này (nếu có người khác dùng hệ thống).
- [ ] Biết trước 2 lệnh rollback và đã ghi ra đâu đó.

---

## G. Sau khi deploy

- [ ] Trang chủ 200, `/login` 200, API trả 401 khi chưa đăng nhập.
- [ ] Đăng nhập được bằng tài khoản thật; làm 1 hành động chính thành công.
- [ ] `docker logs` không có ERROR mới; server.log không tăng bất thường.
- [ ] Ổ đĩa còn ≥ 20%.
- [ ] Thông báo cho người dùng biết có gì mới (nếu thay đổi hành vi).

---

## H. Bảy câu tự hỏi khi định nói "xong"

1. Nếu người khác bấm thử ngay bây giờ, họ có làm được việc đó không?
2. Con số tôi vừa nói lấy từ đâu — có lệnh nào sinh ra nó không?
3. Vai trò thấp nhất có làm được điều đáng lẽ họ không được làm không?
4. Dữ liệu rỗng thì màn hình nói gì?
5. Mất điện giữa lúc đang ghi thì dữ liệu có sai không?
6. Có chỗ nào tôi hạ log/tắt kiểm tra để cho "chạy được" không?
7. Nếu phải quay lại bản trước trong 2 phút, tôi làm được không?

Không trả lời trôi chảy cả 7 câu = chưa xong.

---

## I. Bảng lỗi hay lặp (tra nhanh)

| Triệu chứng | Xem mục |
|---|---|
| Trang trắng, tab mạng nhấp nháy | vòng lặp điều hướng — `05-FRONTEND.md` §9 |
| Không vuốt tới cuối trang | bẫy cuộn — `05-FRONTEND.md` §6 |
| Menu/hộp chọn bị cắt | portal — `05-FRONTEND.md` §5 |
| Bảng tràn ngang ở 768px | bảng → thẻ — `05-FRONTEND.md` §3 |
| Nút nhỏ không bấm được | ô nhập/nút — `05-FRONTEND.md` §7 |
| Hiện câu lỗi tiếng Anh | dịch theo mã — `05-FRONTEND.md` §8 |
| Danh sách chậm khi dữ liệu lớn | N+1, tải hết — `03-DATA.md` §5 |
| 403 khi gọi API | quyền 3 lớp — `04-BACKEND.md` §2 |
| Số liệu lệch giữa hai màn | hai nơi cùng tính — `08-OPERATIONS.md` §3.4 |
| Log phình hàng trăm MB | chính sách log — `08-OPERATIONS.md` §1 |
| Deploy xong vẫn thấy bản cũ | cache bundle — `08-OPERATIONS.md` §3.6 |
| Upload > 1 MB lỗi 413 | nginx — `07-DEPLOY.md` §3 |
| F5 ở đường dẫn con ra 404 | try_files — `07-DEPLOY.md` §3 |
| Không rollback được | backup trước deploy — `07-DEPLOY.md` §4 |
