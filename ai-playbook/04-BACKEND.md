# 04 — BACKEND / API

Mục tiêu: mỗi API mới làm theo cùng một khuôn, kiểm được bằng curl, không hở quyền.
Đầu ra: API chạy thật + `docs/api-contract.md` cập nhật + biên bản curl.

---

## 1. Khuôn một endpoint

```
Đường dẫn   /api/v1/<danh-từ-số-nhiều>[/{id}][/<hành-động>]
Verb        GET (đọc) | POST (tạo/hành động) | PATCH (sửa một phần) | PUT (thay thế) | DELETE
Quyền       @RequireRoles({...}) — bắt buộc ghi rõ, không để mặc định
Vào         DTO request + validation có thông báo nói việc phải làm
Ra          DTO response (không trả entity thô)
Lỗi         mã số ổn định + câu tiếng Anh; 4xx cho lỗi người dùng, 5xx cho lỗi hệ thống
Audit       mọi thao tác ghi đều ghi vết: ai, làm gì, trên bản ghi nào, lúc nào, dữ liệu cũ/mới
```

Bảng trạng thái dùng đúng nghĩa:

| Mã | Dùng khi |
|---|---|
| 200 / 201 / 204 | đọc thành công / tạo thành công / xoá thành công không nội dung |
| 400 | dữ liệu vào sai (kèm danh sách trường lỗi) |
| 401 | chưa đăng nhập / phiên hết hạn |
| 403 | đã đăng nhập nhưng không có quyền |
| 404 | không có bản ghi |
| 409 | xung đột trạng thái hoặc dữ liệu đã bị người khác sửa |
| 422 | dữ liệu đúng định dạng nhưng vi phạm quy tắc nghiệp vụ |
| 429 | quá nhiều request |
| 500 | lỗi hệ thống — không bao giờ trả chi tiết kỹ thuật ra ngoài |

---

## 2. Kiểm tra quyền: ba lớp, không chồng lấn

1. **Đường dẫn** — `@RequireRoles` trên resource/method. Đây là lớp duy nhất quyết định.
2. **Quan hệ dữ liệu** — "có vai trò FARMER" chưa đủ; còn phải **được phân công** vào lô.
   Kiểm trong facade, ném lỗi nghiệp vụ (409/2011) chứ không phải 403.
3. **Giao diện** — ẩn nút/menu cho gọn mắt. Không tính là bảo mật.

Ba câu hỏi phải trả lời cho mỗi endpoint: *ai gọi được · thấy dữ liệu của ai · làm được
thao tác gì trên dữ liệu đó*.

Quy tắc chốt an toàn bắt buộc khi có quản trị người dùng:

- Không cho tự khoá chính mình, tự bỏ quyền cao nhất của mình.
- Không để hệ thống còn 0 người có quyền quản trị đang hoạt động.
- Mật khẩu: băm mạnh, tối thiểu 8 ký tự, **không bao giờ** ghi vào log hay trả ra API.

---

## 3. Bộ lọc + phân trang: một criteria dùng chung

```java
public class BatchCriteria {
    private String keyword;      // mã lô, tên giống
    private String status;       // lọc theo trạng thái
    private Long greenhouseId;
    private LocalDate from, to;
    private int page = 0;
    private int size = 20;
    private String sort = "id,desc";
}
```

Luật:

- `keyword` tìm trên **các cột người dùng thật sự gõ** (mã, tên), không chỉ một cột.
- Khi thêm bộ lọc trên giao diện, thêm cùng lúc: tham số API, criteria, câu đếm, câu lấy
  dữ liệu, và bộ lọc ở client nếu là lọc nhanh trên dữ liệu đã tải.
- `size` chặn trên (100). Không chặn thì sớm có người gọi `size=100000`.
- Tìm kiếm phải tìm được cả khi người dùng gõ không dấu (nếu là tiếng Việt) hoặc gõ một
  phần chuỗi — nêu rõ hành vi trong `api-contract.md`.

---

## 4. Audit log: ghi cái gì và đừng ghi cái gì

Ghi: `USER_CREATE`, `BATCH_UPDATE`, `EVENT_REVIEW`, `QR_EXTRA_GENERATED`…
Mỗi bản ghi: người thao tác, hành động, đối tượng (bảng + id), thời điểm, IP, dữ liệu
thay đổi dạng JSON (chỉ trường đã đổi, không dán cả bản ghi).

Không ghi: mật khẩu, token, số thẻ, nội dung tệp.

Đọc audit phải tìm được **theo tên người thao tác** (người dùng gõ tên, không gõ id) —
đây là lỗi rất hay gặp: chỉ tìm trong JSON chi tiết nên gõ tên ra 0 kết quả.

---

