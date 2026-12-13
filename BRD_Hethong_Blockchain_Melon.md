# BRD - Hệ thống Blockchain Melon (Hybrid Private/Public)
**Mã dự án:** NLU-ECOFARM  
**Phiên bản:** 1.0  
**Ngày bản hành:** 2026-11-18  
**Ngôn ngữ:** Tiếng Việt  

---

## 1. TỔNG QUAN DỰ ÁN (PROJECT OVERVIEW)

### 1.1 Tên dự án và mã
- Tên: Hệ thống Blockchain Melon (Hybrid Private/Public)
- Mã: NLU-ECOFARM
- Phân loại: Hệ thống xuất nguồn gốc nông sản (Traceability) kết hợp blockchain
- Mô hình liên kết: Besu (Private Chain, nội bộ) + Polygon (Public Chain, công khai)

### 1.2 Mục tiêu cốt lõi và bài toán thực tế
**Bài toán:** Nông sản dưa melon hiện nay thiếu minh bạch về nguồn gốc, quy trình canh tác, chỉ số chất lượng (Brix, cân nặng) và chứng nhận VietGAP/GlobalGAP. Người tiêu dùng không thể xác thực được sản phẩm thật/n 했을, doanh nghiệp không thể chứng minh quy trình canh tác, và không có cơ chế chống làm giả tem QR.

**Mục tiêu cốt lõi:** Xây dựng hệ thống quản lý toàn vòng đời chuỗi cung ứng dưa melon từ xuống giống, thụ phấn, canh tác, QC, thu hoạch, đóng gói, xuất kho đến tra cứu công khai; đồng thời mã hoá bằng chứng trên blockchain (private + public) để đảm bảo tính bất biến, chống giả mạo, và cho phép người tiêu dùng quét mã QR để tra cứu hành trình sản phẩm.

### 1.3 Phạm vi hệ thống

#### In-scope (Trong phạm vi)
| STT | Módul | Mô tả |
|-----|-------|-------|
| 1 | AUTH | Xác thực, phân quyền (RBAC), JWT, khóa tài khoản |
| 2 | MST | Danh mục nhà màng, giống dưa, chứng nhận |
| 3 | BAT | Quản lý lô dưa (tạo, phân công công nhân, trạng thái) |
| 4 | LOG | Nhật ký canh tác (sự kiện, ảnh, đính chính, duyệt) |
| 5 | QC | Kiểm định chất lượng (Brix, cân nặng), thu hoạch |
| 6 | PCK | Kích hoạt lô, sinh/in tem QR, đóng gói |
| 7 | SHP | Xuất kho, xác nhận nhận hàng đối tác |
| 8 | LDG | Blockchain (outbox, neo Merkle root, đối soát, retry) |
| 9 | VER | Tra cứu công khai, xác thực blockchain, gói bằng chứng |
| 10 | RPT, AUD | Dashboard, báo cáo, audit log, thu hồi lô |
| 11 | Offline | Đồng bộ sự kiện khi mất kết nối (công nhân) |

#### Out-of-scope (Ngoài phạm vi)
- Kết nối máy in tem trực tiếp (chỉ in PDF qua máy in thông thường; ZPL/CSV là Could)
- Ví Metamask/Coinbase trên app người tiêu dùng (không yêu cầu cài ví)
- Thanh toán online, mua bán điện tử trực tiếp trên hệ thống
- Hệ thống quản lý kho hàng hóa tổng quát (chỉ quản lý xuất kho lô dưa)
- Tích hợp ERP bên ngoài (ke hoạch COULD, không phải Must)

### 1.4 Thuật ngữ nghiệp vụ (Glossary)

| Thuật ngữ | Ý nghĩa |
|-----------|---------|
| Nhà màng (Greenhouse) | Khu trồng dưa có mã, tọa độ GPS, diện tích, trạng thái |
| Giống dưa (Variety) | Loài dưa có số ngày thụ phấn→thu hoạch, ngưỡng Brix tối thiểu, ngày cách ly |
| Lô (Batch) | Đơn vị quản lý sản xuất: DL-<mã nhà màng>-<ddMMyy>, gắn 1 nhà màng + 1 giống |
| Sự kiện canh tác (Event) | XUONG_GIONG, THU_PHAN, BON_PHAN_TUOI, NGUNG_PHAN_CACH_LY, DO_BRIX, THU_HOACH, GHI_CHU |
| clientEventId | Định danh do client sinh để xử lý idempotent (tránh trùng sự kiện) |
| eventHash | Hash của sự kiện sau khi lưu, dùng để neo lên blockchain |
| Outbox | Hàng đợi sự kiện chờ neo lên chain, đảm bảo không mất dữ liệu |
| Merkle Root | Gốc cây Merkle tóm tắt tất cả sự kiện của một lô |
| Tem QR | Mã QR dạng /t/<code> gắn trên mỗi đơn vị đóng gói, dùng tra cứu |
| Chứng nhận (Certificate) | VietGAP/GlobalGAP, có số, hiệu lực, file PDF, cảnh báo hết hạn |
| QC đạt/không đạt | So sánh Brix, cân nặng với ngưỡng của giống |
| Cách ly (Isolation) | Số ngày cách ly tối thiểu trước thu hoạch theo giống |
| Super Admin | Quản trị hệ thống cao nhất |
| Kỹ sư | Nhân viên kỹ thuật quản lý nhà màng, giống, lô, duyệt sự kiện |
| Công nhân | Nhân viên canh tác, ghi sự kiện trên đồng ruộng |
| Nhân viên đóng gói | Nhân viên đóng gói, kích hoạt lô, in tem QR |
| Nhân viên kho | Nhân viên xuất kho |
| QC đối tác | Đối tác kiểm tra, xác nhận nhận hàng |
| Thanh tra | Cơ quan quản lý nhà nước, xem audit log, gói bằng chứng |
| Người tiêu dùng | Khách hàng cuối, quét QR tra cứu hành trình sản phẩm |
| Cronjob / System | Hệ thống tự động: neo Merkle, retry, đối soát, gửi thông báo |

### 1.5 Nền tảng dự kiến
| Nền tảng | Công nghệ | Vai trò sử dụng |
|----------|-----------|-----------------|
| Mobile App | Flutter (Android 8.0+), Riverpod, go_router, dio, drift (SQLite), flutter_secure_storage, mobile_scanner, image_picker | Công nhân, Kỹ sư, Nhân viên đóng gói, Nhân viên kho |
| Web Admin | Flutter Web | Admin, Kỹ sư, Thanh tra, Dashboard, báo cáo |
| Public Page | HTML nhẹ (Thymeleaf trong backend hoặc tĩnh) | Người tiêu dùng, không yêu cầu cài ví |
| Backend | Spring Boot (Java 21), Flyway, web3j, OpenAPI 3 | REST API /api/v1 và /public |
| Smart Contracts | MelonLedger.sol, MelonAnchor.sol (Hardhat/Foundry) | Besu private + Polygon public |
| Hạ tầng | Docker Compose, nginx, Besu genesis, Grafana, MinIO, PostgreSQL | Triển khai một lệnh trên Ubuntu 22.04 |
| Tích hợp bên ngoài | Polygon RPC (Alchemy/Infura), PolygonScan, MinIO (S3), Firebase/SMTP | Neo public chain, lưu ảnh, thông báo |

