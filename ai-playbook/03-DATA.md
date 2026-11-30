# 03 — DỮ LIỆU

Mục tiêu: schema đủ đúng để không phải sửa dữ liệu bằng tay về sau.
Đầu ra: `docs/schema.md`, migration đầu tiên, dữ liệu mẫu, lệnh tạo DB từ 0.

Dữ liệu sai rẻ hơn mã sai rất nhiều: mã sai thì build lại, dữ liệu sai thì phải đi xin
lại từng bản ghi.

---

## 1. Mọi bảng có đủ cột chuẩn

```sql
id            BIGSERIAL PRIMARY KEY,
created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
version       BIGINT NOT NULL DEFAULT 0      -- khoá lạc quan khi có sửa đồng thời
```

Bảng có người thao tác thêm: `created_by`, `updated_by` (khoá ngoại tới người dùng).

Không dùng `boolean` cho trạng thái có hơn 2 khả năng — dùng enum/chữ, vì `is_deleted`
sẽ sớm phải thành `status` với 5 giá trị.

---

## 2. Quy tắc đặt tên và ràng buộc

| Việc | Quy tắc |
|---|---|
| Khoá ngoại | `<bảng_số_ít>_id`, luôn khai báo `ON DELETE` rõ ràng (RESTRICT mặc định) |
| Duy nhất | Đặt tên `uq_<bảng>_<cột>` để đọc lỗi là biết ngay |
| Chỉ mục | `idx_<bảng>_<cột>`; đánh index cho cột dùng lọc/sắp xếp thường xuyên |
| Mã nghiệp vụ | Không dùng `id` làm mã hiển thị; sinh mã riêng (`DL-GH123-010826`) |
| Số tiền/khối lượng | `NUMERIC(p,s)`, **không** `float`; độ ngọt 1 số lẻ, khối lượng 3 số lẻ |
| Ngày giờ | `TIMESTAMPTZ`; API trả ISO-8601 có múi giờ, hoặc epoch ms **thống nhất một kiểu** |
| Tệp đính kèm | Chỉ lưu đường dẫn + hash + kiểu + dung lượng, không lưu BLOB |
| Ghi chú dài | `TEXT`; cột ngắn dùng `VARCHAR(n)` có chặn thật |

Ràng buộc nghiệp vụ đặt ở DB khi có thể: `CHECK (brix BETWEEN 0 AND 30)`, unique,
khoá ngoại. DB là chốt chặn cuối cùng, kể cả khi API đã kiểm.

---

## 3. Migration: chỉ một chiều, không sửa file cũ

- Công cụ: Liquibase hoặc Flyway — một công cụ, chạy tự động khi khởi động.
- Mỗi thay đổi = **một file mới** đánh số `001-`, `002-`… File đã chạy trên production
  là bất khả xâm phạm; sửa nó = môi trường khác có schema khác.
- Migration phải chạy **trước** khi ứng dụng phục vụ request (đặt trong luồng khởi
  động, không chạy tay).
- Mọi migration phải **chạy lại được từ DB trống** (kiểm bằng lệnh ở mục 6).
- Xoá cột: hai bước — bước 1 ngừng dùng và giữ cột, bước 2 xoá sau khi chắc chắn.
- Đổi kiểu dữ liệu lớn: tạo cột mới → chép dữ liệu → chuyển dùng → xoá cột cũ.

Không bao giờ bật "tự động tạo bảng từ entity" ở production (`hbm2ddl.auto=update`).
Nó tiện cho ngày đầu và là nguồn sự cố lớn nhất về sau.

---

## 4. Dữ liệu mẫu (seed) — phải idempotent

- Seed chạy nhiều lần không tạo bản ghi trùng (dùng `ON CONFLICT DO NOTHING` hoặc kiểm
  theo mã nghiệp vụ).
