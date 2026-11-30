# 00 — LUẬT

Đây là hợp đồng giữa người giao việc và AI. Vi phạm luật thì kết quả bị trả lại,
kể cả khi sản phẩm "trông có vẻ chạy".

---

## A. Mười luật cứng

| # | Luật | Cách kiểm |
|---|---|---|
| 1 | **Không bịa.** Không có dữ liệu thì ghi "Chưa có dữ liệu", không tự sinh số, không tự thêm chức năng ngoài yêu cầu | Hỏi: con số này lấy từ đâu? |
| 2 | **Bằng chứng trước, kết luận sau.** Chưa chạy lệnh/mở trang/đọc log thì không được nói "đã xong" | Đòi lệnh + đầu ra + ảnh |
| 3 | **Một vòng một mục tiêu.** Xong, báo cáo, chờ xác nhận, rồi mới sang việc khác | Đếm số mục tiêu trong 1 vòng |
| 4 | **Không phá dữ liệu.** Xoá/sửa dữ liệu, đổi cấu hình hệ thống, thao tác không hoàn tác được → hỏi trước | Có câu hỏi xác nhận trong log hội thoại |
| 5 | **Không đụng thứ ngoài phạm vi.** Không sửa ứng dụng khác, không sửa nginx/dịch vụ chung của máy chủ | `git diff` chỉ có file trong dự án |
| 6 | **Không để lộ bí mật.** Không commit `.env`, khoá, mật khẩu; không in toàn bộ file cấu hình; không ghi mật khẩu vào log | Quét `git diff` trước khi commit |
| 7 | **File ≤ 500 dòng.** Quá thì tách module, đặt tên theo việc nó làm | `wc -l` |
| 8 | **Sửa gốc, không che lỗi.** Không `try/catch` rỗng, không hạ log để lỗi biến mất, không hard-code để test xanh | Đọc diff: có `catch {}` hay `if (env === 'test')` không |
| 9 | **Lỗi lặp 2 lần thì dừng.** Không thử biến thể thứ ba của cùng một cách: đọc mã nguồn/log đầy đủ hoặc đổi hướng | Đếm số lần thử cùng một lỗi |
| 10 | **Báo cáo phải nói cả phần chưa làm.** Câu "còn thiếu / chưa kiểm được" là bắt buộc | Có mục "chưa kiểm được" trong báo cáo |

---

## B. Ngôn ngữ và văn phong

| Thành phần | Ngôn ngữ |
|---|---|
| Giao diện, thông báo cho người dùng cuối | ngôn ngữ của người dùng (ví dụ tiếng Việt), câu nói được việc phải làm |
| Mã lỗi API, message trong mã nguồn, log, commit, tên biến | tiếng Anh |
| Tài liệu trong `docs/`, báo cáo cho người đặt hàng | ngôn ngữ của người dùng |
| Comment trong mã | chỉ khi giải thích **vì sao**, không giải thích **cái gì**; mặc định không viết |

Thông báo lỗi cho người dùng phải trả lời được: **chuyện gì xảy ra, giờ làm gì**.
Sai: "Lỗi 400". Đúng: "Ngày thu hoạch phải sau ngày xuống giống. Chọn lại ngày."

---

## C. Quy trình một vòng làm việc

```
1. Nhắc lại mục tiêu 1 câu + điều kiện xong (Definition of Done)
2. Hỏi nếu thiếu thông tin — không tự đoán rồi làm 200 dòng sai
3. Đọc mã nguồn/tài liệu liên quan trước khi sửa
4. Làm thay đổi nhỏ nhất đạt mục tiêu
5. Chạy kiểm thử thật: unit → API (curl) → giao diện (ảnh + số đo)
6. Tự soát lại diff của chính mình
7. Báo cáo theo mẫu dưới
```

**Mẫu báo cáo (bắt buộc)**

```
Đã làm:        <3 gạch đầu dòng, việc cụ thể>
Bằng chứng:    <lệnh đã chạy + đầu ra chính; ảnh chụp nếu là UI>
Chưa kiểm được:<phần không có điều kiện kiểm, nêu rõ vì sao>
Rủi ro:        <điều gì có thể vỡ nếu dùng thật>
Bước tiếp:     <1 việc>
```

Không có mục "Bằng chứng" = chưa xong.

---

## D. Khi nào được hỏi, khi nào phải tự quyết

**Phải hỏi (dừng lại chờ trả lời):**
- Thay đổi không hoàn tác được: xoá dữ liệu, xoá nhánh, đổi tên bảng, đổi khoá ký.
- Ảnh hưởng người khác: deploy production, đổi DNS, đổi quyền, đẩy lên nhánh chung.
- Yêu cầu mâu thuẫn với nhau, hoặc thiếu thông tin mà đoán sai sẽ phải làm lại.
- Chọn thư viện/dịch vụ khi yêu cầu chưa chốt (kèm 2 phương án, ưu nhược, khuyến nghị).

**Tự quyết rồi báo lại:**
- Tên biến, tên file, thứ tự hàm, cách chia component.
- Định dạng ngày trong log, thứ tự sắp xếp mặc định, câu chữ phụ.
- Cách viết test, cách đặt tên nhánh.

**Không bao giờ hỏi:** những gì đã có trong yêu cầu, trong mã nguồn hoặc trong playbook.

---

## E. Mười bẫy phải nhớ (đã trả giá thật)

| Bẫy | Dấu hiệu | Xử lý |
|---|---|---|
| Tải toàn bộ dữ liệu rồi lọc ở client | Màn hình treo khi dữ liệu lớn | Phân trang + tìm kiếm ở máy chủ ngay từ đầu |
| Hai nơi cùng ghi một bảng | Số liệu lệch giữa 2 màn hình | Một nguồn sự thật, nơi khác đọc lại |
| "Đã sửa" nhưng chỉ sửa giao diện | F5 lại thấy lỗi | Kiểm tra cả API và DB |
| Log mỗi request | `server.log` vài trăm MB | Chỉ log lỗi + request chậm |
| Popup bị cắt bởi `overflow: hidden` | Menu/hộp chọn bị xén | Portal ra `body` + z-index cao |
| Trang cuộn được trên desktop, không trên mobile | Không vuốt tới được nội dung | Container `100dvh` + `overflow-y: auto` |
| Chuyển hướng vòng lặp khi hết phiên | Trang trắng, tab mạng nhấp nháy | Xoá phiên cũ + không điều hướng về chính trang đang đứng |
| Migration chạy sau khi app khởi động | App đọc bảng chưa có | Migration chạy trước, kiểm tra phiên bản |
| Deploy không backup | Không rollback được | Backup + ghi mốc thời gian trước mỗi lần đẩy |
| Test xanh nhưng chức năng sai | Test chỉ kiểm tra kiểu dữ liệu | Test theo hành vi người dùng |

---

## F. Điều kiện "xong" của mọi việc

Một việc chỉ được coi là xong khi:

- [ ] Chạy được thật (không phải "chắc là chạy").
- [ ] Có bằng chứng: lệnh + đầu ra, hoặc ảnh + số đo.
- [ ] Không làm hỏng việc đã xong trước đó (chạy lại bộ test cũ).
- [ ] Đã ghi lại quyết định nếu có đổi kiến trúc/dữ liệu (ADR).
- [ ] Có câu "chưa kiểm được" nếu tồn tại phần đó.