---

## 2. PHÂN QUYỀN & VAI TRÒ NGƯỜI DUNG (ROLES & PERMISSIONS MATRIX)

### 2.1 Danh sách Role
| Mã Role | Tên Role | Mô tả |
|---------|----------|-------|
| SUPER_ADMIN | Super Admin | Quản trị hệ thống cao nhất, tạo user, gán role, thu hồi lô, đối soát |
| ENGINEER | Kỹ sư | Quản lý nhà màng, giống, chứng nhận; tạo lô; phân công công nhân; duyệt/đổi sự kiện; QC; thu hoạch |
| WORKER | Công nhân | Ghi sự kiện canh tác, đính kèm ảnh, đồng bộ offline |
| PACKER | Nhân viên đóng gói | Kích hoạt lô, sinh/in tem QR |
| STOCK | Nhân viên kho | Xuất kho |
| PARTNER_QC | QC đối tác | Xác nhận nhận hàng, xem gói bằng chứng |
| AUDITOR | Thanh tra | Xem dashboard, báo cáo, audit log, gói bằng chứng |
| CONSUMER | Người tiêu dùng | Tra cứu công khai, xác thực blockchain (không cần đăng nhập) |
| SYSTEM | Hệ thống/Cronjob | Neo Merkle root, đối soát chuỗi, retry outbox, gửi thông báo |

### 2.2 Ma trận phân quyền chi tiết (CRUD + quyền đặc biệt)

| Tính năng | SUPER_ADMIN | ENGINEER | WORKER | PACKER | STOCK | PARTNER_QC | AUDITOR | CONSUMER | SYSTEM |
|-----------|-------------|----------|--------|--------|-------|------------|---------|----------|--------|
| Đăng nhập/đăng xuất | R | R | R | R | R | R | R | - | - |
| Quản lý người dùng & phân quyền | C,R,U,D | - | - | - | - | - | - | - | - |
| Quản lý nhà màng | C,R,U,D | C,R,U,D | R | - | - | - | R | R | - |
| Quản lý giống & chứng nhận | C,R,U,D | C,R,U,D | R | - | - | - | R | R | - |
| Tạo lô | - | C,R | - | - | - | - | R | R | - |
| Phân công công nhân cho lô | - | C,R,U,D | R (chỉ lô được giao) | - | - | - | R | R | - |
| Ghi sự kiện canh tác | - | C,R | C,R (chỉ lô được giao) | - | - | - | R | R | - |
| Đính kèm ảnh/chứng từ | - | C,R | C,R | - | - | - | R | R | - |
| Duyệt sự kiện | - | C,R,U,D | - | - | - | - | R | R | - |
| Đính chính sự kiện (amendment) | - | C,R,U,D | - | - | - | - | R | R | - |
| Ghi QC (Brix, cân nặng) | - | C,R,U,D | - | - | - | - | R | R | - |
| Ghi nhận thu hoạch | - | C,R,U,D | C,R | - | - | - | R | R | - |
| Kích hoạt lô (ANCHORING) | - | R | - | C,R,U,D | - | - | R | R | - |
| Sinh & in tem QR | - | R | - | C,R,U,D | - | - | R | R | - |
| Xuất kho | - | R | - | - | C,R,U,D | - | R | R | - |
| Xác nhận nhận hàng | - | - | - | - | - | C,R,U,D | R | R | - |
| Tra cứu hành trình công khai | R | R | R | R | R | R | R | R | - |
| Xác thực blockchain (verify) | R | R | R | R | R | R | R | R | - |
| Xem dashboard & báo cáo | R | R | - | - | - | - | R | - | - |
| Xem audit log | R | - | - | - | - | - | R | - | - |
| Đồng bộ offline | - | - | C,R | - | - | - | - | - | - |
| Neo Merkle root / đối soát | R | - | - | - | - | - | - | - | C,R,U,D |
| Retry outbox / anchor | R | - | - | - | - | - | - | - | C,R,U,D |
| Thu hồi lô (RECALLED) | C,R,U,D | - | - | - | - | - | - | - | - |
| Gửi thông báo (push/email) | R | - | - | - | - | - | - | - | C,R |

**Ký hiệu:** C=Create, R=Read, U=Update, D=Delete, -=Không có quyền

### 2.3 Phân quyền mức đối tượng (Object-level)
- Công nhân chỉ xem/lập sự kiện trên lô được phân công (FR-AUTH-004, NFR-SEC-004).
- Nhân viên kho chỉ xuất kho lô thuộc diện trách nhiệm của mình.
- QC đối tác chỉ xác nhận nhận hàng đối với lô đã xuất kho.
- Admin/Thanh tra xem toàn bộ nhưng không được xóa audit log.

---

## 3. SỔ ĐỒ LUỒNG NGHIỆP VỤ (BUSINESS PROCESS FLOWS)

### 3.1 Luồng tạo lô và phân công công nhân
```mermaid
flowchart TD
    Start([Bắt đầu]) --> A[Kỹ sư truy cập màn hình Danh sách lô]
    A --> B[Kích nút Tạo lô mới]
    B --> C[Nhập: nhà màng, giống, ngày xuống giống dự kiến]
    C --> D{Hợp lệ?}
    D -- Không --> C
    D -- Có --> E[Hệ thống sinh mã lô DL-<mãNM>-<ddMMyy> + hậu tố nếu trùng]
    E --> F[Sinh salt 32 byte, mã hóa lưu]
    F --> G[Tạo lô trạng thái DRAFT]
    G --> H{Kỹ sư phân công công nhân?}
    H -- Có --> I[Gán công nhân cho lô]
    I --> J[Công nhân chỉ thấy lô được giao]
    H -- Không --> K[Kết thúc, lô DRAFT chờ phân công]
    J --> K
    style Start fill:#f9f,stroke:#333
    style K fill:#bbf,stroke:#333
```

### 3.2 Luồng ghi sự kiện canh tác (có duyệt và idempotent)
```mermaid
sequenceDiagram
    participant W as Công nhân (Mobile)
    participant M as Mobile App (drift offline)
    participant API as Backend API /api/v1
    participant DB as PostgreSQL + Outbox
    participant E as Kỹ sư (Duyệt)

    W->>M: Chọn lô được giao, quét QR cổng nhà màng
    M->>M: L chọn loại sự kiện (XUONG_GIONG/THU_PHAN/...)
    M->>M: Nhập dữ liệu, chụp ảnh, nén ảnh trước
    M->>M: Sinh clientEventId, lưu local (offline queue)
    M->>API: POST /batches/{id}/events (khi có mạng)
    alt Mất mạng / timeout
        API-->>W: Lỗi kết nối, sự kiện ở hàng đợi offline
        M->>M: Ghi cờ đồng bộ, thử lại sau
    else Thành công
        API->>DB: Lưu sự kiện (idempotent theo clientEventId), tính eventHash
        API->>DB: Ghi outbox trong cùng transaction
        API-->>W: Trả 201 Created, sự kiện trạng thái PENDING
    end
    API->>E: Thông báo có sự kiện chờ duyệt
    E->>API: POST /events/{id}/approve hoặc /reject
    alt Duyệt
        API->>DB: Tạo sự kiện EVENT_APPROVED tham chiếu eventHash, ghi chuỗi
        API-->>E: Trả 200, sự kiện CONFIRMED
    else Từ chối
        API->>DB: Đánh dấu sự kiện REJECTED
        API-->>E: Trả 200, công nhân được thông báo sửa lại
    end
```