## 5. Validate: thông báo phải nói việc phải làm

| Sai | Đúng |
|---|---|
| `message = "invalid"` | `"Ngày thu hoạch phải sau ngày xuống giống"` |
| `"field required"` | `"Chọn nhà màng trước khi lưu lô"` |
| `"size must be between 1 and 10"` | `"Số tem thêm phải từ 1 đến 10.000"` |

Mã lỗi và câu lỗi của backend viết **tiếng Anh**; giao diện dịch lại theo **mã**.
Không để giao diện hiển thị nguyên câu tiếng Anh cho người dùng cuối.

---

## 6. Bẫy kỹ thuật đã gặp thật

| Bẫy | Cách xử lý |
|---|---|
| Upload multipart lỗi 415 | Không tự đặt `Content-Type`, để client sinh boundary |
| Thay cả collection quan hệ | Sửa trên list đang được quản lý (`clear()` rồi `addAll()`), không gán list mới |
| Lombok + boolean | Getter là `isActive()`, không phải `getIsActive()` |
| Entity detached khi lưu | Lấy lại entity trong transaction rồi mới sửa |
| Lazy loading ngoài transaction | Nạp kèm bằng `join fetch` ở câu truy vấn |
| Lỗi 500 không có log | Bọc `ExceptionMapper` ghi log kèm `requestId` và đường dẫn |
| Hai nơi cùng tính một số | Tính một chỗ, nơi khác đọc lại; hoặc chấp nhận và ghi rõ công thức |

---

## 7. Hợp đồng API phải viết ra file

Mỗi endpoint một khối trong `docs/api-contract.md`:

```
GET /api/v1/batches/{id}/history
Quyền: ADMIN, ENGINEER, PACKER, QUALITY_CONTROL
Vào:   id (bắt buộc, số dương)
Ra:    [{ id, action, actorName, createdAt, detail }]
Lỗi:   2001 batch không tồn tại (404)
       1008 không có quyền (403)
Ghi chú: chỉ đọc, không phân trang, giới hạn 100 bản ghi gần nhất
```

Frontend dựng kiểu dữ liệu từ chính khối này — một nguồn sự thật.

---

## 8. Kiểm chứng bằng curl (dán vào biên bản)

```bash
BASE=http://localhost:8080/api/v1
TOKEN=$(curl -s -c /tmp/c.txt -X POST $BASE/auths/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@example.com","password":"..."}' | ...)

# 1. Thành công
curl -s -b /tmp/c.txt "$BASE/batches/1/history" | head -c 200

# 2. Không tồn tại → 404 + mã lỗi
curl -s -b /tmp/c.txt "$BASE/batches/999999/history"

# 3. Không có quyền → 403 + mã 1008
curl -s -b /tmp/packer.txt "$BASE/users/page"

# 4. Dữ liệu sai → 400 + danh sách trường lỗi
curl -s -b /tmp/c.txt -X POST "$BASE/batches" -H 'Content-Type: application/json' -d '{}'

# 5. Lặp lại (idempotent) → không tạo bản ghi thứ hai
```

Bốn nhánh 200/400/403/404 là **tối thiểu**. Thiếu nhánh 403 nghĩa là chưa kiểm quyền.

---

## 9. Cổng kiểm soát bước 4

- [ ] Mỗi endpoint có `@RequireRoles`, có test 403 bằng tài khoản thiếu quyền.
- [ ] DTO vào/ra tách khỏi entity; response bọc thống nhất.
- [ ] Validation có câu nói việc phải làm; thử dữ liệu xấu thấy 400 kèm chi tiết.
- [ ] Thao tác ghi có audit log; đọc lại được theo tên người thao tác.
- [ ] Danh sách có phân trang + tìm kiếm + sắp xếp ổn định.
- [ ] `docs/api-contract.md` đã cập nhật cùng lúc với mã.
- [ ] Log không ghi mỗi request; lỗi thật vẫn thấy kèm `requestId`.
- [ ] Build xanh, test xanh, `curl` đủ 4 nhánh.

---

## 10. Lỗi đã trả giá

- **Không kiểm tra quan hệ dữ liệu**: nông dân mở được lô của người khác vì chỉ kiểm vai trò.
- **N+1 trong danh sách 20 dòng**: 200 câu SQL, trang chậm 3 giây.
- **Trả entity thô**: lộ `password_hash` và các cột nội bộ.
- **Log mỗi request**: file log 100 MB, lỗi thật bị chôn.
- **Không có mã lỗi, chỉ có câu chữ**: đổi câu chữ làm vỡ hiển thị phía client.
- **Phân trang tính tổng sai** (đếm không kèm bộ lọc): trang cuối trống, người dùng tưởng mất dữ liệu.
