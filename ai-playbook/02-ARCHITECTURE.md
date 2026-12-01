# 02 — KIẾN TRÚC

Mục tiêu: chọn cấu trúc đủ tốt cho 2 năm tới, không cần hoàn hảo.
Đầu ra: `docs/adr/0001-kien-truc.md`, cây thư mục, quy ước tên, dự án chạy được "hello world".

Nguyên tắc: **kiến trúc để đổi được**, không phải để đẹp. Hai thứ quyết định chi phí
sửa về sau là (a) ranh giới module, (b) cách API trả lời. Sai hai thứ này thì mọi thứ
khác đều phải sửa theo.

---

## 1. Chọn stack theo ràng buộc, không theo sở thích

| Ràng buộc | Ảnh hưởng |
|---|---|
| Trường/công ty bắt buộc công nghệ | Không bàn, dùng đúng |
| Nhóm 1–2 người, cần nhanh | Một ngôn ngữ cho cả hai đầu nếu được |
| Có người vận hành không rành kỹ thuật | Ít thành phần nhất: 1 app + 1 DB + nginx |
| Dữ liệu lớn, nhiều báo cáo | DB quan hệ + index đúng từ đầu |
| Cần chạy trên máy yếu/VPS 2 GB | Tránh build nặng, tránh runtime ngốn RAM |

Ghi lựa chọn vào ADR kèm **lý do và hệ quả**, ví dụ:

```
Bối cảnh: 3 người, 6 tháng, dữ liệu quan hệ chặt, phải truy vết theo lô.
Lựa chọn: Vue 3 + Jakarta EE (WildFly) + PostgreSQL.
Lý do: nhóm đã quen Java; cần transaction chặt; có sẵn server nội bộ.
Hệ quả: build WAR nặng (~33 MB); deploy phải restart app (~40 s);
        không dùng serverless.
Đã cân nhắc: Spring Boot (nhanh hơn nhưng lệch yêu cầu môn học), Node.js
        (không hợp nhóm).
```

---

## 2. Phân lớp backend (giữ nguyên tên gọi trong mọi dự án)

```
modules/<miền-nghiệp-vụ>/
  XxxResource.java          ← HTTP: đường dẫn, quyền, nhận tham số, trả response
  facade/XxxFacade.java     ← hợp đồng của miền (interface)
  facade/impl/XxxFacadeImpl ← điều phối: kiểm tra quyền nghiệp vụ, gọi service
infrastructure/
  service/                  ← nghiệp vụ thuần: tính toán, quy tắc, transaction
  persistence/entity        ← ánh xạ bảng
  persistence/repository    ← truy vấn + chỉ truy vấn
common/
  dto/request|response      ← dữ liệu vào/ra, không dùng entity làm DTO
  enums                     ← trạng thái, mã lỗi
  exception                 ← lỗi nghiệp vụ có mã
```

Luật ranh giới:

1. `Resource` **không** gọi `Repository`. Chỉ gọi `Facade`.
2. `Facade` không biết HTTP: không nhận `HttpServletRequest`, không trả `Response`.
3. `Repository` không chứa quy tắc nghiệp vụ (không `if status == ...`).
4. Không có vòng phụ thuộc giữa hai miền; cần dùng chéo thì qua `Facade` của miền kia.
5. Mọi thao tác ghi nằm trong một transaction ở tầng service.

Dấu hiệu kiến trúc đang hỏng: file `XxxFacadeImpl` dài quá 500 dòng; một `Resource`
xuất hiện câu SQL; hai miền cùng sửa một bảng.

---

## 3. Cấu trúc thư mục frontend

```
src/
  api/
    clients/        ← axios: baseURL, interceptor, xử lý 401
    services/       ← một file cho một miền: hàm gọi API
    types/          ← kiểu dữ liệu dùng chung, khớp 1-1 với DTO backend
    problem.ts      ← dịch mã lỗi sang câu người dùng hiểu
  components/
    common/         ← nút, ô chọn, bảng, modal, trạng thái rỗng
    <miền>/         ← component riêng của miền
  composables/      ← hook dữ liệu (query/mutation), logic dùng lại
  views/<miền>/     ← một file cho một màn hình
  layouts/          ← khung trang (sidebar, header, nền tảng vai trò)
  router/           ← đường dẫn + guard quyền
  stores/           ← trạng thái toàn cục (phiên đăng nhập là chính)
  styles/           ← token, tiện ích, reset
```