### 3.3 Luồng kích hoạt lô và neo Merkle root (Private + Public)
```mermaid
flowchart TD
    Start([Bắt đầu kích hoạt]) --> A[Nhân viên đóng gói chọn lô]
    A --> B{Kiểm tra điều kiện PCK-001?}
    B -- Thiếu --> C[Trả 409 kèm danh sách thiếu: QC_PASSED, thu hoạch, mọi sự kiện CONFIRMED/SUPERSEDED]
    C --> Start
    B -- Đủ --> D[Dựng Merkle tree từ tất cả sự kiện]
    D --> E[Lưu snapshot Merkle root vào DB]
    E --> F[Chuyển lô sang ANCHORING]
    F --> G[Tạo outbox finalize + anchor trong cùng transaction]
    G --> H[Giao tối thiểu 1 lần lên Besu Private Chain]
    H --> I{Private Chain CONFIRMED?}
    I -- Không --> J[Outbox retry theo backoff tăng dần]
    J --> K{Quá số lần cấu hình?}
    K -- Có --> L[ANCHOR_FAILED, cảnh báo Admin]
    K -- Không --> J
    I -- Có --> M[Chờ đủ N confirmations trên Polygon Public Chain]
    M --> N{Lô sang ACTIVE?}
    N -- Có --> O[Hiển thị tiến trình neo, cho phép in tem QR]
    N -- Không --> P[Chờ tiếp theo, lại M]
    O --> Q[Kết thúc, lô ACTIVE]
    style Start fill:#f9f,stroke:#333
    style Q fill:#bbf,stroke:#333
    style L fill:#f66,stroke:#333
```

### 3.4 Luồng tra cứu và xác thực công khai (không cần đăng nhập)
```mermaid
flowchart TD
    Start([Người tiêu dùng quét QR / mở /t/<code>]) --> A[GET /public/trace/{code}]
    A --> B{Lô tồn tại?}
    B -- Không --> C[Trả 404, mã không tồn tại]
    C --> End([Kết thúc])
    B -- Có --> D[Trả hành trình rút gọn: giống, nhà màng, mốc ngày, Brix, cân nặng, chứng nhận, trạng thái]
    D --> E{Trạng thái lô?}
    E -- Chưa ACTIVE --> F[Hiển thị cảnh báo: lô chưa kích hoạt]
    E -- Đã thu hồi --> G[Hiển thị cảnh báo: lô đã thu hồi]
    E -- ACTIVE --> H[Hiển thị timeline dọc, thẻ chỉ số, trạng thái xác thực]
    H --> I[Người dùng bấm Xác thực Blockchain]
    I --> J[POST /public/trace/{code}/verify]
    J --> K[Dựng lại root, so với Polygon]
    K --> L{Kết quả?}
    L -- MATCH --> M[Hiển thị txHash, block, thời điểm neo, link PolygonScan]
    L -- MISMATCH --> N[Cảnh báo dữ liệu không khớp]
    L -- UNAVAILABLE --> O[Vẫn trả hành trình, báo chưa kiểm chứng được, cache anchor]
    M --> End2([Kết thúc])
    N --> End2
    O --> End2
    style Start fill:#f9f,stroke:#333
    style End fill:#f66,stroke:#333
    style End2 fill:#bbf,stroke:#333
```

### 3.5 Luồng thu hồi lô (Admin)
```mermaid
sequenceDiagram
    participant A as Admin
    participant API as Backend API
    participant DB as PostgreSQL
    participant PC as Polygon Public Chain
    participant PUB as Trang tra cứu công khai

    A->>API: POST /batches/{id}/recall (nhập lý do)
    API->>DB: Kiểm tra lô tồn tại, chưa RECALLED
    alt Lô không tồn tại hoặc đã RECALLED
        API-->>A: Trả 409 kèm lý do
    else Hợp lệ
        API->>DB: Chuyển lô sang RECALLED, ghi audit log
        API->>PC: Gọi revoke trên Polygon
        PC-->>API: Trả txHash revoke
        API->>DB: Lưu txHash revoke vào lô
        API->>PUB: Cập nhật trang tra cứu hiển thị cảnh báo thu hồi
        API-->>A: Trả 200, lô RECALLED
    end
```

---

## 4. ĐẶC TẢ CHI TIẾT CHỨC NĂNG (FUNCTIONAL SPECIFICATIONS)

### 4.1 Módul AUTH – Xác thực, phân quyền

#### 4.1.1 Đăng nhập, đăng xuất (UC-01)
- **Tác nhân:** Mọi vai trò nội bộ (SUPER_ADMIN, ENGINEER, WORKER, PACKER, STOCK, PARTNER_QC, AUDITOR)
- **Pre-conditions:** Tài khoản đã tồn tại trong DB, chưa bị khóa, mật khẩu đã được băm bcrypt/Argon2.
- **Happy Path:**
  1. User nhập tên tài khoản + mật khẩu trên màn hình Đăng nhập.
  2. App gửi POST /api/v1/auth/login.
  3. Backend xác thực mật khẩu (bcrypt/Argon2), kiểm tra tài khoản không bị khóa.
  4. Hệ thống cấp JWT access token (ngắn hạn) + refresh token.
  5. App lưu token vào flutter_secure_storage, chuyển về màn hình chính theo role.
  6. User bấm Đăng xuất → xóa token local, gọi logout (tùy chọn invalidate refresh token).
- **Exception/Edge Cases:**
  - Sai mật khẩu > N lần liên tiếp (cấu hình được): khóa tạm tài khoản, trả 403.
  - Mật khẩu lần đầu đầu tiên dùng: bắt đổi mật khẩu trước khi vào chức năng.
  - Token hết hạn: interceptor tự dùng refresh token để lấy access token mới; nếu refresh hết hạn → quay lại đăng nhập.
  - Mất mạng khi đăng nhập: hiển thị lỗi mạng, không lưu token một nửa.
- **Business Rules (BR):**
  - BR-AUTH-01: Password phải băm bằng bcrypt hoặc Argon2, không lưu plaintext.
  - BR-AUTH-02: Access token ngắn hạn, refresh token dài hạn hơn.
  - BR-AUTH-03: Số lần đăng nhập sai tối đa cấu hình được (mặc định 5), sau đó khóa tạm.
- **Data Fields:** username, password (hashed), role, access_token, refresh_token, expired_at, failed_login_count, locked_until, must_change_password.

#### 4.1.2 Quản lý người dùng, phân quyền (UC-02)
- **Tác nhân:** Super Admin
- **Pre-conditions:** Đã đăng nhập với role SUPER_ADMIN.
- **Happy Path:**
  1. Admin vào màn hình Người dùng và vai trò.
  2. Xem danh sách user, tìm kiếm, phân trang.
  3. Tạo user mới: nhập username, password, gán role.
  4. Chỉnh sửa: thay đổi role, mở khóa/khóa tài khoản.
  5. Xóa (vô hiệu hóa) user: không xóa cứng, chỉ đánh dấu inactive.
