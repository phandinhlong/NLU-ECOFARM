# Màn hình "Danh sách mã QR đã tạo" + theo dõi dữ liệu từng lô

Hai góp ý của giảng viên được xử lý trong đợt này:

1. *"Mình sẽ có danh sách các mã đã tạo, trong màn hình đó mới kích hoạt thêm mã mới;
   dời menu xuống dưới và thêm nút trong lô đã xuất"*.
2. *"Theo dõi dữ liệu của từng lô như thế nào?"*.

## Phần 1 — Danh sách mã QR + tạo thêm tem

### Hiện trạng trước khi sửa (đo được)

| Thành phần | Trước |
|---|---|
| Nút "Tem" trong **Lô đã xuất kho** | Mở `QrCodeListModal` **chỉ xem** |
| Modal đó | Gọi `GET /qr/codes` trả **toàn bộ** tem một lần — lô cho phép tới **100.000 tem** |
| API `POST /qr/extra` | Có sẵn nhưng **không màn hình nào gọi** → không tạo thêm tem được |
| Menu "Kích hoạt & in tem QR" | Nằm **trên** "Lô đã xuất kho" |

### Đã làm

**Backend**
- `GET /v1/batches/{id}/qr/codes/page?page=&size=&keyword=` → `QrCodeListResponse`
  gồm số liệu tổng (khai báo, tổng tem, đã ký, serial đầu–cuối, **tổng lượt quét**) +
  `PageResponse` từng tem (serial, mã, trạng thái, đã ký, in lại, `scanCount`,
  `lastScannedAt`, `traceUrl`).
  Chỉ **đọc** tem đã có, không tự sinh (khác `listQrLabels`).
  Quyền: `PACKER, ENGINEER, ADMIN, QUALITY_CONTROL`.
- Tìm kiếm theo **mã tem** hoặc **đúng số thứ tự**.

**Frontend**
- Trang mới `/batches/:id/qr-codes` (`batch-qr-codes`):
  - dải số liệu: tổng tem · đã ký · lượt quét (+ serial),
  - ô tìm kiếm, bảng ≥1200px / thẻ dưới ngưỡng đó, phân trang 20/50/100,
  - nút **"+ Tạo thêm mã"** (chỉ PACKER — backend chỉ cho PACKER):
    modal nhập số lượng + **lý do bắt buộc**, kết quả báo
    "Đã tạo thêm 3 tem (serial 13–15). Tổng 15 tem.",
  - nút "In tem" (về bước phát hành) và "Lịch sử in tem".
- Nút "Tem" ở **Lô đã xuất kho** giờ **điều hướng** sang trang này (bỏ modal cũ).
- **Dời menu**: "Kích hoạt & in tem QR" xuống **cuối** nhóm chất lượng
  (sau "Lô đã xuất kho" và "Phiếu xuất kho").

## Phần 2 — Theo dõi dữ liệu của từng lô

Hai khối mới trên trang chi tiết lô (dữ liệu đã có sẵn, trước đây không hiển thị):

- **Kiểm định chất lượng**: Brix trung bình, cân nặng trung bình, lần kiểm định,
  thời điểm, lý do không đạt, badge Đạt/Không đạt. Dùng `GET /batches/{id}/qc`.
- **Lịch sử thay đổi của lô**: từng dòng "ai · thao tác · lúc nào" (tạo lô, sửa ngày,
  phân công/bỏ công nhân, thu hoạch, kích hoạt, in tem…).
  Endpoint mới `GET /v1/batches/{id}/history` (ADMIN/ENGINEER/PACKER/QUALITY_CONTROL),
  đọc `audit_logs` với `entity = 'batches'`.

Mỗi khối **chỉ gọi API khi vai trò có quyền đọc** — trước đây gọi tràn nên PACKER
mở lô là nhận 403.

## Kiểm thử thật

**API (curl)**
```
GET /batches/1299/qr/codes/page?size=3
→ totalCodes 12, signedCodes 12, fromSerial 1, toSerial 12, totalScans 40
GET /batches/1308/history
→ [BATCH_UPDATE … actor System Admin, detail {"sowDate":"2026-09-10"}]
```

**Trình duyệt (Playwright, tài khoản PACKER)**
```
Lô đã xuất kho → bấm "Tem"        → /batches/1299/qr-codes
tiêu đề "Mã QR của lô DL-GHMWZ4836A-010826", 12 tem, serial 1–12
"+ Tạo thêm mã" hiện (PACKER)     → tạo 3 tem → toast "serial 13–15, tổng 15"
lần 2                             → "serial 16–18, tổng 18"
tìm "1"                           → 5 tem khớp
chi tiết lô 1308                  → 8 khối, có "Kiểm định chất lượng" + "Lịch sử thay đổi"
```

**Audit**: 2 bản ghi `QR_EXTRA_GENERATED`, actor "Phạm Đóng Gói", detail có
`reason`, `totalUnitCount`, `previousUnitCount`.

**Bố cục**

| Breakpoint | Tràn ngang | Nút < 36px | Ghi chú |
|---|---|---|---|
| 390×844 | không | 0 | bảng → thẻ, nút 40px |
| 768×1024 | không | 0 | thẻ 2 cột |
| 1440×900 | không | 0 | bảng 6 cột, dòng cao 59px |

`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · `roles-smoke` không lỗi.

## Ghi chú

- Dữ liệu thử: lô **1299** (dev DB) đã bị tạo thêm **6 tem** trong lúc kiểm thử
  (khai báo 12 → hiện 18). Không có API xoá tem nên muốn trả về 12 phải xoá trực tiếp
  trong `qr_codes` (bảng dev).
- Trong lúc làm, WildFly local đã bị dừng; đã khởi động lại
  (`bin/standalone.sh -b 0.0.0.0`).
- Lượt quét tem đã có ở mức tổng và theo từng tem trong danh sách; nếu cần trang
  báo cáo quét chi tiết (IP, thời điểm, cảnh báo bất thường) thì vẫn phải thêm
  endpoint đọc `qr_scan_logs`.