Luật:

- `views` được dùng `components`, `composables`, `api`. Không ngược lại.
- `components/common` không import gì từ `views`.
- Một màn hình không dài quá 500 dòng; phần lặp lại đưa thành component.

---

## 4. Quy ước tên (áp dụng cho mọi dự án)

| Loại | Quy ước | Ví dụ |
|---|---|---|
| Bảng DB | `snake_case`, số nhiều | `batch_events`, `qr_codes` |
| Cột | `snake_case` | `created_at`, `batch_id` |
| Entity Java | `PascalCase`, số ít | `BatchEvent` |
| API path | danh từ số nhiều, `kebab-case` | `/api/v1/batches`, `/api/v1/audit-logs` |
| Hàm | động từ + danh từ | `createBatch`, `findQrCodesPage` |
| Boolean | `is/has/can` | `isActive`, `hasCertificate` |
| Enum | `UPPER_SNAKE` | `ACTIVE`, `PENDING_REVIEW` |
| Mã lỗi | số theo miền, không trùng | 1000 người dùng, 2000 lô, 4000 sự kiện |
| Commit | `type(scope): việc đã làm` | `feat(batch): thêm lịch sử thay đổi` |

Một dự án **một** quy ước. Đổi giữa đường là nguồn lỗi khó tìm (cùng một khái niệm
có hai tên ở hai tầng).

---

## 5. Hợp đồng API: chốt trước khi viết

Mọi API trả cùng một vỏ:

```json
{ "data": {...}, "isSuccess": true }
{ "code": 2003, "message": "Batch must be ACTIVE to print QR codes", "isSuccess": false }
```

Danh sách luôn có phân trang:

```json
{ "data": { "content": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 } }
```

Bốn quyết định phải chốt ngay từ API đầu tiên:

1. **Ai được gọi** — ghi vào bảng quyền, kiểm bằng test 403.
2. **Dữ liệu vào** — DTO riêng, có validation, thông báo lỗi nói việc phải làm.
3. **Dữ liệu ra** — DTO riêng, không trả entity thô (lộ cột nội bộ, vỡ khi đổi schema).
4. **Lỗi** — mã số ổn định + câu tiếng Anh; frontend dịch theo mã, không dò chuỗi.

---

## 6. Cấu hình theo môi trường

- Không hard-code host, cổng, mật khẩu, khoá — đọc từ biến môi trường/tham số JVM.
- Ba môi trường tối thiểu: `dev` (máy mình), `staging` (giống production), `prod`.
- Một file `.env.example` liệt kê **mọi** biến, không có giá trị thật.
- Ứng dụng phải **dừng ngay khi thiếu cấu hình bắt buộc**, kèm câu nói rõ thiếu gì.
  Chạy với cấu hình rỗng rồi lỗi lúc có người dùng là tai họa.

---

## 7. Cổng kiểm soát bước 2

- [ ] `docs/adr/0001-kien-truc.md` có bối cảnh, lựa chọn, lý do, hệ quả, đã cân nhắc gì.
- [ ] Cây thư mục hai đầu đã tạo, chạy được trang "hello" và API `GET /health`.
- [ ] Bảng quyền đã có, khớp với route frontend.
- [ ] `.env.example` đầy đủ; app dừng nếu thiếu biến bắt buộc.
- [ ] Vỏ response + phân trang đã chốt trong `docs/api-contract.md`.

---

## 8. Lỗi đã trả giá

- **Trộn tầng**: `Resource` gọi thẳng repository → khi thêm quy tắc nghiệp vụ phải sửa
  nhiều nơi, có nơi quên.
- **Dùng entity làm DTO** → vô tình trả mật khẩu hash ra ngoài; đổi tên cột làm vỡ client.
- **Không chốt vỏ response** → mỗi API một kiểu, frontend phải `if` từng chỗ.
- **Cấu hình rải rác trong mã** → deploy môi trường khác phải sửa mã.
- **Không có ADR** → 6 tháng sau không ai dám sửa vì không biết vì sao làm thế.