- **Exception/Edge Cases:**
  - Trùng username: trả 409.
  - Admin tự khóa chính mình: hệ thống chặn, trả 409.
  - Gán role không tồn tại: trả 422.
- **Business Rules:**
  - BR-AUTH-04: Không cho xóa cứng user đã có dữ liệu liên kết.
  - BR-AUTH-05: ít nhất 1 SUPER_ADMIN phải tồn tại tại mọi thời điểm.
- **Data Fields:** id, username, password_hash, role, is_active, created_at, updated_at, locked_until, failed_login_count.

### 4.2 Módul MST – Danh mục (UC-03, UC-04)

#### 4.2.1 Quản lý nhà màng (FR-MST-001)
- **Tác nhân:** Admin, Kỹ sư
- **Pre-conditions:** Đã đăng nhập role Admin hoặc Kỹ sư.
- **Happy Path:**
  1. Vào màn hình Danh mục nhà màng.
  2. Thêm mới: nhập mã, tên, tọa độ GPS, diện tích, trạng thái.
  3. Hệ thống kiểm tra mã không trùng.
  4. Lưu, hiển thị trong danh sách.
- **Exception/Edge Cases:**
  - Trùng mã nhà màng: trả 409.
  - Tọa độ GPS sai định dạng: trả 422.
- **Business Rules:**
  - BR-MST-01: Không cho đổi mã nhà màng nếu đã có lô tham chiếu (FR-MST-004).
  - BR-MST-02: Tọa độ GPS phải là cặp kinh độ/vĩ độ hợp lệ.
- **Data Fields:** id, mã, tên, latitude, longitude, diện_tích, trạng thái, created_at, updated_at.

#### 4.2.2 Quản lý giống dưa (FR-MST-002)
- **Tác nhân:** Admin, Kỹ sư
- **Happy Path:**
  1. Thêm giống: mã, tên, số ngày thụ phấn→thu hoạch dự kiến, ngưỡng Brix tối thiểu, số ngày cách ly tối thiểu.
  2. Lưu, hiển thị.
- **Business Rules:**
  - BR-MST-03: Không cho đổi mã giống nếu đã có lô tham chiếu.
  - BR-MST-04: Ngưỡng Brix tối thiểu phải là số dương, 1 chữ số thập phân.
- **Data Fields:** id, mã, tên, so_ngay_thue_phan_den_thu_hoach, ngưỡng_brix_toi_thieu, so_ngay_cach_ly_toi_thieu.

#### 4.2.3 Quản lý chứng nhận (FR-MST-003)
- **Tác nhân:** Admin, Kỹ sư
- **Happy Path:**
  1. Thêm chứng nhận: số, hiệu lực (từ/đến), tệp PDF.
  2. Hệ thống cảnh báo trước khi hết hạn (ví dụ 30 ngày).
- **Data Fields:** id, số_chứng_nhận, loai (VietGAP/GlobalGAP), ngay_hieu_luc, ngay_het_han, file_pdf_path, nha_mang_id.

### 4.3 Módul BAT – Lô (UC-05, UC-06)

#### 4.3.1 Tạo lô (FR-BAT-001, FR-BAT-002)
- **Tác nhân:** Kỹ sư
- **Pre-conditions:** Đã có ít nhất 1 nhà màng và 1 giống trong danh mục.
- **Happy Path:**
  1. Kỹ sư chọn nhà màng, giống, nhập ngày xuống giống dự kiến.
  2. Hệ thống sinh mã lô tự động: `DL-<mã nhà màng>-<ddMMyy>`, nếu trùng ngày thêm hậu tố số (VD: DL-MANG01-281026-1).
  3. Tự tính ngày thu hoạch dự kiến từ ngày thụ phấn + số ngày theo giống.
  4. Tạo lô trạng thái DRAFT, sinh salt 32 byte ngẫu nhiên, mã hóa lưu.
  5. Trả chi tiết lô.
- **Exception/Edge Cases:**
  - Nhà màng hoặc giống không tồn tại: trả 404.
  - Ngày xuống giống dự kiến không hợp lệ (trong quá khứ): trả 422.
- **Business Rules:**
  - BR-BAT-01: Mỗi lô gắn đúng 1 nhà màng, 1 giống.
  - BR-BAT-02: Mã lô phải duy nhất trong hệ thống.
  - BR-BAT-03: Salt 32 byte phải được sinh ngẫu nhiên khi tạo lô và lưu mã hóa.
- **Data Fields:** id, mã_lô, nhà_màng_id, giống_id, ngày_xuống_giong_dự_kiến, ngày_thu_hoạch_dự_kiến, salt_mã hóa, trạng thái (DRAFT...), created_by, created_at.

#### 4.3.2 Phân công công nhân cho lô (FR-BAT-005)
- **Tác nhân:** Kỹ sư
- **Happy Path:**
  1. Kỹ sư chọn lô, chọn công nhân từ danh sách WORKER.
  2. Gán công nhân vào lô.
  3. Công nhân chỉ thấy lô được giao trong màn hình Danh sách lô của tôi.
- **Business Rules:**
  - BR-BAT-04: Công nhân chỉ được xem/lập sự kiện trên lô được phân công.
- **Data Fields:** lô_id, công_nhân_id, ngày_phân_công.

### 4.4 Módul LOG – Nhật ký canh tác (UC-07, UC-08, UC-09, UC-10, UC-22)

#### 4.4.1 Ghi sự kiện canh tác (FR-LOG-001 đến FR-LOG-006)
- **Tác nhân:** Công nhân, Kỹ sư
- **Pre-conditions:** Công nhân đã được phân công lô; lô không ở trạng thái ANCHORING (chặn mọi thêm/sửa sự kiện).
- **Happy Path:**
  1. Công nhân chọn lô, quét QR cổng nhà màng (tùy chọn).
  2. Chọn loại sự kiện: XUONG_GIONG, THU_PHAN, BON_PHAN_TUOI, NGUNG_PHAN_CACH_LY, DO_BRIX, THU_HOACH, GHI_CHU.
  3. Nhập dữ liệu theo loại, chụp ảnh, nén ảnh trước khi gửi.
  4. App sinh clientEventId, lưu local (drift SQLite) nếu offline.
  5. Khi có mạng, gửi POST /batches/{id}/events.
  6. Backend kiểm tra idempotent theo clientEventId: gửi lại không tạo sự kiện trùng.
  7. Backend kiểm tra thứ tự và điều kiện nghiệp vụ (thụ phấn sau xuống giống, ngừng phân trước thu hoạch đủ ngày cách ly). Sai → trả 422 kèm lý do.
  8. Lưu sự kiện, tính eventHash, ghi outbox trong cùng transaction.
  9. Trả 201 Created, sự kiện trạng thái PENDING.
- **Exception/Edge Cases:**
  - Mất mạng khi gửi: sự kiện ở hàng đợi offline, đồng bộ sau.
  - Trùng clientEventId: bỏ qua, trả sự kiện đã có.
  - Chênh lệch giờ thiết bị vs giờ server vượt ngưỡng: gắn cờ cần rà soát.
  - Lô ở ANCHORING: chặn thêm sự kiện, trả 409.
  - Thứ tự sự kiện sai (ví dụ thụ phấn trước khi xuống giống): trả 422.
