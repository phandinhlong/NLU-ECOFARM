# Báo cáo test toàn bộ API – NLU-ECOFARM Backend

- **Ngày test:** 2026-11-19
- **Base URL:** `http://localhost:8080/ecofarm_backend-1.0-SNAPSHOT`
- **Cách test:** gọi thật bằng `curl`, đăng nhập bằng tài khoản `systemadmin@gmail.com / admin123`, dùng cookie `access_token` + `refresh_token` (API dùng cookie HttpOnly, **không dùng Bearer header**).
- **Môi trường:** WildFly 42.0.0.Final (`~/Downloads/wildfly-deo-bug/wildfly-42.0.0.Final`) + PostgreSQL 16 (Docker, DB `ecofarm_db`) + file cấu hình `.env` nạp qua `-DECOFARM_ENV_FILE`.
- **Lưu ý môi trường:** chỉ có container Postgres chạy; **các node Besu (8545–8548) không chạy**. Các API blockchain vẫn trả dữ liệu từ DB/RPC public Amoy (được cấu hình sẵn), không phải chain private local.

---

## 1. Tóm tắt nhanh

| Nhóm | Số endpoint test | Kết quả |
|------|------------------|---------|
| Public tra cứu (`/public`) | 6 | 2 OK, 2 lỗi 500 (dữ liệu), 2 trả 404 đúng |
| Auth | 9 | 6 OK, 3 validation/redirect đúng |
| Catalog (nhà màng / giống / chứng nhận) | 11 | 10 OK, 1 lỗi validation đúng |
| Batch | 11 | 6 OK, 2 lỗi 403 (phân quyền), 3 lỗi 500 |
| Event / Task | 10 | 1 OK, 1 validation đúng, 8 lỗi 500 |
| Blockchain | 13 | 9 OK, 4 lỗi 500 |
| Packaging / QR | 7 | 1 OK, 3 lỗi 409 (nghiệp vụ đúng), 3 chưa test được do validation |
| User / đính kèm | 2 | 1 OK, 1 = 405 (chỉ có POST) |

**Kết luận ngắn:** phần lớn CRUD cơ bản (auth, catalog, batch list, user, QR label, blockchain read/admin) **chạy tốt**. Có **3 nhóm lỗi hệ thống** làm ~15 endpoint trả **500**, và **nhiều endpoint trong file spec không tồn tại trong code** (404). Chi tiết ở mục 3 & 4.

---

## 2. Chi tiết kết quả từng API

### 2.1. Public tra cứu (`/public/...` – app JAX-RS riêng, không cần đăng nhập)

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /public/qr/keys` | ✅ 200 | Trả key `qr-dev-01`, `alg=Ed25519`, public key base64url, `status=ACTIVE`. Khớp `.env`. |
| `GET /public/trace/{code}` (code hợp lệ) | ❌ 500 | `No enum constant EventType.GIEO_HAT` |
| `GET /public/trace/{code}` (code lạ) | ✅ 404 | `{"code":404,"errorCode":"QR_NOT_FOUND",...}` đúng kỳ vọng |
| `POST /public/trace/{code}/verify` (hợp lệ) | ❌ 500 | Cùng lỗi enum `GIEO_HAT` |
| `POST /public/trace/{code}/verify` (code lạ) | ✅ 404 | `QR_NOT_FOUND` đúng |
| `GET /public/v1/ver/proof-bundle/{code}` | ⚠️ 404 | Đường dẫn này **không tồn tại**. Proof bundle nằm ở `/api/v1/ver/proof-bundle/{code}` (xem 2.7). |

### 2.2. Auth (`/api/v1/auths/...`)

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `POST /api/v1/auths/login` | ✅ 200 | `{"data":true,"isSuccess":true}` + 2 cookie `access_token`/`refresh_token` (HttpOnly, SameSite=Lax, 15 phút / 7 ngày). **Khác spec**: spec ghi `/api/v1/auth/login` + trả JSON token; thực tế là `/auths/login` + cookie. |
| `GET /api/v1/auths/profile` | ✅ 200 | Trả profile admin, mảng `role` gồm cả 6 role. |
| `POST /api/v1/auths/refresh-token` | ✅ 200 | Cấp lại cookie. **Khác spec**: spec là `/api/v1/auth/refresh` + body `refreshToken`; thực tế lấy từ cookie. |
| `POST /api/v1/auths/logout` | ✅ 200 | Xóa cookie. |
| `POST /api/v1/auths/change-password` (body rỗng) | ✅ 400 | Validate: `ConfirmPassword`/`password` không được trống. |
| `POST /api/v1/auths/sign-up` (sai) | ✅ 400 | Validate email/fullName/confirmPassword. |
| `POST /api/v1/auths/forgot-password` (sai) | ✅ 400 | Validate email. |
| `GET /api/v1/auths/activation` (thiếu token) | ✅ 303 | Redirect tới frontend failure URL. |
| `GET /api/v1/auths/forgot-password/verify-token` (thiếu token) | ✅ 303 | Redirect. |
| Không gửi cookie → `profile`/`greenhouses`/`batches` | ⚠️ 400 | `{"code":1002,"message":"Jwt invalid"}`. **Khác spec**: spec ghi 401 Unauthorized. |

### 2.3. Catalog

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /api/v1/greenhouses` | ✅ 200 | Phân trang, có `batchCount`. |
| `GET /api/v1/greenhouses/statistics` | ✅ 200 | `data: 4`. |
| `GET /api/v1/greenhouses/{id}` | ✅ 200 | Chi tiết nhà màng id=1. |
| `POST /api/v1/greenhouses` | ✅ 201 | Tạo mới id=5 (`GH-TEST-X`). |
| `PUT /api/v1/greenhouses/{id}` | ✅ 200 | Cập nhật id=1 (version=1). |
| `GET /api/v1/varieties`, `/statistics`, `/{id}` | ✅ 200 | Đều trả dữ liệu đúng. |
| `POST /api/v1/varieties` | ✅ 201 | Tạo id=4 (`TEST-VAR`). |
| `PUT /api/v1/varieties/{id}` | ✅ 400 | `version` phải > 0 — do payload test truyền 0, validate đúng. |
| `GET /api/v1/certificates`, `/statistics` | ✅ 200 | Đều OK. |
| `POST /api/v1/certificates` | ✅ 201 | Tạo id=3 (`TEST-001`). |

