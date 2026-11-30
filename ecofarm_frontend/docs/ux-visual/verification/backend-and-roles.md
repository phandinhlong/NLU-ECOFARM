# Kiểm thử thật: backend + frontend theo từng role

Mọi số liệu dưới đây lấy từ log Playwright/curl chạy trên hệ thống đang chạy
(WildFly :8080 + Vite :5173 + Postgres + Besu). Không có kết quả suy đoán.

## 1. Thêm endpoint đếm tổng cho Lô dưa (backend)

| Việc | Chi tiết |
|---|---|
| Endpoint mới | `GET /v1/batches/statistics?status=&greenhouseId=&batchCode=` → `BaseResponse<Long>` |
| Tầng | `BatchRepository.countBatches` (JPQL COUNT, cùng bộ lọc với `findPage`) → `BatchService` → `BatchFacade` → `BatchResource` |
| Vì sao | Danh sách lô dùng con trỏ 20 dòng/trang; đếm client-side cần 25+ request (đo được 500 bản ghi vẫn còn `hasMore`) |
| Kiểm chứng | `curl` sau khi deploy: `{"data":909}`; có lọc: `?status=ACTIVE` → `{"data":80}` |

## 2. Bốn lỗi quyền/backend tìm thấy khi test thật

| # | Lỗi | Bằng chứng | Sửa |
|---|---|---|---|
| B1 | **Không ai tải được ảnh thực địa.** `POST /v1/event-attachments` chỉ cho `ADMIN/ENGINEER/QUALITY_CONTROL`, nhưng facade lại đòi người gửi phải **được phân công vào lô**; mà phân công chỉ nhận role `FARMER` (`Invalid worker` khi thêm ENGINEER). ⇒ FARMER bị chặn ở role, ADMIN/ENGINEER bị chặn ở phân công | FARMER: `403 code 1008 Permission denied`; ENGINEER được gán: `409 Invalid worker` | Thêm `FARMER` vào `@RequireRoles` của `EventAttachmentResource` |
| B2 | **Tài khoản QUALITY_CONTROL không lưu được kết quả QC.** Endpoint cho phép `QUALITY_CONTROL` nhưng `QcServiceImpl.validateEngineerPermission` chỉ nhận ADMIN/ENGINEER | QC bấm Lưu: `403 POST /batches/1297/qc` | Cho `QUALITY_CONTROL` đi qua (không đòi phân công, vì QC làm nhiều lô) |
| B3 | **ADMIN bị 403 khi xem công việc của lô** — vì tài khoản admin có kèm role FARMER và luật "farmer phải được phân công" áp lên cả admin | `403 GET /batches/1308/tasks` (ADMIN) | `BatchTaskFacadeImpl`: chỉ áp luật phân công khi người dùng **chỉ** có role FARMER |
| B4 | **Trang kích hoạt bắn 4 request 404 mỗi lần mở**: gọi public trace cho lô chưa neo lên chuỗi công khai | `404 GET/POST /block-chain/public/trace/DL-NM01-141126` | Chỉ gọi khi có `publicChain.txHash` |

Ngoài ra: modal "Hoàn thành công việc" để bấm khi còn thiếu trường bắt buộc → server trả
`422 Thiếu trường bắt buộc: pollinationDate, method, flowerCount`. Đã chặn nút + hiện
danh sách trường còn thiếu.

## 3. Upload ảnh — kiểm chứng đầu-cuối

Điều kiện thật: `farmer@ecofarm.com` (id 3) được gán vào lô 1308 bằng
`POST /v1/batches/1308/workers` (ENGINEER).

Trình tự đo được khi nông dân lưu nhật ký kèm 1 ảnh PNG:

```
200 GET  /api/v1/batches/1308/events
201 POST /api/v1/batches/1308/events            → {"data":{"id":1509,...}}
200 POST /api/v1/event-attachments              → {"data":true,"isSuccess":true}
→ chuyển trang /farmer/batches/1308
```

Kiểm chứng tệp đã lưu và tải lại được:

```
GET /v1/event-attachments?eventId=1509
  → fileKey a6d08251-….png, mimeType image/png, sha256 c414cd0e…
GET /v1/event-attachments/files/a6d08251-….png
  → 200, content-type image/png, 70 bytes, `file` nhận: PNG image data 1x1
```

## 4. CRUD theo role (qua UI, có dọn dẹp dữ liệu test)

| Role | Thao tác | Kết quả |
|---|---|---|
| ADMIN | Giống: tạo → sửa → xoá | OK / OK / OK |
| ADMIN | Nhà màng: tạo → xoá | OK / OK |
| ENGINEER | Giống: tạo → sửa → xoá | OK / OK / OK |
| ENGINEER | Nhà màng: tạo → xoá | OK / OK |
| ENGINEER | Chứng nhận: tạo → sửa sang "Đã xóa" | OK / OK |
| ENGINEER | Giao việc cho nông dân (chọn công nhân + loại việc) | OK (tạo task id 87) |
| FARMER | Hoàn thành việc (điền đủ trường) | `200 POST /tasks/87/complete` |
| FARMER | Ghi nhật ký + đính kèm ảnh | 201 + 200 (mục 3) |
| QC | Ghi kết quả QC 5 mẫu cho lô 1297 | `200 POST /batches/1297/qc` → `avgBrix 14.2, passed true, status QC_PASSED` |
| PACKER | Mở trang kích hoạt / lô đã xuất / phiếu xuất | OK, 0 lỗi API |

## 5. Quét toàn bộ route theo role (0 lỗi)

`node .audit/roles-smoke.cjs` — mỗi role đăng nhập thật rồi đi qua route của mình, ghi lại
mọi `pageerror`, `console.error` và response `>= 400`:

```
ADMIN    /dashboard /batches /batches/exported /shipments /events/review /farms
         /greenhouses /varieties /certificates /batch-activation /qc-harvest /batches/1308   → OK hết
ENGINEER (12 route như trên)                                                                → OK hết
FARMER   /farmer /farmer/batches/1308 /batches/1308/log                                      → OK hết
QC       /batches/exported /qc-harvest /shipments                                            → OK hết
PACKER   /batch-activation /batches/exported /shipments                                      → OK hết

>>> không có lỗi
```

Trước khi sửa B1–B4, cùng script báo **9 vấn đề** (5 do FARMER bị chuyển khu, 4 do 404/403
ở hai trang). Ghi chú: FARMER vào route quản trị bị chuyển sang `/farmer` là **đúng thiết kế**
(có unit test `router role logic`).

## 6. Dải số liệu tổng (yêu cầu chính)

| Trang | Nhãn | Số lớn | Dòng phụ |
|---|---|---|---|
| `/batches` | Lô dưa (toàn hệ thống) | **909** | Trong trang này: 17/20 lô chưa kích hoạt tem. |
| `/varieties` | Giống dưa (toàn hệ thống) | **1.225** | Trong trang này: 20/20 giống đang có lô canh tác. |
| `/greenhouses` | Nhà màng (toàn hệ thống) | **1.226** | Trong trang này: 20/20 đang canh tác. |

Nguồn số: `/v1/batches/statistics` (mới), `/v1/varieties/statistics`,
`/v1/greenhouses/statistics` — cả ba đều 200. Nếu endpoint lỗi, dải tự lùi về số đã tải và
đổi câu thành "… đã tải …" để không nói sai.

## 7. Hồi quy
`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · backend `mvn package` exit 0 ·
WAR mới đã hot-deploy (`WFLYSRV0016: Replaced deployment` sau 6–9s).