- **Business Rules:**
  - BR-LOG-01: Sự kiện bất biến, không có API sửa/xóa, chỉ có thêm.
  - BR-LOG-02: Thụ phấn phải sau xuống giống.
  - BR-LOG-03: Ngừng phân trừ phải trước thu hoạch đủ số ngày cách ly của giống.
  - BR-LOG-04: Idempotent theo clientEventId.
- **Data Fields:** id, lô_id, loại_sự_kiện, thời_gian_xảy_ra (thiết bị), thời_gian_ghi (server), người_ghi, dữ liệu JSON (theo schema phiên bản), client_event_id, event_hash, trạng thái (PENDING/CONFIRMED/REJECTED/SUPERSEDED), amends_event_id, ghi_chú, danh sách ảnh (sha256, minio_path).

#### 4.4.2 Đính kèm ảnh, chứng từ (FR-LOG-009)
- **Tác nhân:** Công nhân, Kỹ sư
- **Happy Path:**
  1. Chụp ảnh/ chọn ảnh từ thư viện.
  2. App nén ảnh trước khi gửi (flutter_image_compress).
  3. Giới hạn số ảnh và dung lượng mỗi ảnh (cấu hình).
  4. Lưu vào MinIO, SHA-256 của tệp nằm trong payload để hash cùng sự kiện.
- **Data Fields:** sự_kiện_id, ảnh_url (presigned MinIO), sha256, dung_lượng, kích_thước.

#### 4.4.3 Duyệt sự kiện (FR-LOG-007)
- **Tác nhân:** Kỹ sư
- **Happy Path:**
  1. Kỹ sư xem danh sách sự kiện chờ duyệt (PENDING).
  2. Chọn duyệt hoặc từ chối.
  3. Duyệt: tạo sự kiện EVENT_APPROVED tham chiếu eventHash, ghi chuỗi, chuyển trạng thái CONFIRMED.
  4. Từ chối: đánh dấu REJECTED, thông báo công nhân.
- **Business Rules:**
  - BR-LOG-05: Duyệt sinh sự kiện EVENT_APPROVED tham chiếu eventHash và ghi chuỗi.
- **Data Fields:** sự_kiện_id, hành_động (DUYỆT/TỪ_CHỐI), lý_do, kỹ_sư_id, thời_gian.

#### 4.4.4 Đính chính sự kiện (amendment) (FR-LOG-008)
- **Tác nhân:** Kỹ sư
- **Happy Path:**
  1. Kỹ sư chọn sự kiện cần đính chính.
  2. Tạo sự kiện mới có amends_event_id tham chiếu sự kiện cũ.
  3. Sự kiện cũ đánh dấu SUPERSEDED nhưng vẫn hiển thị trong lịch sử.
- **Data Fields:** sự_kiện_mới_id, amends_event_id, sự_kiện_cũ_id, trạng thái_cũ (SUPERSEDED).

#### 4.4.5 Đồng bộ dữ liệu offline (FR-LOG-010, UC-22)
- **Tác nhân:** Công nhân
- **Happy Path:**
  1. App ghi sự kiện khi offline vào hàng đợi local.
  2. Khi có mạng, gửi theo thứ tự thời gian.
  3. Chênh lệch giờ thiết bị/server vượt ngưỡng → gắn cờ cần rà soát.
- **Data Fields:** hàng_đợi_offline, client_event_id, thời_gian_thiết_bị, cờ_cần_ra_sot.

### 4.5 Módul QC – Chất lượng và thu hoạch (UC-11, UC-12)

#### 4.5.1 Ghi kiểm định chất lượng (FR-QC-001, FR-QC-002, FR-QC-003)
- **Tác nhân:** Kỹ sư
- **Pre-conditions:** Lô đã thu hoạch hoặc đang trong giai đoạn cho phép QC.
- **Happy Path:**
  1. Kỹ sư nhập Brix (°Bx, 1 chữ số thập phân), cân nặng trung bình (kg), kích thước, ghi chú, ảnh.
  2. Hệ thống tự tính đạt/không đạt theo ngưỡng Brix của giống.
  3. Kỹ sư xác nhận kết quả cuối.
  4. Kiểm tra thời gian cách ly trước thu hoạch: nếu chưa đủ → cảnh báo và chặn QC đạt.
- **Exception/Edge Cases:**
  - Brix dưới ngưỡng → đánh giá không đạt.
  - Cách ly chưa đủ → chặn QC đạt, trả 409.
- **Business Rules:**
  - BR-QC-01: Đạt/không đạt so sánh với ngưỡng Brix tối thiểu của giống.
  - BR-QC-02: Chỉ Kỹ sư xác nhận kết quả cuối.
  - BR-QC-03: Cảnh báo và chặn QC đạt khi thời gian cách ly chưa đủ.
- **Data Fields:** lô_id, brix (1 chữ số thập phân), cân_nặng_trung_bình (kg), kích_thước, ghi_chú, ảnh, kết_qực (ĐẠT/KHÔNG ĐẠT), kỹ_sư_xác_nhận_id, thời_gian.

#### 4.5.2 Ghi nhận thu hoạch (FR-QC-004)
- **Tác nhân:** Kỹ sư, Công nhân
- **Happy Path:**
  1. Nhập thời gian thu hoạch, số lượng quả ước tính, khu vực.
  2. Chuyển lô sang HARVESTED.
- **Data Fields:** lô_id, thời_gian_thu_hoạch, số_lượng_quả_ước_tính, khu_vực, trạng thái_lô_mới (HARVESTED).

### 4.6 Módul PCK – Đóng gói, kích hoạt, QR (UC-13, UC-14)

#### 4.6.1 Kích hoạt lô (FR-PCK-001, FR-PCK-002)
- **Tác nhân:** Nhân viên đóng gói
- **Pre-conditions:** Lô QC_PASSED, đã thu hoạch, mọi sự kiện CONFIRMED hoặc SUPERSEDED.
- **Happy Path:**
  1. Nhân viên đóng gói chọn lô, bấm Kích hoạt.
  2. Hệ thống kiểm tra điều kiện: thiếu → trả 409 kèm danh sách thiếu.
  3. Đủ điều kiện: dựng Merkle tree từ tất cả sự kiện, lưu snapshot, chuyển lô sang ANCHORING.
  4. Tạo outbox finalize và anchor trong cùng một transaction.
  5. Giao tối thiểu 1 lần lên Besu Private Chain.
- **Exception/Edge Cases:**
  - Thiếu điều kiện: trả 409 kèm danh sách (VD: chưa QC_PASSED, sự kiện chưa CONFIRMED).
  - Lỗi neo: chuyển ANCHOR_FAILED, cảnh báo Admin.
- **Business Rules:**
  - BR-PCK-01: Chỉ kích hoạt khi lô QC_PASSED, có thu hoạch, mọi sự kiện CONFIRMED/SUPERSEDED.
  - BR-PCK-02: Từ ANCHORING chặn mọi thêm/sửa sự kiện canh tác.
