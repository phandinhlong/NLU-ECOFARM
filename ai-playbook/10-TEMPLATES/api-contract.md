# Hợp đồng API — <Tên hệ thống>

> Mẫu: copy thành `docs/api-contract.md`. Một khối cho một endpoint, cập nhật **cùng lúc**
> với mã nguồn. Frontend dựng kiểu dữ liệu từ chính file này.

Quy ước chung:

```
Base:        /api/v1
Vỏ thành công: { "data": <...>, "isSuccess": true }
Vỏ lỗi:        { "code": <số>, "message": "<tiếng Anh>", "isSuccess": false, "details": ["..."] }
Phân trang:    { "content": [...], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }
Thời gian:     <ISO-8601 có múi giờ | epoch ms>   ← chọn MỘT kiểu cho cả hệ thống
Xác thực:      cookie phiên | Bearer token
```

---

## Mẫu một endpoint

```
<VERB> /api/v1/<đường-dẫn>
Quyền:      <danh sách vai trò>, hoặc "công khai"
Vào:        <tham số đường dẫn / query / body + ràng buộc>
Ra:         <cấu trúc dữ liệu, kèm ví dụ JSON ngắn>
Lỗi:        <mã> <tình huống> (<HTTP>)
Ghi chú:    <giới hạn, sắp xếp mặc định, hành vi đặc biệt>
```

Ví dụ đã điền:

```
GET /api/v1/batches/{id}/qr/codes/page?page=0&size=20&keyword=
Quyền:  PACKER, ENGINEER, ADMIN, QUALITY_CONTROL
Vào:    id (số dương), page ≥ 0, size 1..100, keyword (mã tem hoặc đúng số thứ tự)
Ra:     { batchCode, declaredUnitCount, totalCodes, signedCodes,
          fromSerial, toSerial, totalScans,
          page: { content: [{ serial, code, signed, signedAt, scanCount,
                              lastScannedAt, reprintCount, traceUrl }], ... } }
Lỗi:    2001 lô không tồn tại (404) · 2003 lô chưa ACTIVE (409) · 1008 thiếu quyền (403)
Ghi chú: chỉ đọc tem đã có, không tự sinh; sắp xếp theo serial tăng dần
```

---

## Danh mục endpoint

| # | Endpoint | Quyền | Trạng thái |
|---|---|---|---|
| 1 |  |  | chưa làm / đang làm / xong |
| 2 |  |  |  |

---

## Bảng mã lỗi dùng chung

| Mã | Tên | HTTP | Câu tiếng Việt trên giao diện |
|---|---|---|---|
| 1008 | PERMISSION_DENIED | 403 | Bạn không có quyền thực hiện thao tác này. |
| 1011 | VERSION_CONFLICT | 409 | Dữ liệu vừa bị người khác thay đổi. Hãy tải lại trang rồi thử lại. |
| 5000 | INTERNAL_SERVER_ERROR | 500 | Hệ thống đang gặp sự cố. Vui lòng thử lại sau ít phút. |

Luật: mã số ổn định vĩnh viễn; mỗi mã mới ở backend phải có dòng dịch ở frontend
**trong cùng lần sửa**; không tái sử dụng mã đã bỏ.

---

## Ghi chú thay đổi

| Ngày | Endpoint | Thay đổi | Ảnh hưởng client |
|---|---|---|---|
|  |  |  |  |