- Seed có 3 mức: `tối thiểu` (danh mục bắt buộc: vai trò, đơn vị), `demo` (dữ liệu để
  chụp ảnh báo cáo), `test` (chỉ môi trường test).
- Tài khoản mẫu ghi vào `docs/README` kèm mật khẩu; **không** dùng ở production.

---

## 5. Truy vấn: bốn bẫy luôn gặp

| Bẫy | Triệu chứng | Cách làm đúng |
|---|---|---|
| N+1 | 20 dòng mà 200 câu SQL | `join fetch` hoặc một truy vấn có `IN` |
| Tải hết rồi lọc | Trang chậm dần theo dữ liệu | Lọc + phân trang ở DB, trả `totalElements` |
| Đếm sai khi phân trang | `totalPages` lệch, trang cuối rỗng | Dùng cùng điều kiện lọc cho câu đếm và câu lấy dữ liệu |
| Ghi đè lẫn nhau | Hai người sửa, người sau xoá mất việc người trước | Cột `version` + trả lỗi xung đột (409) kèm câu "tải lại rồi thử" |

Quy ước phân trang: `page` tính từ **0**, `size` mặc định 20, tối đa 100.
Sắp xếp mặc định luôn có (`id` giảm dần) để kết quả ổn định giữa các lần gọi.

---

## 6. Kiểm chứng dữ liệu (bắt buộc trước khi báo xong bước 3)

```bash
# 1. Tạo DB trống rồi dựng lại toàn bộ
<lệnh tạo DB> && <lệnh chạy migration>

# 2. Đếm bảng/cột thật
psql -c "\dt" ; psql -c "\d+ <bảng_chính>"

# 3. Kiểm dữ liệu mẫu, chạy seed 2 lần xem có nhân đôi không
<lệnh seed> && <lệnh seed> && psql -c "select count(*) from <bảng_danh_mục>"

# 4. Truy vấn nặng nhất chạy dưới 100 ms với dữ liệu mẫu ×10
EXPLAIN ANALYZE <câu query chính>;
```

Kết quả phải dán vào biên bản kiểm chứng, không chỉ nói "đã chạy được".

---

## 7. Sao lưu và dữ liệu không được xoá

- Có bảng/dữ liệu phục vụ đối soát (nhật ký, hoá đơn, lịch sử thao tác): **cấm xoá cứng**,
  chỉ đánh dấu. Ghi rõ trong `docs/schema.md` bảng nào thuộc diện này.
- Sao lưu: `pg_dump` hằng ngày + giữ 14 bản; thử khôi phục **một lần** trước khi bàn giao.
- Câu hỏi kiểm tra: "Nếu mất ổ đĩa lúc này, dữ liệu của hôm qua có lấy lại được không?"

---

## 8. Cổng kiểm soát bước 3

- [ ] `docs/schema.md` có sơ đồ quan hệ + mô tả từng bảng + bảng cấm xoá cứng.
- [ ] Migration dựng DB từ 0 trong một lệnh, chạy lại không lỗi.
- [ ] Seed idempotent, có 3 mức dữ liệu.
- [ ] Truy vấn danh sách chính có index, chạy < 100 ms với dữ liệu ×10.
- [ ] Có kịch bản sao lưu + đã thử khôi phục 1 lần.

---

## 9. Lỗi đã trả giá

- **Dùng `float` cho độ ngọt** → so sánh sai ngưỡng đạt/không đạt.
- **Trộn epoch ms và chuỗi ISO** → có màn hình hiện `NaN/NaN/NaN`.
- **Không có `version`** → hai người sửa, dữ liệu sau ghi đè dữ liệu trước mà không ai biết.
- **Sửa file migration đã chạy** → máy dev và production lệch schema, lỗi chỉ hiện ở production.
- **Seed chạy 2 lần** → danh mục nhân đôi, báo cáo sai gấp đôi.
- **Xoá cứng nhật ký** → mất khả năng truy vết, không đối soát được.