- **Data Fields:** lô_id, merkle_root, snapshot, trạng thái (ANCHORING/ACTIVE/ANCHOR_FAILED), outbox_id, transaction_hash.

#### 4.6.2 Sinh và in tem QR (FR-PCK-003, FR-PCK-004, FR-PCK-005)
- **Tác nhân:** Nhân viên đóng gói
- **Pre-conditions:** Lô đã ACTIVE.
- **Happy Path:**
  1. Sinh mã QR cho từng đơn vị đóng gói, dạng URL /t/<code>, code ngẫu nhiên khó đoán.
  2. Chỉ lô ACTIVE mới được in tem.
  3. Số tem sinh ra không vượt số đơn vị khai báo; sinh thêm phải có lý do và ghi audit.
  4. Xuất tệp in tem (PDF), in lại đánh dấu reprint và giữ nguyên mã.
  5. ZPL/CSV cho máy in tem trực tiếp là Could.
- **Data Fields:** mã_qr, code (ngẫu nhiên khó đoán), url (/t/<code>), lô_id, đơn_vị_đóng_gói_id, trạng thái (IN/REPRINT), số_lượng_khai_báo, số_lượng_sinh_ra, lý_do_sinh_thêm.

### 4.7 Módul SHP – Xuất kho, giao hàng (UC-15, UC-16)

#### 4.7.1 Xuất kho (FR-SHP-001)
- **Tác nhân:** Nhân viên kho
- **Happy Path:**
  1. Nhập điểm đến, biển số xe, thời gian, số lượng.
  2. Chuyển lô sang SHIPPED.
- **Data Fields:** lô_id, điểm_đến, biển_số_xe, thời_gian_xuất_kho, số_lượng, trạng thái_lô_mới (SHIPPED).

#### 4.7.2 Xác nhận nhận hàng (FR-SHP-002)
- **Tác nhân:** QC đối tác
- **Happy Path:**
  1. Đối tác nhập thời gian nhận, tình trạng, ảnh.
  2. Xác nhận nhận hàng.
- **Data Fields:** lô_id, thời_gian_nhận, tình_trạng, ảnh, đối_tác_id.

### 4.8 Módul LDG – Blockchain (UC-23)

#### 4.8.1 Neo Merkle root, đối soát chuỗi (FR-LDG-001 đến FR-LDG-007)
- **Tác nhân:** Hệ thống (Outbox), Admin
- **Happy Path:**
  1. Outbox gửi sự kiện qua outbox, giao tối thiểu 1 lần, idempotent theo (batchIdHash, seq).
  2. Retry theo backoff tăng dần; quá số lần cấu hình → ANCHOR_FAILED, cảnh báo Admin.
  3. Chờ đủ N confirmations (cấu hình) trên Public Chain trước khi lô ACTIVE.
  4. Đặt trần gas price, cảnh báo khi số dư ví Public thấp.
  5. Job đối soát hằng ngày: root trong DB, Private Chain, Public Chain; lệch → cảnh báo và ghi audit.
  6. Đổi mạng Public (Amoy sang mainnet) bằng cấu hình; mỗi anchor lưu chain_id và contract_address.
  7. Khóa ký lấy từ keystore hoặc secret manager, không ghi log, không để trong mã nguồn.
- **Data Fields:** outbox_id, batch_id_hash, seq, chain_id, contract_address, tx_hash, block_number, confirmations, trạng thái (PENDING/CONFIRMED/FAILED), gas_price, retry_count.

### 4.9 Módul VER – Tra cứu và xác thực (UC-17, UC-18)

#### 4.9.1 Tra cứu hành trình sản phẩm (FR-VER-001, FR-VER-002)
- **Tác nhân:** Người tiêu dùng (không cần đăng nhập)
- **Happy Path:**
  1. Mở /t/<code> hoặc quét QR.
  2. GET /public/trace/{code} trả hành trình rút gọn: giống, nhà màng, mốc ngày chính, Brix, cân nặng, chứng nhận, trạng thái.
  3. Hiển thị timeline dọc, thẻ chỉ số, trạng thái xác thực.
  4. Báo rõ khi lô chưa ACTIVE hoặc đã thu hồi.
  5. Không yêu cầu ví hay đăng nhập; giới hạn tần suất theo IP.
- **Data Fields:** mã_lô, giống, nhà_màng, mốc_ngày, brix, cân_nặng, chứng_nhận, trạng thái, timeline, url_verify.

#### 4.9.2 Xác thực blockchain (FR-VER-003, FR-VER-004, FR-VER-007)
- **Tác nhân:** Người tiêu dùng
- **Happy Path:**
  1. POST /public/trace/{code}/verify dựng lại root và so với Polygon.
  2. Trả MATCH, MISMATCH hoặc UNAVAILABLE.
  3. Hiển thị txHash, block, thời điểm neo, link PolygonScan.
  4. Khi Polygon RPC lỗi: vẫn trả hành trình, báo chưa kiểm chứng được, cache anchor đã đọc.
- **Data Fields:** kết_qực (MATCH/MISMATCH/UNAVAILABLE), tx_hash, block, thời_gian_neo, link_polygonscan.

#### 4.9.3 Gói bằng chứng cho QC và Thanh tra (FR-VER-006)
- **Tác nhân:** QC đối tác, Thanh tra (cần đăng nhập)
- **Happy Path:**
  1. GET /batches/{id}/proof-bundle trả gói bằng chứng: sự kiện đã khử thông tin cá nhân, salt, các leaf, Merkle proof, anchor tx, kèm script tự kiểm.
- **Data Fields:** sự_kiện_danh_sách (khử PII), salt, leaf_danh_sách, merkle_proof, anchor_tx, script_tự_kiểm.

### 4.10 Módul RPT, AUD – Báo cáo, kiểm toán, thu hồi (UC-19, UC-20, UC-21)

#### 4.10.1 Dashboard, báo cáo (FR-RPT-001, FR-RPT-002)
- **Tác nhân:** Admin, Kỹ sư, Thanh tra
- **Happy Path:**
  1. Xem dashboard: số lô theo trạng thái, tỷ lệ QC đạt, lô đang chờ neo, lô lỗi.
  2. Xuất báo cáo lô ra PDF hoặc CSV.
- **Data Fields:** số_lô_theo_trạng_thái, tỷ_lệ_qc_đạt, lô_chờ_neo, lô_lỗi, danh_sách_lô.

#### 4.10.2 Xem nhật ký kiểm toán (FR-AUD-001, FR-AUD-002)
- **Tác nhân:** Admin, Thanh tra
- **Happy Path:**
  1. Xem audit log mọi thao tác ghi dữ liệu và đăng nhập: ai, khi nào, đối tượng, IP.
  2. Audit log chỉ thêm, Admin không xóa được.
- **Data Fields:** user_id, hành_động, đối tượng, thời_gian, ip, chi_tiết_json.

#### 4.10.3 Thu hồi lô (FR-AUD-003)
- **Tác nhân:** Admin
- **Happy Path:**
  1. Admin nhập lý do thu hồi.
  2. Lô sang RECALLED, gọi revoke trên Polygon.
  3. Trang tra cứu hiện cảnh báo thu hồi.