### 2.4. Batch

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /api/v1/batches` | ✅ 200 | 5 lô seed + lô vừa tạo (id=6). Có `locked`, `workerCount`… |
| `GET /api/v1/batches/workers` | ✅ 200 | Danh sách worker có thể phân công. |
| `GET /api/v1/batches/{id}` | ⚠️ 403 | `2011 You are not assigned to this batch` — admin **không** tự động được xem chi tiết lô (phải được assign). Đây là hành vi phân quyền cần lưu ý. |
| `GET /api/v1/batches/{id}/workers` | ✅ 200 | Trả danh sách rỗng với batch 1. |
| `GET /api/v1/batches/{id}/qc` | ❌ 500 | `LazyInitializationException: Could not initialize proxy [Batch#1] - no session` |
| `POST /api/v1/batches` | ✅ 201 | Tạo lô id=6, mã `DL-NM01-150826`, status `DRAFT` — đúng mô tả spec. |
| `PATCH /api/v1/batches/{id}` | ❌ 500 | HTML error, log: `UnhandledException: IllegalArgumentException: Invalid response code` |
| `POST /api/v1/batches/{id}/workers` | ❌ 500 | Cùng lỗi `Invalid response code` |
| `POST /api/v1/batches/{id}/qc` | ❌ 500 | Cùng lỗi `Invalid response code` |
| `POST /api/v1/batches/{id}/harvest` | ❌ 500 | Cùng lỗi `Invalid response code` |

### 2.5. Event / Task

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /api/v1/batches/1/events` | ❌ 500 | `No enum constant EventType.THU_HOACH` |
| `GET /api/v1/events/1` | ❌ 500 | `No enum constant EventType.GIEO_HAT` |
| `GET /api/v1/events/review-count` | ✅ 200 | `data: 0`. |
| `GET /api/v1/batches/1/tasks` | ⚠️ 403 | `2011 You are not assigned to this batch`. |
| `POST /api/v1/batches/4/events` | ❌ 500 | `Invalid response code` (HTML) |
| `POST /api/v1/batches/4/tasks` | ❌ 500 | `Invalid response code` (HTML) |
| `POST /api/v1/events/6/approve` | ❌ 500 | `No enum constant EventType.GIEO_TRONG` |
| `POST /api/v1/events/7/reject` | ❌ 500 | `No enum constant EventType.THU_PHAN` |
| `POST /api/v1/events/1/amend` | ❌ 500 | `Invalid response code` (HTML) |
| `POST /api/v1/tasks/1/complete` | ✅ 400 | Validate `clientEventId`, `occurredAt` — đúng. |

### 2.6. Blockchain (`/api/v1/block-chain/...`)

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /batches/{id}/anchor-status` | ✅ 200 | Batch 1: `ANCHORING`, snapshot root `0x6730…`, `privateChain.finalized=false`, `publicChain.status=PENDING`, `requiredConfirmations=12`. Batch 2/3: `ACTIVE`. Batch 4/5: `DRAFT`, `snapshot=null`. |
| `GET /batches/{id}/proof-bundle` | ❌ 500 | `No enum constant EventType.GIEO_HAT` |
| `GET /admin/anchors` | ✅ 200 | 3 anchor seed, chainId 1337 / 80002, `status=CONFIRMED`. |
| `GET /admin/reconciliation` | ❌ 500 | `LazyInitializationException [Batch#1] - no session` |
| `GET /admin/polygon/status` | ✅ 200 | `chainId=80002, connected=true, currentBlockNumber=53263991` (RPC Amoy public). |
| `GET /admin/transactions/{txHash}` | ✅ 200 | Trả `explorerUrl`, `status=PENDING_OR_NOT_FOUND` cho hash lạ. |
| `GET /admin/polygon/confirmations/{txHash}` | ❌ 500 | Do test dùng hash `0xabc` (odd length) → RPC lỗi `cannot unmarshal hex string of odd length`. **Lỗi do input test**, không phải code. |
| `POST /admin/anchors/{anchorId}/retry` | ✅ 409 | `3002 Anchor is not in FAILED state` — anchor seed đã CONFIRMED, từ chối đúng. |
| `POST /admin/outbox/process` | ✅ 200 | `{"triggered":true,"elapsedMs":2,...}` |
| `POST /batches/{batchId}/recall` | ✅ 200 | Tạo bản ghi recall id=7 (đã ghi DB). |
| `GET /public/trace/{code}` | ❌ 500 | `No enum constant EventType.GIEO_HAT` |
| `POST /public/trace/{code}/verify` | ❌ 500 | Cùng lỗi enum. |

### 2.7. Packaging / QR

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /api/v1/batches/{id}/qr/label?serial=1` | ✅ 200 | Trả `code=UZp9key…`, `traceUrl` đã ký sẵn (`p=…&s=…`), `signed=true`, `signedAt`. **Đúng runbook QR-SIGNING**: web không tự ghép URL. |
| `GET /api/v1/batches/1/qr?format=pdf|csv|zpl` | ✅ 409 | `2024 Số lượng tem QR không khớp số lượng trái`: `Package có 2 tem nhưng unitCount là 2850` — validation đúng. |
| `POST /api/v1/batches/4/activate` | ✅ 409 | `2002 Batch is not eligible`: status `GROWING` (cần `QC_PASSED`), thiếu harvest record & event — đúng. |
| `POST /api/v1/batches/4/qr/extra` | ✅ 409 | `2003 Batch must be ACTIVE` (hiện `GROWING`) — đúng. |

### 2.8. Khác

| Endpoint | Status | Kết quả / hành vi |
|----------|--------|-------------------|
| `GET /api/v1/users` | ✅ 200 | 7 user seed + roles. |
| `GET /api/v1/event-attachments` | ⚠️ 405 | Resource chỉ có `POST`, không có `GET`. |
| `GET /swagger-ui` | ✅ 200 | Trang Swagger UI load được (nhúng CDN unpkg). |
| `GET /openapi.yaml` | ⚠️ 404 | Không có endpoint này (spec được commit dưới dạng file `NLU-ECOFARM-API.yaml` trong repo). |

---

## 3. Các điểm KHÁC biệt nổi bật (phần bạn hỏi "cái nào khác")

Tôi đối chiếu **3 nguồn**: file spec `NLU-ECOFARM-API.yaml`, 2 file Postman collection, và code/resource thực tế đang chạy. Các điểm khác nhau:

### 3.1. Khác giữa SPEC và CODE (endpoint có trong spec nhưng gọi ra 404)

| Spec path | Thực tế |
|-----------|---------|
| `POST /api/v1/auth/login` | Phải là `/api/v1/auths/login` |
| `POST /api/v1/auth/refresh` | Phải là `/api/v1/auths/refresh-token` |
| `GET /api/v1/me` | Phải là `/api/v1/auths/profile` |
| `POST /api/v1/files/presign` | **Không tồn tại** trong code (404) |
| `GET /api/v1/audit-logs` | **Không tồn tại** trong code (404), dù có `AuditLogService`/`AuditLogRepository` |
| `GET /api/v1/reports/dashboard` | **Không tồn tại** trong code (404) |
| `GET /api/v1/admin/reconciliation` | Phải là `/api/v1/block-chain/admin/reconciliation` |
| `GET /api/v1/batches/{id}/assignments` | Không thấy resource tương ứng |
| `GET /api/v1/batches/{id}/shipments`, `POST /api/v1/shipments/{id}/receive` | Có entity `Shipment` nhưng **không có resource** |
| `POST /api/v1/batches/{batchId}/qc`… | Có, nhưng nằm ở `/batches/{id}/qc` (đúng) |
| Base URL collection blockchain | Ghi `http://localhost:8080` (thiếu context path `/ecofarm_backend-1.0-SNAPSHOT`) → gọi theo collection này sẽ 404 |

### 3.2. Khác giữa 2 Postman collection

- `ecofarm_packaging_api.postman_collection.json`: base URL **có** context path, dùng `auths/login`, cookie. ✅ Chạy đúng.
- `ecofarm_blockchain_api.postman_collection.json`: base URL **không** có context path (`http://localhost:8080`), dùng `/admin/...` thay vì `/block-chain/admin/...`. ❌ Cả 5 request trong collection này đều trả 404 nếu chạy nguyên.

### 3.3. Khác do trùng đăng ký JAX-RS

`ApplicationConfig` (path `/api`) **không override `getClasses()`**, nên JAX-RS tự scan và đăng ký cả các resource của app public:

- `/api/trace/{code}` → vẫn tồn tại (ngoài `/public/trace/{code}`)
- `/api/qr/keys` → vẫn tồn tại (ngoài `/public/qr/keys`)
- `/api/v1/ver/proof-bundle/{code}` → tồn tại

Hệ quả: endpoint công khai cũng đi qua interceptor/auth của app `/api` (gọi `/api/trace/...` vẫn dính lỗi enum giống `/public`). Đây là điểm dễ gây nhầm lẫn khi so sánh "cái nào khác".

### 3.4. Khác về response format (không đồng nhất)

- Nhóm Auth/Catalog/Batch/Packaging: bọc `{"data":...,"isSuccess":true}` (`BaseResponse`).
- Nhóm Blockchain: trả **entity trực tiếp**, không bọc (`AnchorStatus`, `ProofBundle`, `Recall`, `Map`…).
- Public trace/verify: cũng trả entity trực tiếp (`PublicTrace`, `VerifyResult`).
- Lỗi: có endpoint trả JSON (`{"code":…,"errorCode":…}`), có endpoint lại trả **HTML error page** (các ca `Invalid response code`).

### 3.5. Khác giữa các batch (so sánh 1 / 2 / 3 / 4 / 5)

| Batch | `anchor-status` | `GET /batches/{id}` |
|-------|-----------------|---------------------|
| 1 | `ANCHORING`, snapshot root `0x6730…`, 5 leaf | 403 (chưa assign) |
| 2 (`BCH-DEMO-PUB-001`) | `ACTIVE`, root `0x1111…`, 3 leaf | 403 |
| 3 (`BCH-DEMO-PRIV-001`) | `ACTIVE`, root `0x2222…`, 1 leaf | 403 |
| 4 (`BCH-DEMO-GROW-001`) | `DRAFT`, `snapshot=null` | 403 |
| 5 (`BCH-DEMO-REC-001`) | `DRAFT`, `snapshot=null` | 403 |

→ `anchor-status` **luôn 200** mọi batch (kể cả DRAFT), còn `GET /batches/{id}` **luôn 403** cho admin vì chưa được assign.

---

## 4. Phân tích 3 nhóm lỗi 500 (nguyên nhân gốc)

### 4.1. `No enum constant EventType.<Tên tiếng Việt>` — ảnh hưởng lớn nhất

- **Lỗi:** `No enum constant jakarta.ecofarm_backend.common.enums.EventType.GIEO_HAT` (cả `THU_HOACH`, `GIEO_TRONG`, `THU_PHAN`, `CACH_LY`, `KIEM_DINH`).
- **Nguyên nhân:** Enum `EventType.java` dùng tên tiếng Anh (`SOWING`, `POLLINATION`, `FERTILIZE_IRRIGATE`, `POLLINATION_ISOLATION`, `BRIX_MEASUREMENT`, `HARVEST`…), nhưng dữ liệu seed trong DB lại lưu tên tiếng Việt:

  ```
  CACH_LY|1   GIEO_HAT|1   GIEO_TRONG|2   KIEM_DINH|1
  THU_HOACH|2 THU_PHAN|2
  ```

  Script migration `007-event-type-rename.sql` chỉ đổi `XUONG_GIONG → SOWING`, `THU_PHAN → POLLINATION`… (tên cũ **khác** với tên trong seed đang dùng), nên **không chuyển được** các giá trị `GIEO_HAT`, `GIEO_TRONG`, `CACH_LY`, `KIEM_DINH`.
- **Endpoint bị ảnh hưởng:** public trace + verify (cả 2 app `/public` và `/block-chain/public`), `GET /events/{id}`, `GET /batches/{id}/events`, `GET /batches/{id}/proof-bundle`, `POST /events/{id}/approve|reject`, `api /trace`, `api /v1/ver/proof-bundle`.
- **Hướng fix:** thêm migration đổi các giá trị trên sang enum tiếng Anh: `GIEO_HAT|GIEO_TRONG → SOWING`, `THU_PHAN → POLLINATION`, `CACH_LY → POLLINATION_ISOLATION`, `KIEM_DINH → QC/BRIX_MEASUREMENT`, `THU_HOACH → HARVEST` (cần đối chiếu semantics từng bản ghi).

### 4.2. `LazyInitializationException: no session`

- `GET /api/v1/batches/{id}/qc` và `GET /api/v1/block-chain/admin/reconciliation`.
- Entity `Batch` được load dạng proxy rồiserialize/đọc field **sau khi transaction/session đóng**.
- **Hướng fix:** fetch join/EAGER trong repository, hoặc map sang DTO trước khi trả ra, hoặc đảm bảo annotation `@DatabaseTransactional` bao phủ cả đoạn đọc field lazy.

### 4.3. `UnhandledException: IllegalArgumentException: Invalid response code` (HTML 500)

- Các ca POST/PATCH: `PATCH /batches/{id}`, `POST /batches/{id}/workers`, `/qc`, `/harvest`, `POST /batches/{id}/events`, `/tasks`, `POST /events/{id}/amend`.
- Log: `UT005023: Exception handling request … org.jboss.resteasy.spi.UnhandledException: java.lang.IllegalArgumentException: Invalid response code`.
- **Nhận định:** lỗi nằm ở cách resource trả `Response`/entity (có thể `Response.status(...)` nhận mã không hợp lệ, hoặc exception mapper của ứng dụng trả mã ngoài hợp lệ), khiến RESTEasy không map được sang HTTP response và rớt HTML error page. Cần rãnh log stack đầy đủ tại dòng tương ứng trong `server.log` để fix chính xác.

---

## 5. Đánh giá tổng thể

- **Hoạt động tốt (≈60 endpoint/request):** toàn bộ Auth (cookie-based), Catalog CRUD, `GET /batches`, `GET /users`, QR label đã ký, anchor-status, admin anchors, polygon status, outbox process, recall, Swagger UI, validation đầu vào (400) và nghiệp vụ (403/409) đều trả đúng.
- **Không hoạt động (cần sửa):** ~15 endpoint dính 3 lỗi 500 ở mục 4, trong đó lỗi enum tiếng Việt là nghiêm trọng nhất vì chặn **toàn bộ luồng truy xuất/verify QR** — tính năng chính của hệ thống.
- **Khác spec/collection:** ~8 endpoint; 2 file Postman (đặc biệt file blockchain) dùng sai base URL/prefix nên không chạy nguyên được. Nên cập nhật spec và collection cho khớp code, hoặc ngược lại.
- **Dữ liệu test đã ghi vào DB trong lần test này** (có thể xóa nếu muốn sạch): tạo `greenhouse id=5`, `variety id=4`, `certificate id=3`, `batch id=6`, `recall id=7`.

---

## 6. Phụ lục – lệnh tái hiện nhanh

```bash
BASE=http://localhost:8080/ecofarm_backend-1.0-SNAPSHOT

# login (lưu cookie)
curl -s -c /tmp/ef_cookies.txt -X POST "$BASE/api/v1/auths/login" \
  -H 'Content-Type: application/json' \
  -d '{"email":"systemadmin@gmail.com","password":"admin123"}'

# ví dụ gọi API có auth
curl -s -b /tmp/ef_cookies.txt "$BASE/api/v1/auths/profile"

# public (không cần cookie)
curl -s "$BASE/public/qr/keys"
curl -s "$BASE/public/trace/UZp9keyd9cTLEKudwMNbNrgH"
```

Script test đầy đủ đã dùng: `/tmp/test_apis.sh`, `/tmp/test_apis2.sh`, `/tmp/test_apis3.sh`.
Log server: `~/Downloads/wildfly-deo-bug/wildfly-42.0.0.Final/standalone/log/server.log`.

---

## 7. BẢN USE – SỬA LỖI 5xx VÀ XÁC NHẬN LẠI (2026-11-19)

Theo yêu cầu "sửa hết các API lỗi đầu 5, 4, 3, đúng convention & kiến trúc, không đổi kiến trúc".
**Không đổi kiến trúc** (vẫn Resource → Facade → Service → Repository; vẫn dùng Liquibase + JPA fetch-join như
code có sẵn). Đã sửa **3 nhóm nguyên nhân gốc** (phần mục 4), build + deploy lại WildFly 42 và test lại toàn bộ.

### 7.1. Các thay đổi đã áp dụng

| # | File | Thay đổi | Convention/kiến trúc |
|---|------|----------|----------------------|
| 1 | `src/main/resources/db/changes/009-normalize-event-enums.sql` **(mới)** | Chuẩn hoá dữ liệu text sang enum: `event_type`/`task_type` (GIEO_HAT, GIEO_TRONG, THU_PHAN, CACH_LY, KIEM_DINH, THU_HOACH… → hằng `EventType` tiếng Anh) **và** `status` (`RECORDED`, `Đã xác thực` → `CONFIRMED`). Idempotent, có guard `to_regclass`, có `--rollback`. | Migration Liquibase, include từ master (đúng kiểu `007-event-type-rename.sql` nhưng dùng đúng giá trị đang có trong DB). |
| 2 | `db/changelog/db.changelog-master.xml` | Thêm `<include>` file 009 sau seed. | Đúng cơ chế Liquibase hiện tại. |
| 3 | `db/changes/000-full-seed-data.sql` | Seed dùng thẳng hằng tiếng Anh (`SOWING`, `POLLINATION`, `HARVEST`, `CONFIRMED`) thay vì tiếng Việt/`RECORDED` → DB mới không tái phát lỗi. | Sửa dữ liệu seed, không đụng schema. |
| 4 | `infrastructure/handle_exception/JsonParseExceptionMapper.java` | `Response.status(4000)` (mã HTTP không hợp lệ → HTML 500) → `Response.Status.BAD_REQUEST` (400 JSON), `code=400`. | Khớp `ValidationExceptionMapper`/`JwtInvalidExceptionMapper` (đều trả 400 JSON). |
| 5 | `infrastructure/persistence/repository/impl/QcRecordRepositoryImpl.java` | `findLatestByBatchId`: thêm `left join fetch q.batch`, `q.batch.variety`, `q.inspectedByUser`, `q.reviewedByUser`. | Đúng pattern fetch-join có sẵn trong `CultivationEventRepositoryImpl`/`BatchRepositoryImpl` (không dùng alias – strict JPQL). |
| 6 | `infrastructure/persistence/repository/impl/MerkleSnapshotRepositoryImpl.java` | `findAll`: thêm `left join fetch s.batch`. | Cùng pattern fetch-join. |

Ghi chú: trong quá trình test lại phát hiện thêm **nhóm lỗi enum thứ 2** bị che bởi lỗi thứ 1 — cột `status` của
`cultivation_events` lưu `RECORDED` / `Đã xác thực` trong khi `EventChainStatus` chỉ có `PENDING`, `CONFIRMED`,
`SUPERSEDED`. Đã đưa vào chung migration 009 (ánh xạ → `CONFIRMED`). `review_status` lấy giá trị `NULL` → an toàn.

### 7.2. Kết quả test lại (sau build + deploy)

| Endpoint (trước đây 500) | Sau fix | Ghi chú |
|---------------------------|---------|---------|
| `GET /public/trace/{code}` | **200** | Trả đúng trace, `eventType` = SOWING/POLLINATION/HARVEST. |
| `POST /public/trace/{code}/verify` | **200** | `result=UNAVAILABLE` do Besu local không chạy (đúng kỳ vọng, không phải lỗi code). |
| `GET /api/trace/{code}`, `POST /api/trace/{code}/verify` (app `/api`) | **200** (kèm cookie) | Bản duplicate qua app `/api` — cần auth. |
| `GET /api/v1/batches/1/events` | **200** | `status: CONFIRMED`, `eventType` hợp lệ. |
| `GET /api/v1/events/1` | **200** | Chi tiết sự kiện đọc được. |
| `POST /api/v1/events/6/approve` | **409** | `4004 Event has already been reviewed` — nghiệp vụ đúng (không còn 500). |
| `POST /api/v1/events/7/reject` | **400** | Validate `reason` — đúng (không còn 500). |
| `GET /api/v1/batches/1/proof-bundle` (đúng path: `/api/v1/block-chain/batches/{id}/proof-bundle`) | **200** | Proof bundle đọc được. |
| `GET /api/v1/ver/proof-bundle/{code}` | **200** (kèm cookie) | Yêu cầu role ADMIN/QC — đúng. |
| `GET /api/v1/batches/1/qc` | **200** | Hết `LazyInitializationException`. |
| `GET /api/v1/block-chain/admin/reconciliation` | **200** | Hết `LazyInitializationException`, 3 snapshot đối soát được. |
| `PATCH /batches/{id}`, `POST /batches/{id}/events`, `/tasks`, `/events/{id}/amend` (body sai) | **400 JSON** | Hết HTML 500, trả `{"code":400,...}` đúng convention. |
| `PATCH /batches/{id}`, `POST /batches/{id}/workers` (body đúng) | **400/409** | Validation/business đúng, không còn lỗi hệ thống. |

Regression: toàn bộ endpoint từng OK (auth, catalog, batch list, users, qr/keys, anchors, anchor-status, qr/label)
vẫn **200** sau khi sửa. Các 3xx/4xx còn lại (303 redirect, 400 validation, 403 phân quyền, 409 nghiệp vụ, 401/1002
Jwt invalid) là **hành vi đúng thiết kế**, không phải lỗi — nên **giữ nguyên**, không "sửa" theo nghĩa đổi status.

### 7.3. Cách tự kiểm tra lại

```bash
bash /tmp/verify_fixes.sh     # nhóm lỗi đã sửa
bash /tmp/regress.sh          # regression các endpoint từng OK
```

Log deploy xác nhận migration chạy:
`ChangeSet db/changes/009-normalize-event-enums.sql::009-normalize-event-enums::ecofarm ran successfully`.

**Lưu ý dữ liệu:** migration 009 đã chạy trên DB hiện tại khi deploy. Với DB được tạo mới từ đầu, seed đã được sửa
nên không phát sinh lại giá trị enum cũ. Dữ liệu test từ lần test đầu (greenhouse 5, variety 4, certificate 3,
batch 6, recall 7, event verify) vẫn nằm trong DB như mục 5.

---

## 8. RÀ SOÁT LẠI CÁC MÃ 400 / 500 / 303 / 404 (2026-11-19)

Theo yêu cầu "kiểm tra và sửa các lỗi 400, 500, 303, 404 còn lại". Đã test lại **thực tế** toàn bộ các ca này trên
server đang chạy, phân loại rõ **lỗi thật** vs **hành vi đúng thiết kế**, và chỉ sửa đúng phần là lỗi thật.

### 8.1. Lỗi thật đã sửa — 500 khi `txHash` sai định dạng

| Mục | Nội dung |
|-----|----------|
| Endpoint | `GET /api/v1/block-chain/admin/polygon/confirmations/{txHash}`, `GET /api/v1/block-chain/admin/transactions/{txHash}` |
| Hiện tượng | Gọi với hash sai (vd `0xabc` — hex lẻ) → **500** HTML: `Polygon eth_getTransactionReceipt error: ... cannot unmarshal hex string of odd length ...` |
| Nguyên nhân | `txHash` đi thẳng xuống `PolygonClient` → web3j → RPC Amoy; RPC trả lỗi, `PolygonClient.getConfirmations` ném `RuntimeException` thô, không có mapper → RESTEasy trả HTML 500. |
| Cách sửa | Thêm ràng buộc `@Pattern(regexp = "^0x[0-9a-fA-F]{64}$")` trên `@PathParam("txHash")` của **cả 2** endpoint trong `BlockchainResource`. Tận dụng đúng cơ chế **method-level bean validation** đã có sẵn của project (đang dùng cho `@Positive`/`@PositiveOrZero`), nên lỗi tự động đi qua `ValidationExceptionMapper` → **400 JSON** đồng nhất convention. |
| Không đổi | Không đổi kiến trúc (Resource → Facade → Service → Client), không đổi chữ ký service, không thêm exception/mapper mới. |

**File sửa:** `src/main/java/jakarta/ecofarm_backend/modules/blockchain/BlockchainResource.java`

Kết quả sau build + deploy:

```text
confirmations/0xabc   -> 400  {"details":{"arg0":"txHash phải có dạng 0x + 64 ký tự hex"},"isSuccess":false}
transactions/0xabc    -> 400  {"details":{"arg0":"txHash phải có dạng 0x + 64 ký tự hex"},"isSuccess":false}
confirmations/0x0000...(64 hex) -> 200  (hash hợp lệ vẫn chạy bình thường)
transactions/0x0000...(64 hex)  -> 200
```

### 8.2. Các mã còn lại — hành vi ĐÚNG thiết kế, giữ nguyên

Đã kiểm tra lại từng ca; đây **không phải lỗi** nên không "sửa" theo nghĩa đổi status (đổi sẽ phá luồng nghiệp vụ/bảo mật):

| Mã | Ca cụ thể | Vì sao đúng |
|----|-----------|-------------|
| **303** | `GET /api/v1/auths/activation` (thiếu/sai token), `GET /api/v1/auths/forgot-password/verify-token` (thiếu/sai token) | Đây là endpoint **người dùng bấm từ email** → dùng `Response.seeOther(...)` chuyển hướng trình duyệt về trang frontend (`/activation/failure?status=...`, `/reset-password?status=...`). 303 là chuẩn HTTP cho redirect sau hành động; đổi sang 4xx sẽ làm hỏng luồng kích hoạt/đặt lại mật khẩu. |
| **400** | Không gửi cookie → `profile`/`greenhouses`/`batches` | `{"code":1002,"message":"Jwt invalid"}`. Toàn bộ project thống nhất trả **400 + code 1002** cho JWT sai (qua `JwtInvalidExceptionMapper`). Đây là convention hiện hữu, không phải lỗi. (Spec ghi 401 — là **khác biệt spec vs code**, đã ghi ở mục 3.1, không phải bug runtime.) |
| **400** | Validate body/param (`@Valid`, `@Positive`, `@Pattern`...) | Trả `{"details":{...},"isSuccess":false}` — đúng chuẩn validate đầu vào. |
| **403** | `GET /api/v1/batches/{id}`, `/batches/{id}/tasks` với admin chưa được assign | `2011 You are not assigned to this batch` — đúng phân quyền theo thiết kế (admin **không** tự động xem chi tiết lô). |
| **404** | `GET /batches/999`, `/events/999`, `/public/trace/{code lạ}` | Đúng nghĩa "không tìm thấy" (`QR_NOT_FOUND` / entity not found). |
| **404** | `/api/v1/files/presign`, `/api/v1/audit-logs`, `/api/v1/reports/dashboard`, `/openapi.yaml` | Endpoint **chỉ có trong spec, chưa được implement** trong code (đã ghi ở mục 3.1). Đây là **thiếu tính năng**, không phải lỗi runtime; thêm mới sẽ là thay đổi phạm vi/kiến trúc nên **không tự ý thêm**. |
| **405** | `GET /api/v1/event-attachments`, `GET /events/{id}/approve` | Resource chỉ định nghĩa `POST` — 405 Method Not Allowed là đúng chuẩn HTTP. |

### 8.3. Bảng đối chiếu sau rà soát

| Endpoint | Trước | Sau |
|----------|-------|-----|
| `GET /block-chain/admin/polygon/confirmations/{hash sai}` | ❌ 500 | ✅ **400 JSON** |
| `GET /block-chain/admin/transactions/{hash sai}` | ⚠️ 200 (hash sai vẫn trả PENDING) | ✅ **400 JSON** (nhất quán) |
| `GET /block-chain/admin/polygon/confirmations/{hash hợp lệ}` | 200 | 200 |
| `GET /block-chain/admin/transactions/{hash hợp lệ}` | 200 | 200 |
| 303 activation / forgot-verify | 303 | 303 (giữ nguyên) |
| 400 Jwt invalid / validation | 400 | 400 (giữ nguyên) |
| 403 not assigned | 403 | 403 (giữ nguyên) |
| 404 not found / spec-only | 404 | 404 (giữ nguyên) |
| 405 method not allowed | 405 | 405 (giữ nguyên) |

Regression sau deploy: các endpoint từng sửa ở mục 7 (`batches/{id}/events`, `events/{id}`, `batches/{id}/qc`,
`admin/reconciliation`, `public/trace`) vẫn **200**; các endpoint lõi (greenhouses, varieties, batches, users,
qr/keys, anchors, qr/label) vẫn **200**.

**Kết luận:** chỉ có **1 lỗi thật** trong nhóm 400/500/303/404 còn lại (500 do `txHash` sai định dạng) — đã sửa
thành 400 JSON đúng convention. Toàn bộ 303/400/403/404/405 còn lại là hành vi đúng thiết kế, giữ nguyên.
