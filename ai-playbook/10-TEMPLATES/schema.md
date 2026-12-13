# Sơ đồ dữ liệu — <Tên hệ thống>

> Mẫu: copy thành `docs/schema.md`. Cập nhật **cùng lúc** với migration.

- Phiên bản: <số> · Ngày: <dd/mm/yyyy>

---

## 1. Sơ đồ quan hệ (vẽ bằng chữ cũng được, miễn đọc được)

```
users ──< user_roles >── roles
  │
  └──< batches >── greenhouses
          │
          ├──< batch_events >── batch_tasks
          ├──< qc_records >
          ├──< packages >──< qr_codes >
          └──< shipments >
```

Quy ước ký hiệu: `──<` là một-nhiều; `>──<` là nhiều-nhiều; `──` là một-một.

---

## 2. Mô tả từng bảng

### <tên_bảng>

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| code | VARCHAR(64) | UNIQUE, NOT NULL | mã nghiệp vụ hiển thị |
| status | VARCHAR(32) | NOT NULL | giá trị: <liệt kê> |
| created_at | TIMESTAMPTZ | NOT NULL | |

Quan hệ: `<bảng>.<cột>` → `<bảng>.<cột>` (ON DELETE RESTRICT)
Chỉ mục: `idx_<bảng>_<cột>` (dùng cho lọc/sắp xếp nào)
Quy tắc nghiệp vụ gắn với bảng: BR-xx

(Lặp lại cho mỗi bảng.)

---

## 3. Bảng cấm xoá cứng

| Bảng | Vì sao | Cách xử lý thay thế |
|---|---|---|
| audit_logs | đối soát, truy vết | chỉ ghi thêm |
| qr_codes | tem đã phát hành ra ngoài | đánh dấu `revoked_at` |
| qc_records | chứng cứ chất lượng | tạo bản ghi mới, bản cũ giữ `superseded_by` |

---

## 4. Từ điển trạng thái

### <bảng chính> — cột `status`

| Giá trị | Nghĩa | Chuyển được sang |
|---|---|---|
| DRAFT | nháp | ACTIVE, (xoá được) |
| ACTIVE | đang canh tác | HARVESTED, CANCELLED |
| HARVESTED | đã thu hoạch | SHIPPED |

Luật: chỉ chuyển theo bảng này; mọi chuyển trạng thái ghi audit log.

---

## 5. Dữ liệu mẫu (seed)

| Mức | Nội dung | Chạy khi |
|---|---|---|
| tối thiểu | vai trò, đơn vị đo, danh mục bắt buộc | mọi môi trường |
| demo | 5–10 bản ghi để chụp ảnh báo cáo | dev/staging |
| test | dữ liệu cho test tự động | CI |

Lệnh: `<lệnh seed>` — idempotent, chạy 2 lần không nhân đôi.

---

## 6. Sao lưu

```bash
pg_dump -Fc "$DB_URL" > /opt/backups/db-$(date +%F).dump
find /opt/backups -name 'db-*.dump' -mtime +14 -delete
```

Đã thử khôi phục: <ngày> · Người thử: <tên> · Kết quả: <ok/lỗi>