- **Data Fields:** lô_id, lý_do_thu_hoạch, thời_gian, admin_id, tx_hash_revoke.

#### 4.10.4 Thông báo (FR-AUD-004)
- **Tác nhân:** Hệ thống (Cronjob)
- **Happy Path:**
  1. Gửi push hoặc email khi lô ACTIVE, ANCHOR_FAILED, ví gas thấp.
- **Data Fields:** người_nhận, loại_thông_báo, nội dung, kênh (push/email), thời_gian_gửi.

---

## 5. VÒNG ĐỜI TRẠNG THÁI DỮ LIỆU (STATE MACHINE)

### 5.1 Trạng thái Lô (Batch)
**Các trạng thái:** DRAFT → ASSIGNED → HARVESTED → QC_PASSED/QC_FAILED → ANCHORING → ACTIVE → SHIPPED → RECALLED

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Tạo lô (Kỹ sư)
    DRAFT --> ASSIGNED : Phân công công nhân
    ASSIGNED --> HARVESTED : Ghi nhận thu hoạch
    HARVESTED --> QC_PASSED : QC đạt (Kỹ sư xác nhận)
    HARVESTED --> QC_FAILED : QC không đạt
    QC_PASSED --> ANCHORING : Kích hoạt lô (Đóng gói), đủ điều kiện PCK-001
    QC_FAILED --> [*] : Không cho kích hoạt
    ANCHORING --> ACTIVE : Neo Merkle root thành công (Private + Public, đủ N confirmations)
    ANCHORING --> ANCHOR_FAILED : Quá số lần retry, neo lỗi
    ANCHOR_FAILED --> ANCHORING : Admin retry (LDG-002)
    ACTIVE --> SHIPPED : Xuất kho (Nhân viên kho)
    SHIPPED --> [*] : Đối tác xác nhận nhận hàng
    ACTIVE --> RECALLED : Thu hồi (Admin, lý do)
    RECALLED --> [*] : Trạng thái cuối
    ANCHORING --> [*] : Chặn mọi sự kiện canh tác (FR-BAT-007)
```

**Điều kiện chuyển trạng thái chi tiết:**
| Từ → Đến | Điều kiện | Người thực hiện |
|----------|-----------|-----------------|
| DRAFT → ASSIGNED | Đã phân công ít nhất 1 công nhân | Kỹ sư |
| ASSIGNED → HARVESTED | Đã ghi sự kiện THU_HOACH | Kỹ sư/Công nhân |
| HARVESTED → QC_PASSED | Brix ≥ ngưỡng giống, cách ly đủ ngày, Kỹ sư xác nhận | Kỹ sư |
| HARVESTED → QC_FAILED | Brix < ngưỡng hoặc cách ly chưa đủ | Kỹ sư |
| QC_PASSED → ANCHORING | Mọi sự kiện CONFIRMED/SUPERSEDED, có thu hoạch | Nhân viên đóng gói |
| ANCHORING → ACTIVE | Neo Merkle thành công Besu + đủ N confirmations Polygon | Hệ thống |
| ANCHORING → ANCHOR_FAILED | Quá số lần retry cấu hình | Hệ thống |
| ANCHOR_FAILED → ANCHORING | Admin bấm retry | Admin |
| ACTIVE → SHIPPED | Đã xuất kho (điểm đến, xe, số lượng) | Nhân viên kho |
| ACTIVE → RECALLED | Admin nhập lý do, gọi revoke Polygon | Admin |

### 5.2 Trạng thái Sự kiện canh tác (Event)
**Các trạng thái:** PENDING → CONFIRMED / REJECTED / SUPERSEDED

```mermaid
stateDiagram-v2
    [*] --> PENDING : Lưu sự kiện, tính eventHash
    PENDING --> CONFIRMED : Kỹ sư duyệt (tạo EVENT_APPROVED)
    PENDING --> REJECTED : Kỹ sư từ chối
    CONFIRMED --> SUPERSEDED : Đính chính (tạo sự kiện mới amends_event_id)
    SUPERSEDED --> [*] : Lịch sử vẫn hiển thị
    REJECTED --> [*] : Công nhân sửa lại nếu cần
```

### 5.3 Trạng thái Tài khoản (Account)
**Các trạng thái:** ACTIVE → LOCKED (tạm) → ACTIVE (mở khóa) / INACTIVE (vô hiệu hóa)

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : Tạo tài khoản (Super Admin)
    ACTIVE --> LOCKED : Sai mật khẩu quá N lần liên tiếp
    LOCKED --> ACTIVE : Super Admin mở khóa
    ACTIVE --> INACTIVE : Super Admin vô hiệu hóa
    INACTIVE --> [*] : Trạng thái cuối
```

### 5.4 Trạng thái Outbox / Anchor (Blockchain)
**Các trạng thái:** PENDING → CONFIRMED / FAILED

```mermaid
stateDiagram-v2
    [*] --> PENDING : Tạo outbox finalize + anchor
    PENDING --> CONFIRMED : Đủ N confirmations trên Polygon
    PENDING --> FAILED : Quá số lần retry, ANCHOR_FAILED
    FAILED --> PENDING : Admin retry
```

---

## 6. YÊU CẦU PHI CHỨC NĂNG & TÍCH HỢP THỰC TẾ (NON-FUNCTIONAL & INTEGRATIONS)

### 6.1 Tích hợp bên thứ 3

| Dịch vụ | Mục đích | Ghi chú |
|---------|----------|---------|
| Polygon (Amoy → Mainnet) | Public chain, neo Merkle root, revoke khi thu hồi | RPC từ Alchemy/Infura hoặc node công khai dự phòng; link PolygonScan sinh từ txHash |
| Besu | Private chain nội bộ, JSON-RPC giữa container, không mở ra Internet | Neo sự kiện nội bộ trước khi public |
| MinIO (S3) | Lưu ảnh sự kiện, chứng từ PDF, tem QR | Presigned URL cho client |
| Firebase Cloud Messaging hoặc SMTP | Thông báo push/email (lô ACTIVE, ANCHOR_FAILED, ví gas thấp) | FR-AUD-004 |
| Máy in tem | In PDF qua máy in thông thường (giai đoạn đầu); ZPL/CSV cho máy in tem trực tiếp là Could | PCK-004 |

### 6.2 Bảo mật (Security)
- **NFR-SEC-001:** Mọi kết nối dùng TLS 1.2 trở lên, bật HSTS.
- **NFR-SEC-002:** Chống các lỗi OWASP Top 10; quét OWASP ZAP không còn lỗ hổng mức High.
- **NFR-SEC-003:** Khóa ký không nằm trong Git hay ảnh Docker; ví Private và Public tách riêng; ví Public chỉ giữ số dư tối thiểu. Quét bí mật (gitleaks), review mã.
- **NFR-SEC-004:** Phân quyền ở mức đối tượng: công nhân chỉ truy cập lô được giao.
- **NFR-SEC-005:** Giới hạn tần suất cho API công khai và đăng nhập.
- **NFR-PRV-001:** Không đưa PII hay sản lượng lên Public Chain; hợp đồng Public chỉ nhận bytes32.

### 6.3 Audit Log & Anti-tamper
- **FR-AUD-001:** Ghi audit mọi thao tác ghi dữ liệu và đăng nhập: ai, khi nào, đối tượng, IP.
- **FR-AUD-002:** Audit log chỉ thêm, Admin không xóa được.
- **FR-LOG-005:** Sự kiện canh tác bất biến: không có API sửa/xóa, chỉ có thêm.
- **FR-LOG-008:** Đính chính tạo sự kiện mới, cũ đánh dấu SUPERSEDED nhưng vẫn hiển thị.
- Mỗi sự kiện có eventHash, outbox ghi trong cùng transaction, neo lên chain đảm bảo không bị sửa chữa sau khi ghi.

### 6.4 Chống spam / duplicate request
- **FR-LOG-004:** Xử lý idempotent theo clientEventId: gửi lại không tạo sự kiện trùng.
- **FR-LDG-001:** Outbox idempotent theo (batchIdHash, seq).
- **NFR-SEC-005:** Rate limiting cho API công khai và đăng nhập.
- **FR-VER-005:** Giới hạn tần suất tra cứu theo IP.

### 6.5 Hiệu năng (Performance)
| Mã | Mục tiêu | Công cụ đo |
|----|----------|------------|
| NFR-PERF-001 | Trang tra cứu dưới 1,5 giây (p95) trên 4G, dung lượng < 500 KB, ảnh < 150 KB | Lighthouse, WebPageTest |
| NFR-PERF-002 | API ghi sự kiện dưới 500 ms (p95), không chờ chuỗi | k6 |
| NFR-PERF-003 | Lưu → CONFIRMED trên Private Chain dưới 30 giây (p95) | Metric outbox lag |
| NFR-PERF-004 | Kích hoạt → ACTIVE thường dưới 10 phút (phụ thuộc Polygon, N confirmations) | Đo thử trên Amoy |
| NFR-PERF-005 | API công khai chịu 50 req/s, p95 < 1 giây; 50 user nội bộ đồng thời | k6 |
| NFR-PERF-006 | Kích hoạt lô 5.000 đơn vị (Merkle + QR) dưới 60 giây | Test hiệu năng |

### 6.6 Độ tin cậy & Khôi phục (Reliability)
- **NFR-REL-001:** Không mất sự kiện đã trả 201 khi chuỗi lỗi hoặc worker bị tắt giữa chừng.
- **NFR-REL-002:** Sao lưu PostgreSQL hằng ngày, khôi phục thử ít nhất 1 lần trước khi nộp (RPO ≤ 24 giờ, RTO ≤ 4 giờ).
- **NFR-REL-003:** App không mất hàng đợi offline khi bị đóng đột ngột.
- **NFR-AVL-001:** Trang tra cứu sẵn sàng 99% trong tháng chạy thử.

### 6.7 Quan sát & Log (Observability)
- **NFR-OBS-001:** Log có correlationId; metric Prometheus cho outbox lag, anchor lỗi, số dư ví; có cảnh báo Grafana.
- **NFR-OBS-002:** Endpoint health cho API, DB, MinIO, hai chuỗi: /actuator/health.

### 6.8 Bảo trì & Triển khai (Maintainability)
- **NFR-MNT-001:** Test bao phủ ≥ 70% dòng cho tầng domain và application; contract test mọi hàm.
- **NFR-MNT-002:** CI chạy build, test, lint mỗi PR; migration Flyway; OpenAPI tự sinh (GitHub Actions).
- **NFR-MNT-003:** Chuỗi nằm sau port; có bản giả lập trong bộ nhớ để test không cần mạng.
- **NFR-MNT-004:** Có README, runbook triển khai, danh sách ADR.
- **NFR-CMP-002:** Triển khai bằng một lệnh Docker Compose trên Ubuntu 22.04.

### 6.9 Tương thích & UX
- **NFR-CMP-001:** App chạy Android 8.0+; Flutter Web trên Chrome và Edge mới.
- **NFR-USA-001:** Ghi sự kiện chuẩn trong tối đa 5 lần chạm và 60 giây; ưu tiên chọn/quét QR hơn gõ chữ.
- **NFR-USA-002:** Giao diện tiếng Việt; chữ từ 16sp; contraste ≥ 4,5:1 để đọc ngoài nắng.
- **NFR-USA-003:** Trang tra cứu chạy tốt trên màn hình 360px, Chrome và Safari 2 phiên bản gần nhất.

---

## 7. DANH SÁCH USE CASE (TÓM TẮT)

| Mã | Tên | Tác nhân chính | Quan hệ | Ưu tiên |
|----|-----|----------------|---------|---------|
| UC-01 | Đăng nhập, đăng xuất | Mọi người dùng nội bộ | Include bởi mọi UC nội bộ | Must |
| UC-02 | Quản lý người dùng, phân quyền | Admin | - | Must |
| UC-03 | Quản lý nhà màng | Admin, Kỹ sư | - | Must |
| UC-04 | Quản lý giống, chứng nhận | Admin, Kỹ sư | - | Must |
| UC-05 | Tạo lô | Kỹ sư | - | Must |
| UC-06 | Phân công công nhân cho lô | Kỹ sư | - | Should |
| UC-07 | Ghi nhật ký canh tác | Công nhân, Kỹ sư | Include UC-08 | Must |
| UC-08 | Đính kèm ảnh, chứng từ | Công nhân, Kỹ sư | Include bởi UC-07, UC-11 | Must |
| UC-09 | Duyệt nhật ký | Kỹ sư | - | Must |
| UC-10 | Đính chính sự kiện | Kỹ sư | Extend UC-07 | Should |
| UC-11 | Ghi kiểm định chất lượng | Kỹ sư | Include UC-08 | Must |
| UC-12 | Ghi nhận thu hoạch | Kỹ sư, Công nhân | - | Must |
| UC-13 | Kích hoạt lô (khóa dữ liệu) | Nhân viên đóng gói | Include UC-14, UC-23 | Must |
| UC-14 | Sinh và in tem QR | Nhân viên đóng gói | - | Must |
| UC-15 | Xuất kho | Nhân viên kho | - | Should |
| UC-16 | Xác nhận nhận hàng | QC đối tác | - | Could |
| UC-17 | Tra cứu hành trình sản phẩm | Người tiêu dùng | - | Must |
| UC-18 | Xác thực dữ liệu trên blockchain | Người tiêu dùng, QC, Thanh tra | - | Must |
| UC-19 | Thu hồi lô | Admin | - | Should |
| UC-20 | Xem dashboard, báo cáo | Admin, Kỹ sư, Thanh tra | - | Should |
| UC-21 | Xem nhật ký kiểm toán | Admin, Thanh tra | - | Should |
| UC-22 | Đồng bộ dữ liệu offline | Công nhân | Extend UC-07 | Should |
| UC-23 | Neo Merkle root, đối soát chuỗi | Hệ thống (Outbox), Admin | Include bởi UC-13 | Must |

---

**Kết luận:** BRD trên cung cấp đủ chi tiết nghiệp vụ, phân quyền, luồng xử lý (MermaidJS), đặc tả chức năng theo từng module, máy trạng thái, yêu cầu phi chức năng và tích hợp thực tế để đội Dev, QA và PM có thể triển khai ngay mà không cần bổ sung thông tin nghiệp vụ.
