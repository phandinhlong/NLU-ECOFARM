# Thiết kế: QR ký số và xác thực trên app Flutter

- **Ngày:** 2026-11-18
- **Trạng thái:** Draft để chốt trước khi implement
- **Phạm vi:** backend `ecofarm_backend`, app Flutter (chưa có trong repo), trang trace web hiện có
- **Liên quan:** `NLU-ECOFARM-API.yaml`, `PackagingFacadeImpl`, `QrLabelExportService`, `QrCode`, `TraceFacadeImpl`, `AnchorRootCache`, `VerificationServiceImpl`

---

## 0. TL;DR

Mục tiêu không phải là "mã hóa QR bằng một key giấu trong app". Mục tiêu là **chứng minh tem do EcoFarm phát hành** và **dữ liệu hiển thị khớp với dữ liệu đã neo on-chain**.

Chốt mô hình:

1. **Backend giữ private key Ed25519**, ký một payload chuẩn hóa cho từng tem.
2. **App Flutter giữ public key** (không phải secret). App verify chữ ký offline trước khi hiển thị bất cứ dữ liệu gì.
3. QR chứa URL trace + payload + chữ ký. App Links mở app; app verify chữ ký; nếu sai thì báo "QR không hợp lệ" và **không gọi API trace**.
4. Sau khi chữ ký hợp lệ, app gọi backend lấy dữ liệu trace và gọi endpoint verify để backend đọc Merkle root thật từ chain rồi so sánh.
5. Chữ ký chỉ chống **QR giả**. Nó không chống **sao chép tem thật**. Cần thêm cơ chế vận hành/anti-clone (mục 12).

> **Không dùng HMAC/AES với key nằm trong app.** Key trong APK/IPA luôn có thể bị trích xuất; một người trích xuất được key có thể tạo tem giả cho toàn bộ hệ thống. Chữ ký bất đối xứng là primitive đúng: ai cũng verify được, chỉ backend mới ký được.

---

## 1. Hiện trạng trong repo

### 1.1 Luồng hiện tại

```mermaid
flowchart LR
    A[Packer bấm in tem] --> B[GET /api/v1/batches/{id}/qr]
    B --> C{Sinh qr_codes chưa?}
    C -- Chưa --> D[Random 24 ký tự base62]
    D --> E[Lưu qr_codes]
    E --> F[Render QR = frontendBaseUrl + /t/{code}]
    C -- Rồi --> G[Reprint, dùng lại code cũ]
    F --> H[PDF / ZPL / CSV]
    H --> I[In tem]
    I --> J[User quét]
    J --> K[Web /t/{code}]
    K --> L[GET /api/v1/block-chain/public/trace/{code}]
    L --> M[VerificationServiceImpl]
    M --> N[Không đọc chain thật<br/>onChainRoot = computedRoot nếu CONFIRMED]
```

Các file chính:

| Việc | File |
|------|------|
| Sinh code + in tem | `modules/packaging/facade/impl/PackagingFacadeImpl.java`, `modules/packaging/service/QrLabelExportService.java` |
| Entity tem | `infrastructure/persistence/entity/QrCode.java` |
| Trace công khai (bản mới) | `modules/ver/rest/PublicTraceResource.java`, `modules/ver/facade/impl/TraceFacadeImpl.java` |
| Trace công khai (bản web đang dùng) | `modules/blockchain/VerificationResource.java`, `infrastructure/service/impl/VerificationServiceImpl.java` |
| Cache root on-chain | `modules/ver/cache/AnchorRootCache.java` |
| Anchor/Merkle | `modules/packaging/facade/impl/PackagingFacadeImpl.java`, `modules/packaging/service/MerkleTreeService.java` |

### 1.2 Bốn vấn đề phải xử lý trước khi thêm chữ ký

#### Vấn đề 1 — Web đang dùng endpoint verify "giả"

Frontend web gọi:

```ts
// ecofarm_frontend/src/api/services/batch.service.ts
axios.get(`${API_V1}/block-chain/public/trace/${code}`)
axios.post(`${API_V1}/block-chain/public/trace/${code}/verify`)
```

Endpoint này đi vào `VerificationServiceImpl.verifyTrace()`:

```java
String onChainRoot = "CONFIRMED".equals(anchor.getStatus()) ? computedRoot : null;
```

Nghĩa là **không hề đọc chain**. Nó chỉ kiểm tra anchor trong DB có status `CONFIRMED` rồi trả về chính root tính từ DB. Kết quả `MATCH` hiện tại không chứng minh được gì về blockchain.

Trong khi đó bản đọc chain thật nằm ở `TraceFacadeImpl.doVerify()` và được expose ở `/public/trace/{code}/verify` (JAX-RS application `/public`), nhưng web **không gọi bản này**.

**Việc phải làm:** hợp nhất về một implementation duy nhất (`TraceFacadeImpl`), sửa web gọi đúng endpoint, xóa/không dùng `VerificationServiceImpl` cho public trace.

#### Vấn đề 2 — Cache root on-chain bị sai key

```java
// TraceFacadeImpl.doVerify()
String cacheKey = chainId + ":" + anchor.getContractAddress();
String onChainRoot = anchorRootCache.get(cacheKey);
```

Tất cả các lô dùng chung một contract address → **lô B có thể nhận root của lô A** trong vòng TTL 300 giây. Hậu quả:

- Lô A verify sai → `MISMATCH` giả.
- Hoặc tệ hơn: một root bất kỳ được cache có thể làm lô khác `MATCH` giả nếu root trùng.
- Cache không phân biệt snapshot, không phân biệt batch.

**Việc phải làm:**

```java
String cacheKey = chainId + ":" + contractAddress + ":" + batchIdHash + ":" + snapshotId;
// hoặc tối thiểu: chainId + ":" + contractAddress + ":" + snapshot.getMerkleRoot()
```

Phải sửa **trước** khi app hiển thị kết quả blockchain, nếu không app sẽ hiển thị sai.

#### Vấn đề 3 — Tem không nằm trong Merkle root

`activateBatch()` dựng Merkle tree từ **cultivation events** rồi anchor. Tem QR được sinh **sau đó**, ở lần in đầu tiên (`existingCount == 0`). Vì vậy:

- Chain chứng minh nhật ký canh tác của lô.
- Chain **không** chứng minh tem số 42 thuộc lô đó.
- Chữ ký backend là thứ duy nhất liên kết tem với lô.

Điều này chấp nhận được ở giai đoạn 1 nếu private key được bảo vệ tốt, nhưng cần nói rõ trong UI: "dữ liệu lô khớp blockchain", không phải "từng tem đã được ghi on-chain". Giai đoạn 2 có thể anchor **label manifest** (mục 7.7).

#### Vấn đề 4 — Trace đang trộn dữ liệu live với dữ liệu đã anchor

`TraceFacadeImpl` dựng lại root từ **events hiện tại trong DB**, trong khi snapshot đã lưu `leavesJson`. Nếu event bị sửa/xóa, root lệch → `MISMATCH` (tốt, phát hiện tamper). Nhưng nếu có event hợp lệ được thêm sau khi anchor, tem cũ cũng bị `MISMATCH` dù không có tấn công. Cần chốt invariant: **sau khi lô `ACTIVE`, không thêm/sửa event canh tác**; mọi thay đổi phải là sự kiện mới + anchor mới. Hoặc đọc timeline từ snapshot leaves thay vì events live.

---

## 2. Mục tiêu / phi mục tiêu

### 2.1 Mục tiêu

- QR giả (do người không có private key tạo) **không thể** làm app hiển thị trace hợp lệ.
- QR thật bị sửa payload (đổi code, đổi batch, đổi root, đổi serial) **không thể** verify.
- App phát hiện được tem thuộc lô đã bị thu hồi (`RECALLED`).
- Kết quả "xác thực" phải dựa trên **root thật đọc từ chain**, không dựa vào status trong DB.
- Key rotation không làm chết tem cũ.
- Tem cũ chưa ký vẫn tra cứu được nhưng hiển thị rõ là "chưa ký số".
- Không lộ private key trong app, repo, log, hay file cấu hình commit.

### 2.2 Phi mục tiêu

- Không chống được việc **sao chép vật lý** tem thật (clone). Xem mục 12.
- Không đưa toàn bộ dữ liệu canh tác lên chain (chi phí, privacy).
- Không thay thế chứng nhận VietGAP hay kiểm định của cơ quan chức năng.
- Không xác thực được "nông sản có đúng là trồng ở nhà kính đó không" — chain chỉ bảo vệ dữ liệu **sau khi được ghi vào hệ thống**.

### 2.3 Anti-goals

- Không nhúng symmetric secret vào app.
- Không ký lại tem mỗi lần reprint (làm đổi nội dung QR của tem cũ).
- Không trả `MATCH` khi chưa đọc được root on-chain.
- Không hiển thị dữ liệu trace trước khi verify chữ ký.

---

## 3. Nguyên tắc bảo mật: chữ ký số, không phải mã hóa đối xứng

### 3.1 Vì sao "app giữ key, bên gửi mã hóa bằng key đó" là sai

Kịch bản hay nghĩ tới:

> Backend và app dùng chung một key. Backend mã hóa/khởi tạo QR bằng key đó. App có key đó nên giải mã được. QR giả không có key nên app không giải mã được.

Vấn đề:

1. **Key nằm trong app = key công khai.** APK có thể bị unzip, decompile, hook Frida, dump memory. Chỉ cần một người lấy được key là có thể tạo QR hợp lệ cho mọi sản phẩm.
2. **Mã hóa đối xứng không chứng minh nguồn gốc.** Bất kỳ ai có key đều tạo được ciphertext hợp lệ. App không biết ai đã tạo.
3. **Key rotation cực khó.** Đổi key phải phát hành app mới; tem cũ và app cũ lệch nhau.
4. **Không audit được.** Không có chữ ký per-label để đối chiếu.

### 3.2 Mô hình đúng

```text
Backend:  private key (chỉ backend/KMS biết)  ──sign(payload)──>  QR chứa payload + signature
App:      public key (công khai, nhúng trong app) ──verify(payload, signature)──> đúng/sai
Người lạ: có public key nhưng không tạo được signature mới
```

- **Private key** chỉ nằm ở backend hoặc KMS/HSM.
- **Public key** nhúng trong app, có thể công khai trên JWKS. Lộ public key không sao.
- Chữ ký chứng minh: "payload này do người giữ private key của EcoFarm tạo ra".
- Chữ ký **không** chứng minh: "tem vật lý này là tem duy nhất". Đó là bài toán anti-clone.

### 3.3 Chọn thuật toán

| Tiêu chí | Ed25519 | ES256 (ECDSA P-256) |
|----------|---------|---------------------|
| Độ dài chữ ký | 64 byte cố định | ~70-72 byte DER, hoặc 64 byte raw |
| Canonical/encoding | Đơn giản, không malleable | Dễ sai DER vs raw R\|\|S |
| Java 17 | Hỗ trợ sẵn (`Ed25519`) | Hỗ trợ sẵn |
| Dart | `cryptography` hỗ trợ tốt | Hỗ trợ, nhưng cần thống nhất format |
| Cloud KMS/HSM | Không phổ biến bằng | Rất phổ biến (AWS/GCP KMS) |
| WebCrypto | Hạn chế | Phổ biến |

**Khuyến nghị giai đoạn 1: Ed25519.** Đơn giản, chữ ký cố định 64 byte, ít lỗi cross-language. Nếu bắt buộc dùng AWS/GCP KMS mà KMS không hỗ trợ Ed25519, chuyển sang ES256 và **chốt ngay format chữ ký raw 64 byte (JOSE)** ngay từ đầu, không đổi giữa đường.

---

## 4. Các phương án

### Phương án A — HMAC-SHA256 với secret trong app

- QR chứa `code + HMAC(code, secret)`.
- App giữ secret, verify HMAC.

**Ưu:** đơn giản, QR ngắn.
**Nhược:** secret trích xuất được; một người lộ key tạo được tem giả toàn hệ thống; không có key rotation an toàn; không audit được ai ký.
**Kết luận:** loại.

### Phương án B — Ed25519 + verify online (khuyến nghị)

- QR chứa payload chuẩn hóa + chữ ký Ed25519.
- App verify chữ ký offline bằng public key nhúng sẵn.
- App gọi backend lấy trace + gọi verify để đối chiếu root on-chain.
- Backend là nguồn dữ liệu; chain là nguồn root.

**Ưu:** QR nhỏ (~280-320 ký tự), đơn giản, phù hợp tem giấy, phát hiện QR giả ngay cả khi offline, backend không phải chịu mọi lần quét để verify chữ ký.
**Nhược:** muốn xác nhận on-chain phải có mạng; app tin backend ở bước đọc chain (trừ khi app tự gọi RPC).
**Kết luận:** chọn cho giai đoạn 1.

### Phương án C — Self-contained offline proof

- QR chứa toàn bộ proof bundle: payload + Merkle proof + anchor info + chữ ký.
- App verify chữ ký, verify Merkle proof, và kiểm tra anchor (qua RPC hoặc checkpoint tin cậy) mà không cần backend.

**Ưu:** hoạt động offline hoàn toàn; ít tin backend.
**Nhược:** QR rất lớn (Merkle proof 17-20 nhánh × 32 byte + metadata = 700-1000+ byte), in trên tem nhỏ khó; app phức tạp; vẫn cần dữ liệu sự kiện để hiển thị timeline.
**Kết luận:** để giai đoạn 3, chỉ làm nếu thực sự cần offline ở vùng không có mạng.

### Phương án D — Ghi từng tem lên chain

- Mỗi tem là một transaction hoặc một leaf riêng.

**Ưu:** đảm bảo cấp tem mạnh nhất.
**Nhược:** chi phí gas khổng lồ (100.000 tem/lô), chậm, không thực tế trên Polygon.
**Kết luận:** loại. Thay bằng **label manifest Merkle root** (mục 7.7), chỉ anchor một root cho cả lô tem.

---

## 5. Kiến trúc tổng thể

```mermaid
flowchart TB
    subgraph Backend
        A[PackagingFacade] --> B["QrSigningService<br/>(interface) + Impl"]
        B --> C[Private Key<br/>KMS/HSM/env]
        B --> D[(qr_codes<br/>payload + signature)]
        E[TraceFacade] --> F[(PostgreSQL)]
        E --> G[PolygonClient / BesuClient]
        H[QrSigningKeyRegistry<br/>(interface) + Impl] --> I[(env/.env<br/>public keys)]
    end

    subgraph Chain
        G --> J[BlockchainAnchoring<br/>getMerkleRoot batchIdHash]
    end

    subgraph Flutter App
        K[Scanner / App Link] --> L[Parse EF1 token]
        L --> M{Verify Ed25519<br/>public key nhúng}
        M -- Sai --> N[QR không hợp lệ<br/>không gọi API]
        M -- Đúng --> O[GET /public/trace/code]
        O --> P[So khớp payload + root]
        P --> Q[POST /public/trace/code/verify]
        Q --> R[Hiển thị kết quả<br/>+ assurance level]
    end

    D --> O
    E --> Q
```

---

## 6. Đặc tả QR token v1

### 6.1 Định dạng

QR chứa URL:

```text
https://trace.ecofarm.vn/t/{code}?p={payload_b64url}&s={signature_b64url}
```

Trong đó:

- `code`: 24 ký tự base62, giữ nguyên như hiện tại.
- `p`: base64url(không padding) của **payload string** bên dưới.
- `s`: base64url(không padding) của **64 byte chữ ký Ed25519** trên đúng bytes UTF-8 của payload string.

Payload string (canonical, phân tách bằng `|`):

```text
EF1|1|{kid}|{code}|{batchCode}|{serial}|{root_b64url}|{iat}
```

| Trường | Ý nghĩa | Ràng buộc |
|--------|---------|-----------|
| `EF1` | Magic + phiên bản format | Cố định |
| `1` | Version payload | `1` |
| `kid` | Key ID đã ký | `[a-z0-9-]{1,32}` |
| `code` | Mã tem | `[0-9A-Za-z]{24}` |
| `batchCode` | Mã lô | 1–64 ký tự in được, không chứa `\|` hoặc ký tự điều khiển |
| `serial` | Số thứ tự tem trong package | Số nguyên ≥ 1 |
| `root_b64url` | Merkle root của snapshot (32 byte thô) | base64url, 43 ký tự |
| `iat` | Thời điểm ký (Unix seconds) | Số nguyên dương |

**Quy tắc canonical:**

- Luôn dùng đúng thứ tự trường, đúng separator `|`, không thêm khoảng trắng quanh separator.
- `root` lưu dạng base64url của **32 byte thô**, không phải hex. Backend convert từ hex hiện có.
- Chữ ký ký trên **payload string**, không ký trên URL, không ký trên JSON đã serialize lại.
- App **không được** parse rồi build lại payload trước khi verify. Phải verify trên đúng chuỗi bytes nhận được từ `p`.
- Mọi trường phải validate charset trước khi đưa vào canonical string để tránh injection separator.
- `batchCode` do `BatchFacadeImpl` sinh từ mã nhà màng (tối đa 32 ký tự) nên có thể dài hơn 32; vì vậy trường này chỉ bị giới hạn độ dài và cấm `|`/ký tự điều khiển, không ép `[A-Za-z0-9-]`.

### 6.2 Ví dụ

Payload:

```text
EF1|1|qr-2026-01|7fK2mQ9xLp4TzR8sVn1BcY6d|BATCH-2026-001|42|q83N7mR2xLp9TzR8sVn1BcY6dK4hJ2fW5aE7uP0oI3yU|1793250000
```

QR URL:

```text
https://trace.ecofarm.vn/t/7fK2mQ9xLp4TzR8sVn1BcY6d?p=RUYxfDF8cXItMjAyNi0wMXw3ZksybVE5eExwNFR6UjhzVm4xQmNZNmR8QkFUQ0gtMjAyNi0wMDF8NDJ8cTgzTjdtUjJ4THA5VHpSOHNWbjFCY1k2ZEs0aEoyZlc1YUU3dVAwb0kzeVU&s=5Kd8...86 ký tự...
```

> URL thực tế dài khoảng 280-330 ký tự. Với QR phiên bản 11-13, mức sửa lỗi M/Q, in ở kích thước tối thiểu **30×30 mm** (khuyến nghị 35×35 mm) là đọc được bằng camera điện thoại. Nếu tem hiện tại đang in 95 pt (~33 mm), cần kiểm tra lại với máy in thực tế và tăng lên nếu cần.

### 6.3 Kích thước

| Thành phần | Kích thước |
|------------|-----------|
| Payload string | ~110-120 byte |
| `p` base64url | ~150-160 ký tự |
| `s` base64url | 86 ký tự |
| URL prefix + code | ~45 ký tự |
| **Tổng** | **~290-300 ký tự** |

Nếu cần giảm thêm:

- Bỏ `batchCode` khỏi payload, chỉ giữ `code` + `root` (app lấy batch từ API). Nhưng như vậy payload không tự bind batch khi offline; chỉ nên làm nếu QR quá dày.
- Dùng CBOR/binary thay vì chuỗi: giảm ~30%, nhưng tăng độ phức tạp và khó debug.
- Không dùng JWT: header + JSON key làm tăng kích thước và dễ sai canonical.

### 6.4 Vì sao có `root` trong payload

- Bind tem với **đúng snapshot** đã anchor, không chỉ với batch code.
- Nếu ai đó sửa `batchCode` hoặc `root` trong payload, chữ ký sai ngay.
- Backend verify phải tìm snapshot theo `(batchId, root)`, không chỉ lấy snapshot mới nhất. Nếu lô được anchor lại, tem cũ vẫn verify được với root cũ (và phải cảnh báo nếu có root mới hơn).
- Nếu không có `root`, kẻ tấn công có thể dùng một chữ ký hợp lệ của tem lô A và ghép với dữ liệu lô B nếu backend/API bị lỗi.

### 6.5 Những gì **không** đưa vào QR

- Không đưa tên nông dân, số điện thoại, địa chỉ, dữ liệu cá nhân.
- Không đưa private key, API key, hay secret.
- Không đưa toàn bộ timeline (QR quá lớn; timeline lấy từ API).
- Không đưa `exp` mặc định cho tem giấy (tem không nên hết hạn theo thời gian). Nếu cần dynamic QR, định nghĩa version 2 có `exp` + `nonce`.

---

## 7. Backend

### 7.1 Quản lý khóa

#### Sinh khóa

```bash
# Private key Ed25519 (PKCS#8, PEM)
openssl genpkey -algorithm ED25519 -out qr-signing-2026-01.pem

# Public key
openssl pkey -in qr-signing-2026-01.pem -pubout -out qr-signing-2026-01.pub.pem

# Dạng base64 để đưa vào env/KMS (không commit)
openssl pkey -in qr-signing-2026-01.pem -outform DER | base64 -w0
```

#### Cấu hình

```properties
# Không commit giá trị thật
nlu.eco.farm.qr.signing.active-kid=qr-2026-01
nlu.eco.farm.qr.signing.private-key-b64=${QR_SIGNING_PRIVATE_KEY_B64}
nlu.eco.farm.qr.signing.algorithm=Ed25519
nlu.eco.farm.qr.verify.allowed-clock-skew-seconds=300
```

#### Lưu trữ

| Môi trường | Cách lưu private key |
|------------|----------------------|
| Dev | `.env` không commit, file quyền `600` |
| Staging/Prod | KMS/HSM (Vault Transit, AWS KMS, GCP KMS) hoặc secret manager |
| Tuyệt đối không | Repo, APK/IPA, DB, log, PDF, email |

Nếu dùng KMS:

- KMS sign API nhận payload, trả signature.
- Backend không bao giờ đọc private key thô.
- Nếu KMS không hỗ trợ Ed25519 → dùng ES256, chốt format raw 64 byte.

#### Cấu hình key (v1)

v1 không lưu private key trong DB. `QrSigningKeyRegistryImpl` đọc key từ environment/.env:

| Biến | Ý nghĩa |
|------|---------|
| `QR_SIGNING_KID` | `kid` đang dùng để ký tem mới |
| `QR_SIGNING_PRIVATE_KEY_B64` | Private key Ed25519 dạng PKCS#8 DER, base64 |
| `QR_SIGNING_PUBLIC_KEY_B64` | Public key Ed25519 dạng SPKI DER, base64 |
| `QR_SIGNING_PUBLIC_KEYS` | Danh sách `kid:publicKeyBase64Url,...` cho tem cũ |

- Key trong `QR_SIGNING_KID` có trạng thái `ACTIVE`; các key còn lại trong
  `QR_SIGNING_PUBLIC_KEYS` là `RETIRED` và vẫn verify tem cũ.
- `GET /public/qr/keys` trả public key thô 32 byte dạng base64url (không trả private key).
- Key bị lộ: xoá khỏi `QR_SIGNING_PUBLIC_KEYS`; app sẽ báo `UNKNOWN_KEY` cho tem ký bằng key đó.
- Rotation: thêm public key mới vào app và `QR_SIGNING_PUBLIC_KEYS` trước, sau đó mới đổi
  `QR_SIGNING_KID` + private key.

> **Quan trọng:** không được từ chối tem cũ chỉ vì key đã `RETIRED`. Tem giấy có thể tồn tại 3-5 năm. Chỉ key bị thu hồi/không còn trong registry mới bị từ chối.

#### Rotation

```mermaid
sequenceDiagram
    participant Dev as Backend team
    participant App as App release
    participant CFG as env/.env + secret manager
    participant QR as Tem mới

    Dev->>CFG: thêm public key mới vào QR_SIGNING_PUBLIC_KEYS
    Dev->>App: phát hành app chứa public key mới
    Note over App: chờ tỷ lệ update đủ cao (ví dụ 95%)
    Dev->>CFG: đổi QR_SIGNING_KID + private key mới
    Dev->>QR: tem mới ký bằng key mới
    Note over CFG: key cũ vẫn RETIRED, verify tem cũ
    Dev->>CFG: xoá public key nếu bị lộ
```

App phải nhúng **ít nhất 2 public key** (current + next) ngay từ bản đầu tiên để rotation không cần update gấp. Nếu app chỉ có 1 key, mọi tem ký bằng key mới sẽ báo `UNKNOWN_KEY` cho đến khi user update.

### 7.2 Thay đổi DB

```sql
ALTER TABLE qr_codes
    ADD COLUMN signing_kid     VARCHAR(32),
    ADD COLUMN signed_payload  TEXT,
    ADD COLUMN signature       TEXT,
    ADD COLUMN signed_at       BIGINT,
    ADD COLUMN signature_alg   VARCHAR(16);

CREATE INDEX idx_qr_codes_kid ON qr_codes(signing_kid);

-- Để verify tem cũ sau khi re-anchor
CREATE INDEX idx_merkle_snapshots_batch_root
    ON merkle_snapshots(batch_id, merkle_root);

ALTER TABLE qr_codes
    ADD CONSTRAINT chk_qr_signature_pair
    CHECK (
        (signature IS NULL AND signed_payload IS NULL AND signing_kid IS NULL)
        OR
        (signature IS NOT NULL AND signed_payload IS NOT NULL AND signing_kid IS NOT NULL)
    );
```

- Tem cũ: `signature IS NULL` → app hiển thị `LEGACY_UNSIGNED`.
- Tem mới: lưu **nguyên payload string + signature** đã ký. Reprint dùng lại đúng cặp này, không ký lại.
- `signed_at` là thời điểm ký, khác `printed_at` (có thể reprint nhiều lần).

### 7.3 Sinh và ký tem

Sửa `PackagingFacadeImpl.generateSerialBatch()`:

```java
private List<QrCode> generateSerialBatch(PackageEntity pkg, int fromSerial, int toSerial,
                                         String status, long now) {
    Batch batch = pkg.getBatch();
    // findByBatchId() hiện trả snapshot mới nhất (order by id desc)
    MerkleSnapshot snapshot = snapshotRepository.findByBatchId(batch.getId());
    if (snapshot == null || snapshot.getMerkleRoot() == null) {
        throw new ConflictException(ErrorCode.SNAPSHOT_NOT_FOUND,
                List.of("Không có Merkle snapshot để ký tem"));
    }

    List<QrCode> created = new ArrayList<>();
    for (int serial = fromSerial; serial <= toSerial; serial++) {
        String code;
        do {
            code = qrLabelExportService.generateRandomCode();
        } while (qrCodeRepository.existsByCode(code));

        SignedQr signed = qrSigningService.sign(
                code,
                batch.getBatchCode(),
                serial,
                snapshot.getMerkleRoot(),
                Instant.now().getEpochSecond()
        );

        QrCode qr = new QrCode();
        qr.setPkg(pkg);
        qr.setCode(code);
        qr.setSerial(serial);
        qr.setStatus(status);
        qr.setPrintedAt("PRINTED".equals(status) ? now : null);
        qr.setScanCount(0);
        qr.setReprintCount(0);
        qr.setSigningKid(signed.kid());
        qr.setSignedPayload(signed.payload());
        qr.setSignature(signed.signature());
        qr.setSignedAt(signed.signedAt());
        qr.setSignatureAlg("Ed25519");
        qrCodeRepository.persist(qr);
        created.add(qr);
    }
    return created;
}
```

`QrSigningService` (interface) và `QrSigningServiceImpl`:

```java
public interface QrSigningService {

    record SignedQr(String kid, String alg, String payload, String signature, long signedAt) {}

    SignedQr sign(String code, String batchCode, int serial, String rootHex,
                  long iatEpochSeconds);
    boolean knowsKey(String kid);
    boolean verify(String kid, String payload, String signatureBase64Url);
}
```

`QrSigningServiceImpl` (`@ApplicationScoped`) inject `QrTokenCodec` + `QrSigningKeyRegistry`:

```java
@ApplicationScoped
public class QrSigningServiceImpl implements QrSigningService {

    @Inject private QrTokenCodec codec;
    @Inject private QrSigningKeyRegistry keyRegistry;

    @Override
    public SignedQr sign(String code, String batchCode, int serial,
                         String rootHex, long iatEpochSeconds) {
        QrSigningKeyRegistry.SigningKey key = keyRegistry.activeKey();
        String payload = codec.buildPayload(key.kid(), code, batchCode, serial,
                rootHex, iatEpochSeconds);
        byte[] signature = codec.sign(key.privateKey(), payload);
        return new SignedQr(key.kid(), QrTokenCodec.ALGORITHM, payload,
                codec.base64Url(signature), iatEpochSeconds);
    }
}
```

`QrSigningKeyRegistry` (interface) + `QrSigningKeyRegistryImpl`:

```java
public interface QrSigningKeyRegistry {

    record SigningKey(String kid, PrivateKey privateKey, PublicKey publicKey) {}
    record PublicKeyInfo(String kid, String alg, String publicKey, String status) {}

    SigningKey activeKey();
    Optional<PublicKey> findPublicKey(String kid);
    List<PublicKeyInfo> publicKeys();
    String activeKid();
}
```

Implementation đọc key từ `QR_SIGNING_*` trong env/.env, trả public key thô 32 byte
base64url cho `/public/qr/keys`; private key không bao giờ được trả ra ngoài.

**Không ký lại khi reprint.** `QrLabelExportService` chỉ đọc `signedPayload` + `signature` từ entity và render URL:

```java
public String buildTraceUrl(String frontendBaseUrl, QrCode qr) {
    if (qr.getSignedPayload() == null || qr.getSignature() == null) {
        // tem cũ chưa ký: vẫn giữ URL cũ để tra cứu
        return base + "/t/" + qr.getCode();
    }
    String p = base64UrlUtf8(qr.getSignedPayload());
    return base + "/t/" + qr.getCode() + "?p=" + p + "&s=" + qr.getSignature();
}
```

### 7.4 API

#### 7.4.1 `GET /public/trace/{code}` — bổ sung block `authenticity`

Response (rút gọn):

```json
{
  "code": "7fK2mQ9xLp4TzR8sVn1BcY6d",
  "batch": {
    "batchCode": "BATCH-2026-001",
    "status": "ACTIVE",
    "varietyName": "Dưa lưới",
    "greenhouseCode": "GH-01",
    "sowDate": "2026-09-01"
  },
  "timeline": [],
  "blockchain": {
    "anchored": true,
    "status": "VERIFIED",
    "chain": "Polygon Amoy",
    "merkleRoot": "0x9f2c...",
    "txHash": "0xabc...",
    "anchoredAt": 1793250000000,
    "explorerUrl": "https://amoy.polygonscan.com/tx/0xabc..."
  },
  "authenticity": {
    "status": "SIGNED",
    "alg": "Ed25519",
    "kid": "qr-2026-01",
    "payload": "EF1|1|qr-2026-01|7fK2...|BATCH-2026-001|42|q83...|1793250000",
    "signature": "5Kd8...",
    "signedAt": 1793250000
  },
  "scanInfo": {
    "scanCount": 12,
    "suspicious": false,
    "warningMessage": null
  }
}
```

- `authenticity.payload` phải **byte-identical** với payload trong QR. App so sánh chuỗi và từ chối nếu khác.
- Tem cũ: `authenticity.status = "LEGACY_UNSIGNED"`, các trường còn lại `null`.
- Không trả private key, không trả toàn bộ public key ring trong response này.

#### 7.4.2 `POST /public/trace/{code}/verify` — verify thật

Request: không body (giữ như hiện tại) hoặc `{ "payload": "...", "signature": "..." }` nếu muốn server verify lại token. Khuyến nghị nhận body optional để web fallback dùng.

Response:

```json
{
  "result": "MATCH",
  "signature": "VALID",
  "computedRoot": "0x9f2c...",
  "storedRoot": "0x9f2c...",
  "onChainRoot": "0x9f2c...",
  "chain": "Polygon Amoy",
  "chainId": 80002,
  "contractAddress": "0x1234...",
  "txHash": "0xabc...",
  "blockNumber": 12345678,
  "confirmations": 34,
  "anchoredAt": 1793250000000,
  "explorerUrl": "https://amoy.polygonscan.com/tx/0xabc...",
  "recalled": false,
  "checkedAt": 1793250100000,
  "message": "Dữ liệu khớp với root trên Polygon Amoy — xác thực thành công"
}
```

Các giá trị `result`: `MATCH`, `MISMATCH`, `UNAVAILABLE`, `NOT_FOUND`, `RECALLED`, `SIGNATURE_INVALID`, `UNKNOWN_KEY`, `STALE`.

Thứ tự verify ở backend:

1. Tìm `qr_codes` theo `code`.
2. Nếu có `signed_payload` + `signature`: verify chữ ký bằng public key của `kid` (defense in depth; app đã verify).
3. Decode payload; đảm bảo `code`, `batchCode`, `serial` khớp DB.
4. Tìm snapshot theo `(batchId, root trong payload)`, **không chỉ snapshot mới nhất**.
5. Dựng lại Merkle root từ dữ liệu của snapshot (leaves/events) và so với `storedRoot`.
6. Chọn anchor của đúng snapshot đó; ưu tiên chain public đã `CONFIRMED`; kiểm tra `confirmations >= requiredConfirmations`.
7. Đọc `eth_getTransactionByHash.input` của anchor (self-transfer chứa JSON `merkleRoot`); nếu không có và anchor có `contractAddress` thì fallback contract `getMerkleRoot(batchIdHash)`; so `onChainRoot` với `computedRoot`.
8. Kiểm tra recall của batch.
9. Trả kết quả. Chỉ `MATCH` khi tất cả các bước trên đều đúng; không được "đoán" root.

#### 7.4.3 `GET /public/qr/keys`

```json
{
  "keys": [
    {
      "kid": "qr-dev-01",
      "alg": "Ed25519",
      "publicKey": "base64url-32-byte",
      "status": "ACTIVE"
    }
  ]
}
```

- Public, cache `Cache-Control: public, max-age=3600`.
- App có thể refresh keyring khi online; nhưng **luôn có ít nhất 1 key nhúng sẵn** để hoạt động offline và khi mới cài.
- v1 trả `ACTIVE` cho key đang ký và `RETIRED` cho key cũ còn trong registry. Chưa có `revokedKids`: key bị lộ được xoá khỏi registry và app báo `UNKNOWN_KEY` cho tem ký bằng key đó.

#### 7.4.4 `POST /public/qr/verify` — cho web fallback

```json
{
  "url": "https://trace.ecofarm.vn/t/...?p=...&s=..."
}
```

Response: `signatureValid`, `reason`, `code`, `trace`, `verification`. Dùng cho trang web khi user quét bằng camera thường (không có app). Rate limit theo IP.

### 7.5 Endpoint nào dùng implementation nào

Hiện tại có hai đường:

| Đường | Implementation | Đọc chain thật? | Dùng cho |
|-------|----------------|-----------------|----------|
| `/api/v1/block-chain/public/trace/...` | `VerificationServiceImpl` | **Không** | Web hiện tại (phải bỏ) |
| `/public/trace/...` | `TraceFacadeImpl` | **Có** | App + web mới |

**Việc phải làm:**

- Chuyển web sang gọi `/public/trace/...` (hoặc expose alias `/api/v1/public/trace/...` trỏ cùng implementation).
- Xóa `VerificationServiceImpl.verifyTrace()` hoặc đánh dấu `@Deprecated` và không cho route nào dùng.
- Giữ một nguồn logic duy nhất để tránh "hai kết quả verify khác nhau".

### 7.6 Sửa `TraceFacadeImpl`

#### Cache key

```java
String batchIdHash = Hash.sha3String(batchKey(data));
String cacheKey = chainId + ":" + anchor.getContractAddress()
        + ":" + batchIdHash + ":" + anchor.getSnapshotId();
```

#### Chọn anchor

- Ưu tiên anchor `CONFIRMED` trên chain public (Polygon) vì đây là bằng chứng công khai.
- Nếu chưa có public, fallback private chain (Besu) và ghi rõ `chain` trong response.
- Không dùng `anchors.get(0)` nếu không đảm bảo thứ tự; sort theo `anchoredAt` giảm dần, ưu tiên public.
- Kiểm tra `confirmations` trước khi trả `MATCH`.

#### Snapshot theo root

```java
MerkleSnapshot snapshot = snapshotRepository
        .findByBatchIdAndMerkleRoot(batchId, rootFromPayload);
if (snapshot == null) {
    return STALE / MISMATCH; // tem không khớp snapshot nào
}
```

#### Root mismatch do dữ liệu live

- Nếu `computedRoot != storedRoot` → `MISMATCH` (dữ liệu DB đã bị sửa).
- Nếu `storedRoot` không bằng root trong token → `MISMATCH` (tem bị ghép).
- Không được tự động "lấy snapshot mới nhất" cho tem cũ.

#### Không dùng `VerificationServiceImpl`

Xóa logic:

```java
String onChainRoot = "CONFIRMED".equals(anchor.getStatus()) ? computedRoot : null;
```

Đây là lỗi nghiêm trọng: nó biến "có anchor confirmed trong DB" thành "đã đọc chain và khớp".

### 7.7 Giai đoạn 2: anchor label manifest (khuyến nghị nếu cần đảm bảo cấp tem)

Vì tem được sinh sau khi anchor, hiện tại chain không chứng minh từng tem. Có thể bổ sung mà không phá v1:

1. Khi in tem lần đầu, sinh codes như hiện tại.
2. Tạo **label manifest**:
   - Leaf: `keccak256("LABEL" | code | serial | batchCode | packageCode)`.
   - Manifest root = Merkle root của tất cả leaves.
   - Lưu `label_manifest_root`, `label_count`, `manifest_id`.
3. Anchor manifest root:
   - Private chain ngay (nhanh, rẻ).
   - Public chain định kỳ (ví dụ mỗi ngày gộp nhiều manifest vào một root).
4. QR v1 có thể thêm trường optional `lm` (base64url manifest root) ở cuối payload. Nếu có `lm`:
   - App gọi `/public/trace/{code}/proof` để lấy Merkle proof của tem.
   - App verify proof → `lm`.
   - App gọi verify để đối chiếu `lm` với root on-chain.
   - UI hiển thị mức đảm bảo cao hơn: "Tem nằm trong danh sách đã neo".
5. Nếu không có `lm`, UI chỉ hiển thị "chữ ký hợp lệ + dữ liệu lô khớp chain".

Việc này giải quyết đúng câu "đảm bảo tính đúng đắn của blockchain" ở cấp tem, nhưng là scope lớn hơn. Nên chốt với stakeholder trước khi in tem hàng loạt, vì đổi format sau sẽ phải in lại tem.

### 7.8 Tem cũ / reprint

- Tem đã in trước khi triển khai: `signed_payload = NULL` → app hiển thị `LEGACY_UNSIGNED` (màu vàng), vẫn cho xem trace và verify chain, nhưng ghi rõ "tem chưa được ký số".
- Reprint tem mới: dùng lại đúng `signed_payload` + `signature` đã lưu.
- Nếu cần đổi format/key: phải in tem mới với code mới hoặc chấp nhận tem cũ dùng key cũ (vẫn verify được nếu key còn trong registry, kể cả `RETIRED`; key bị xoá khỏi registry → `UNKNOWN_KEY`).
- Không bao giờ tái sử dụng `code` đã in cho tem khác.

### 7.9 Bảo mật vận hành

- Private key không nằm trong Git; thêm pattern vào `.gitignore`/secret scanner.
- Log không in payload đầy đủ? Payload là dữ liệu công khai, nhưng không cần log signature/private key.
- Audit log cho `QR_GENERATED`, `QR_REPRINT` (đã có); `QR_SIGNING_KEY_ROTATED`, `QR_SIGNING_KEY_REVOKED` khi triển khai rotation/KMS.
- Giới hạn quyền đọc file `.env`/secret manager (chỉ app server).
- Rate limit `/public/qr/verify` và `/public/trace/*/verify` theo IP (đã có `RateLimitFilter` cho public app; kiểm tra áp dụng cho endpoint mới).
- Có alert khi verify fail tăng bất thường (có thể là tấn công hoặc key sai).
- Backup private key theo quy trình KMS; nếu mất key, không thể ký tem mới (tem cũ vẫn verify bằng public key).

---

## 8. Flutter app

### 8.1 Packages đề xuất

```yaml
dependencies:
  mobile_scanner: ^6.0.0        # quét QR trong app
  app_links: ^6.0.0             # nhận App Link / Universal Link
  cryptography: ^2.7.0          # Ed25519 verify
  dio: ^5.0.0                   # HTTP + certificate pinning
  go_router: ^14.0.0            # deep link routing
  freezed_annotation: ^2.4.0    # model bất biến (optional)
```

- `mobile_scanner` cho màn hình quét trong app.
- `app_links` cho trường hợp user quét bằng camera hệ thống rồi mở app.
- `cryptography` hỗ trợ Ed25519; nếu dùng ES256, kiểm tra format chữ ký (raw vs DER) và viết test vector.

### 8.2 App Links / Universal Links

Mục tiêu: URL `https://trace.ecofarm.vn/t/...` mở app nếu đã cài, mở web nếu chưa.

**Android** (`android/app/src/main/AndroidManifest.xml`):

```xml
<intent-filter android:autoVerify="true">
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="https"
          android:host="trace.ecofarm.vn"
          android:pathPrefix="/t/" />
</intent-filter>
```

**iOS** (`ios/Runner/Runner.entitlements`):

```xml
<key>com.apple.developer.associated-domains</key>
<array>
    <string>applinks:trace.ecofarm.vn</string>
</array>
```

**Server** phải serve:

- `https://trace.ecofarm.vn/.well-known/assetlinks.json`
- `https://trace.ecofarm.vn/.well-known/apple-app-site-association`

Không dùng custom scheme (`ecofarm://`) làm kênh chính: app khác có thể đăng ký cùng scheme và chặn; App Links/Universal Links có domain verification.

> Lưu ý: App Link chỉ đảm bảo URL **mở app**. Nó không đảm bảo URL là tem thật. Việc verify chữ ký vẫn phải làm trong app.

### 8.3 Pipeline quét và xác thực

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Parsing: scan / deep link
    Parsing --> Invalid: URL sai host/path, thiếu p/s
    Parsing --> VerifyingSignature: parse OK
    VerifyingSignature --> Invalid: chữ ký sai / kid lạ
    VerifyingSignature --> FetchingTrace: chữ ký đúng
    FetchingTrace --> DataMismatch: payload API != payload QR
    FetchingTrace --> CheckingChain: payload khớp
    CheckingChain --> Verified: MATCH + không recall
    CheckingChain --> ChainMismatch: MISMATCH
    CheckingChain --> Pending: chưa đủ confirmations
    CheckingChain --> Unavailable: RPC/network lỗi
    CheckingChain --> Recalled: batch bị thu hồi
    Invalid --> [*]
    DataMismatch --> [*]
    Verified --> [*]
    ChainMismatch --> [*]
    Pending --> [*]
    Unavailable --> [*]
    Recalled --> [*]
```

Các bước bắt buộc, đúng thứ tự:

1. **Parse URL**:
   - Scheme phải là `https`.
   - Host phải đúng `trace.ecofarm.vn` (hoặc host cấu hình).
   - Path phải là `/t/{code}`.
   - `code` phải khớp regex `[0-9A-Za-z]{24}`.
2. **Parse token**:
   - Có `p` và `s` → tem ký số.
   - Không có `p`/`s` → `LEGACY_UNSIGNED` (không phải lỗi bảo mật; hiển thị cảnh báo).
3. **Decode `p`**:
   - Base64url decode (chuẩn hóa padding).
   - Payload phải bắt đầu `EF1|1|`.
   - Tách đúng 8 trường; không có trường lạ.
   - `fields[3] == code` (path).
   - `kid` phải có trong keyring.
   - `iat` không được lớn hơn now + 5 phút (clock skew).
4. **Verify chữ ký**:
   - Verify trên `utf8.encode(payloadString)` **nguyên bản**, không rebuild.
   - Ed25519 với public key của `kid`.
   - Nếu sai → dừng, **không gọi API**.
5. **Lấy trace**:
   - `GET /public/trace/{code}`.
   - So sánh `trace.authenticity.payload == payloadString` (byte-for-byte).
   - So sánh root trong payload (decode base64url → hex) với `trace.blockchain.merkleRoot`.
   - Nếu khác → `DATA_MISMATCH` (tem bị ghép hoặc backend trả sai).
6. **Verify chain**:
   - `POST /public/trace/{code}/verify`.
   - Chỉ `MATCH` khi `result == MATCH` và `signature == VALID`.
   - `UNAVAILABLE` không được coi là hợp lệ; hiển thị "chưa kiểm tra được blockchain".
7. **Hiển thị**:
   - Timeline/metrics/certificates lấy từ API, không lấy từ QR.
   - Luôn hiển thị `assurance level` (mục 8.6).

### 8.4 Code verify mẫu

```dart
import 'dart:convert';
import 'package:cryptography/cryptography.dart';

const traceHost = 'trace.ecofarm.vn';

// Public key nhúng sẵn; base64url của 32 byte Ed25519 public key.
// Bắt buộc có ít nhất key hiện tại + key kế tiếp.
const trustedKeys = <String, String>{
  'qr-2026-01': 'BASE64URL_32_BYTE_PUBLIC_KEY',
  'qr-2027-01': 'BASE64URL_32_BYTE_PUBLIC_KEY',
};

class ParsedQr {
  final String code;
  final String payload;
  final Uint8List signature;
  final String kid;
  final int serial;
  final String rootHex;
  final int iat;
  // ...
}

Future<QrCheck> verifyQr(String raw) async {
  final uri = Uri.tryParse(raw);
  if (uri == null || uri.scheme != 'https' || uri.host != traceHost) {
    return QrCheck.invalid('NOT_ECOFARM_LINK');
  }
  final segments = uri.pathSegments;
  if (segments.length != 2 || segments[0] != 't') {
    return QrCheck.invalid('BAD_PATH');
  }
  final code = segments[1];
  if (!RegExp(r'^[0-9A-Za-z]{24}$').hasMatch(code)) {
    return QrCheck.invalid('BAD_CODE');
  }

  final p = uri.queryParameters['p'];
  final s = uri.queryParameters['s'];
  if (p == null || s == null) {
    return QrCheck.legacy(code);
  }

  final payloadBytes = base64Url.decode(base64Url.normalize(p));
  final payload = utf8.decode(payloadBytes, allowMalformed: false);
  final sigBytes = base64Url.decode(base64Url.normalize(s));

  final fields = payload.split('|');
  if (fields.length != 8 || fields[0] != 'EF1' || fields[1] != '1') {
    return QrCheck.invalid('BAD_PAYLOAD');
  }
  final kid = fields[2];
  if (fields[3] != code) {
    return QrCheck.invalid('CODE_MISMATCH');
  }
  final serial = int.tryParse(fields[5]);
  final rootB64 = fields[6];
  final iat = int.tryParse(fields[7]);
  if (serial == null || iat == null) {
    return QrCheck.invalid('BAD_FIELDS');
  }
  final now = DateTime.now().millisecondsSinceEpoch ~/ 1000;
  if (iat > now + 300) {
    return QrCheck.invalid('FUTURE_IAT');
  }

  final publicKeyB64 = trustedKeys[kid];
  if (publicKeyB64 == null) {
    return QrCheck.unknownKey(kid);
  }

  final publicKey = SimplePublicKey(
    base64Url.decode(base64Url.normalize(publicKeyB64)),
    type: KeyPairType.ed25519,
  );
  final signature = Signature(sigBytes, publicKey: publicKey);

  final ok = await Ed25519().verify(
    utf8.encode(payload), // phải là bytes gốc của payload string
    signature: signature,
  );
  if (!ok) {
    return QrCheck.invalid('BAD_SIGNATURE');
  }

  return QrCheck.valid(
    code: code,
    payload: payload,
    kid: kid,
    serial: serial,
    rootHex: bytesToHex(base64Url.decode(base64Url.normalize(rootB64))),
    iat: iat,
  );
}
```

**Lưu ý:** `base64Url.normalize` xử lý padding; không dùng `base64.decode` thường. Không trim payload. Không parse JSON rồi serialize lại.

### 8.5 Gọi API sau khi chữ ký hợp lệ

```dart
Future<TraceResult> loadTrace(ParsedQr qr) async {
  final trace = await api.getTrace(qr.code);

  final auth = trace.authenticity;
  if (auth == null || auth.status != 'SIGNED') {
    return TraceResult.legacy(trace);
  }
  if (auth.payload != qr.payload) {
    return TraceResult.dataMismatch();
  }
  if (normalizeHex(trace.blockchain?.merkleRoot) != normalizeHex(qr.rootHex)) {
    return TraceResult.dataMismatch();
  }

  final verify = await api.verifyTrace(qr.code);
  if (verify.recalled) {
    return TraceResult.recalled(trace, verify);
  }
  switch (verify.result) {
    case 'MATCH':
      if (verify.signature != 'VALID') return TraceResult.dataMismatch();
      return TraceResult.verified(trace, verify);
    case 'MISMATCH':
      return TraceResult.chainMismatch(trace, verify);
    case 'UNAVAILABLE':
      return TraceResult.chainUnavailable(trace, verify);
    default:
      return TraceResult.error(verify.message);
  }
}
```

- `normalizeHex` chuyển lowercase, bỏ `0x`, pad đủ 64 ký tự.
- Không hiển thị "xác thực thành công" nếu `verify.result != MATCH`.
- Nếu `verify.recalled == true`: hiển thị cảnh báo thu hồi **trước** mọi thông tin khác, kể cả khi `MATCH`.

### 8.6 UI states và assurance level

| State | Điều kiện | Màu | Nội dung |
|-------|-----------|-----|----------|
| `VERIFIED` | chữ ký đúng + payload khớp + `MATCH` + không recall | Xanh | "Tem hợp lệ. Dữ liệu khớp với blockchain." + timeline + tx link |
| `LEGACY_UNSIGNED` | không có `p`/`s` | Vàng | "Tem cũ chưa được ký số. Dữ liệu vẫn tra cứu được nhưng chưa có xác thực chữ ký." |
| `SIGNATURE_INVALID` | chữ ký sai / payload hỏng | Đỏ | "Mã QR không hợp lệ. Tem này không do EcoFarm phát hành." Không hiển thị trace. |
| `UNKNOWN_KEY` | `kid` không có trong keyring | Vàng | "Tem dùng khóa chưa được hỗ trợ. Vui lòng cập nhật app." Không hiển thị trace. |
| `DATA_MISMATCH` | payload API khác QR / root khác | Đỏ | "Dữ liệu không khớp với tem. Có thể tem đã bị ghép hoặc dữ liệu bị thay đổi." |
| `CHAIN_MISMATCH` | `result = MISMATCH` | Đỏ | "Dữ liệu đã bị thay đổi sau khi neo lên blockchain." |
| `PENDING` | anchor chưa đủ confirmations | Vàng | "Đã ghi nhận tem, đang chờ xác nhận blockchain." + retry |
| `UNAVAILABLE` | RPC/network lỗi | Xám | "Chữ ký hợp lệ nhưng chưa kiểm tra được blockchain." + retry + thời điểm kiểm tra |
| `RECALLED` | batch bị thu hồi | Đỏ | "Lô hàng này đã bị thu hồi." + lý do + ngày |
| `NOT_FOUND` | code không tồn tại | Đỏ | "Không tìm thấy mã tem." |
| `RATE_LIMITED` | 429 | Vàng | "Bạn thao tác quá nhanh, thử lại sau." |

**Assurance level** (hiển thị nhỏ, trung thực):

- **Level 1 — Tem đã ký**: chữ ký hợp lệ + payload khớp dữ liệu lô.
- **Level 2 — Dữ liệu khớp chain**: thêm `MATCH` từ verify (root on-chain).
- **Level 3 — Tem nằm trong manifest đã neo**: thêm label manifest proof (giai đoạn 2).
- **Legacy**: tem cũ chưa ký; chỉ tra cứu, không xác thực chữ ký.

Không dùng chữ "chính hãng 100%" hoặc "hàng thật" tuyệt đối. Dùng "Tem hợp lệ", "Dữ liệu khớp blockchain", "Chưa kiểm tra được". Trung thực về giới hạn giúp tránh khiếu nại và bảo vệ uy tín.

### 8.7 Edge cases

| Tình huống | Xử lý |
|------------|-------|
| QR bị mờ, decode ra chuỗi sai | Báo "Không đọc được mã QR", không crash |
| QR trỏ domain khác | Không mở/không fetch; báo không phải tem EcoFarm |
| QR có `p` nhưng thiếu `s` | `SIGNATURE_INVALID` |
| `p` base64 hỏng | `SIGNATURE_INVALID` |
| `kid` lạ | `UNKNOWN_KEY`, gợi ý cập nhật app |
| `iat` ở tương lai > 5 phút | `SIGNATURE_INVALID` (đồng hồ thiết bị sai cũng có thể gây ra; cho phép retry) |
| Tem cũ không có chữ ký | `LEGACY_UNSIGNED`, vẫn tra cứu |
| API trace 404 | `NOT_FOUND` |
| API verify 429 | `RATE_LIMITED`, backoff |
| Mất mạng sau khi verify chữ ký | Hiển thị `UNAVAILABLE`, lưu kết quả chữ ký + thời điểm |
| Người dùng quét lại cùng tem | Cho phép; cảnh báo scan count nếu bất thường |
| Tem bị thu hồi | `RECALLED` ưu tiên cao nhất |
| Server trả payload khác QR | `DATA_MISMATCH`, không hiển thị timeline |
| App bị sửa để bỏ qua verify | Ngoài phạm vi; có thể dùng Play Integrity/App Attest nếu cần |

### 8.8 Offline

- Chữ ký verify được **hoàn toàn offline** → app luôn biết tem có phải do EcoFarm ký hay không, ngay cả khi không có mạng.
- Không có mạng thì **không** khẳng định được dữ liệu khớp chain. UI phải ghi rõ:
  - "Chữ ký hợp lệ (đã kiểm tra offline)."
  - "Chưa kiểm tra được blockchain — cần kết nối mạng."
- Có thể cache trace/verify gần nhất theo `code` + `root` + thời điểm, nhưng phải hiển thị thời điểm cache và cho phép refresh.
- Không cache negative result vĩnh viễn (tem có thể được anchor lại).

### 8.9 Bảo mật app

- Public key nhúng trong app là công khai; không cần che.
- Bật certificate pinning cho `trace.ecofarm.vn` (Dio `SecurityContext`/`badCertificateCallback`).
- Không log toàn bộ URL/response ở production nếu có PII (hiện trace không có PII, nhưng vẫn nên hạn chế).
- Cân nhắc Play Integrity API / App Attest nếu muốn chặn app giả gọi API; không cần cho mục tiêu chống QR giả.
- Không bao giờ nhận private key từ server xuống app.
- Cập nhật keyring qua app release; JWKS chỉ là kênh bổ sung, không thay thế key nhúng.

---

## 9. Sequence diagrams

### 9.1 Phát hành tem

```mermaid
sequenceDiagram
    autonumber
    participant P as Packer
    participant API as Backend
    participant DB as PostgreSQL
    participant SIGN as Signing Key
    participant LBL as QR Label

    P->>API: GET /api/v1/batches/{id}/qr
    API->>DB: load batch + latest Merkle snapshot
    DB-->>API: batchCode, merkleRoot, serial range
    loop mỗi tem
        API->>API: build canonical payload EF1|...
        API->>SIGN: Ed25519 sign(payload)
        SIGN-->>API: 64-byte signature
        API->>DB: INSERT qr_codes(code, payload, signature, kid, signed_at)
    end
    API->>LBL: render URL /t/{code}?p=...&s=...
    API-->>P: PDF / ZPL / CSV
    P->>LBL: in và dán tem
```

### 9.2 Quét và xác thực

```mermaid
sequenceDiagram
    autonumber
    participant U as User
    participant APP as Flutter App
    participant API as Backend
    participant CHAIN as Polygon/Besu

    U->>APP: quét QR / mở App Link
    APP->>APP: parse URL + payload
    APP->>APP: verify Ed25519 bằng public key nhúng
    alt chữ ký sai / kid lạ
        APP-->>U: "QR không hợp lệ" (không gọi API)
    else chữ ký đúng
        APP->>API: GET /public/trace/{code}
        API-->>APP: trace + authenticity.payload + root
        APP->>APP: so sánh payload QR == payload API, root khớp
        alt khác
            APP-->>U: "Dữ liệu không khớp tem"
        else khớp
            APP->>API: POST /public/trace/{code}/verify
            API->>CHAIN: getMerkleRoot(batchIdHash)
            CHAIN-->>API: on-chain root
            API->>API: so computedRoot vs onChainRoot + confirmations
            API-->>APP: MATCH / MISMATCH / UNAVAILABLE / RECALLED
            APP-->>U: hiển thị kết quả + timeline + tx link
        end
    end
```

### 9.3 Key rotation

```mermaid
sequenceDiagram
    autonumber
    participant OPS as Ops
    participant CFG as env/.env + secret manager
    participant APP as App Store
    participant API as Backend

    OPS->>CFG: thêm public key mới vào QR_SIGNING_PUBLIC_KEYS
    OPS->>APP: release app chứa public key mới
    Note over APP: chờ user update
    OPS->>CFG: đổi QR_SIGNING_KID + private key mới
    OPS->>API: restart/reload key registry
    API->>API: tem mới ký bằng key ACTIVE
    Note over CFG: tem cũ verify bằng key RETIRED
    OPS->>CFG: xoá key cũ nếu bị lộ
```

### 9.4 Khi private key bị lộ

```mermaid
flowchart TD
    A[Phát hiện key lộ] --> B[Xoá kid khỏi QR_SIGNING_PUBLIC_KEYS]
    B --> C[App nhận keyring mới / update]
    C --> D[Tem ký bằng key đó bị từ chối UNKNOWN_KEY]
    B --> E[Rotate sang key mới]
    E --> F[In lại tem bị ảnh hưởng]
    B --> G[Thông báo stakeholder + audit]
```

---

## 10. Test plan

### 10.1 Backend unit tests

- `QrSigningServiceTest`
  - Payload đúng format, đúng thứ tự trường.
  - Sign rồi verify bằng public key → true.
  - Sửa 1 byte payload → verify false.
  - Sửa signature → verify false.
  - `kid` không tồn tại → `knowsKey=false`, `verify=false`.
  - Root hex → base64url → hex round-trip.
  - `QrSigningKeyRegistryImpl` nạp key qua constructor injection; key active + key retired.
- `QrTokenCodecCrossLanguageTest`
  - Payload/signature Java được Dart fixture verify và ngược lại.
- `TraceFacadeImplTest`
  - Cache key phân biệt batch/snapshot.
  - Anchor selection ưu tiên public confirmed.
  - `computedRoot != storedRoot` → MISMATCH.
  - `storedRoot != token root` → MISMATCH.
  - Chain RPC lỗi → UNAVAILABLE (không MATCH).
  - `confirmations < required` → PENDING.
- `PackagingFacadeImplTest`
  - Tem sinh ra có `signed_payload`, `signature`, `kid`.
  - Reprint không đổi payload/signature.
  - Batch chưa có snapshot → không cho in tem.

### 10.2 Cross-language test vectors

Backend xuất file `qr-test-vectors.json`:

```json
{
  "algorithm": "Ed25519",
  "publicKey": "base64url...",
  "vectors": [
    {
      "name": "valid",
      "payload": "EF1|1|qr-2026-01|...|BATCH-2026-001|42|...|1793250000",
      "signature": "base64url...",
      "expected": "VALID"
    },
    {
      "name": "tampered-code",
      "payload": "EF1|1|qr-2026-01|...|BATCH-2026-001|43|...|1793250000",
      "signature": "base64url...",
      "expected": "INVALID"
    }
  ]
}
```

Flutter unit test đọc file này và verify từng vector. Đây là cách phát hiện lệch format giữa Java và Dart trước khi in tem thật.

### 10.3 Integration test

1. Tạo batch → thêm events → activate → in tem.
2. Quét tem bằng app/test harness → `VERIFIED`.
3. Sửa một event trong DB → verify → `MISMATCH`.
4. Đổi `code` trong payload → chữ ký sai → `SIGNATURE_INVALID`.
5. Đổi `root` trong payload → chữ ký sai.
6. Dùng chữ ký của tem A cho tem B → `DATA_MISMATCH` / `SIGNATURE_INVALID`.
7. Thu hồi batch → `RECALLED`.
8. Tắt RPC → `UNAVAILABLE`, không `MATCH`.
9. Tem cũ không chữ ký → `LEGACY_UNSIGNED`.
10. Key rotation: tem ký key cũ vẫn verify; tem key mới verify; key revoke bị từ chối.

### 10.4 Security test

- `grep -R "PRIVATE KEY"` trong repo/app → không có.
- Strings trong APK/IPA không chứa private key/secret.
- Thử tạo QR giả bằng public key → app từ chối.
- Thử replay QR của lô A sang lô B → từ chối.
- Thử sửa response API (MITM) → certificate pinning + payload mismatch phát hiện.
- Kiểm tra rate limit endpoint verify.
- Kiểm tra log không lộ key.

### 10.5 Load test

- 1.000 lượt quét/phút vào `/public/trace` + `/public/trace/{code}/verify`.
- Cache root theo snapshot; RPC không bị gọi lặp cho cùng snapshot.
- Đo p95 latency; đảm bảo RPC timeout có fallback `UNAVAILABLE` (không treo app).

---

## 11. Rollout

### Phase 0 — Sửa nền tảng (1-2 ngày)

- [ ] Sửa cache key `AnchorRootCache` (batch/snapshot).
- [ ] Chuyển web sang `TraceFacadeImpl`, bỏ `VerificationServiceImpl` khỏi public trace.
- [ ] Thêm `authenticity` vào response trace.
- [ ] Tạo keypair Ed25519, lưu private key vào secret manager/env.
- [ ] Thêm cột ký vào `qr_codes` (Liquibase); key qua `QR_SIGNING_*` trong env/.env.
- [ ] Viết `QrSigningService`/`QrSigningServiceImpl` + `QrSigningKeyRegistry`/`Impl` + test vectors.

### Phase 1 — Ký tem mới + app verify online (3-5 ngày)

- [ ] Ký tem khi generate; lưu payload/signature.
- [ ] Reprint dùng lại chữ ký cũ.
- [ ] App: scanner, parse, verify Ed25519, gọi trace + verify.
- [ ] App Links/Universal Links + `assetlinks.json`/`apple-app-site-association`.
- [ ] UI states + assurance level.
- [ ] Test trên tem in thật (kích thước, độ nét, ánh sáng).

### Phase 2 — Vận hành & web fallback (3-5 ngày)

- [ ] JWKS endpoint + key rotation procedure.
- [ ] Web fallback verify chữ ký server-side.
- [ ] Tem cũ `LEGACY_UNSIGNED`.
- [ ] Dashboard cảnh báo scan bất thường.
- [ ] Tài liệu vận hành: rotate key, revoke key, in lại tem.

### Phase 3 — Nâng cấp (optional)

- [ ] Label manifest Merkle root + anchor.
- [ ] App verify Merkle proof của tem.
- [ ] Offline proof bundle (nếu cần).
- [ ] Dynamic QR/NFC cho sản phẩm giá trị cao.

---

## 12. Anti-clone và giới hạn

### 12.1 Chữ ký chống được gì

- Người không có private key **không tạo được** QR mới hợp lệ.
- Sửa payload (code, batch, serial, root) **làm chữ ký sai**.
- Ghép chữ ký của tem A với dữ liệu tem B **bị phát hiện** qua so khớp payload/root.
- QR trỏ domain khác **không mở app** (App Links) và bị app từ chối nếu quét trong app.

### 12.2 Chữ ký không chống được gì

- **Sao chép tem thật**: kẻ gian chụp/in lại nguyên QR của tem thật. Chữ ký vẫn đúng vì đó là tem thật.
- **Sửa app**: người dùng cài app giả đã bỏ verify. Đây là tấn công vào app, không phải QR.
- **Backend bị compromise**: kẻ tấn công lấy được private key → ký tem giả. Cần KMS/HSM, audit, threshold signing.
- **Dữ liệu đầu vào sai ngay từ đầu**: chain chỉ bảo vệ dữ liệu sau khi ghi, không đảm bảo nông dân ghi đúng.

### 12.3 Giảm thiểu clone

- Giữ anomaly detection hiện có: scan count > 10, ≥3 IP khác nhau trong 10 phút → cảnh báo.
- In serial + batch code rõ ràng; serial không tuần tự dễ đoán? (Hiện serial tuần tự; kẻ gian có thể đoán code? Code 24 ký tự random đã đủ khó.)
- Tem có hologram, watermark, QR phụ, hoặc lớp cào.
- Với sản phẩm giá trị cao: dynamic QR (e-ink/NFC) hoặc one-time code cào.
- Ghi nhận scan location/time; phát hiện một tem bị quét đồng thời ở hai nơi.
- Khuyến khích user quét bằng app chính thức; hiển thị cảnh báo nếu scan count bất thường.

### 12.4 Những tuyên bố nên tránh

- "Quét QR là biết hàng thật 100%" → sai, vì clone.
- "Blockchain chứng minh nông sản sạch" → sai, chain chỉ chứng minh dữ liệu không bị sửa sau khi ghi.
- "QR không thể làm giả" → sai; chỉ là không thể **tạo chữ ký hợp lệ** nếu không có private key.

Nên dùng: "Tem do EcoFarm phát hành", "Dữ liệu khớp với bản ghi đã neo", "Phát hiện dấu hiệu bất thường".

---

## 13. Checklist implement

### Backend

- [ ] Cấu hình `QR_SIGNING_*` trong env/.env hoặc secret manager.
- [ ] `qr_codes` columns: `signing_kid`, `signed_payload`, `signature`, `signed_at`, `signature_alg`.
- [ ] `QrSigningService`/`QrSigningServiceImpl` + `QrSigningKeyRegistry`/`Impl`.
- [ ] `QrLabelExportService.buildTraceUrl` dùng payload/signature đã lưu.
- [ ] `PackagingFacadeImpl.generateSerialBatch` ký tem.
- [ ] `TraceFacadeImpl` trả `authenticity`, verify chữ ký, chọn snapshot theo root, sửa cache key, check confirmations.
- [ ] `PublicTrace`/`VerifyResult` DTO cập nhật.
- [ ] JWKS endpoint.
- [ ] Web chuyển sang endpoint đúng; bỏ `VerificationServiceImpl`.
- [ ] Rate limit + audit log.
- [ ] Test vectors export.
- [ ] Không commit private key; secret scanner.

### Flutter

- [ ] `mobile_scanner` + `app_links`.
- [ ] App Links Android/iOS + `.well-known` files.
- [ ] `QrTokenParser` + `QrSignatureVerifier`.
- [ ] Keyring nhúng 2 key + refresh JWKS.
- [ ] Trace API + verify API.
- [ ] State machine + UI states + assurance level.
- [ ] Offline handling + cache.
- [ ] Certificate pinning.
- [ ] Unit test với test vectors backend.
- [ ] Test trên thiết bị thật với tem in thật.

---

## 14. Quyết định cần chốt

1. **Online-only hay cần offline?** Đề xuất: verify chữ ký offline + chain verify online, offline hiển thị `UNAVAILABLE` trung thực.
2. **Ed25519 hay ES256?** Đề xuất Ed25519; đổi sang ES256 nếu bắt buộc KMS/HSM không hỗ trợ Ed25519.
3. **Có cần label manifest (cấp tem on-chain) ngay từ đầu không?** Nếu có, phải chốt trước khi in tem hàng loạt; nếu không, ghi rõ giới hạn "cấp lô".
4. **Domain App Links** là `trace.ecofarm.vn` hay domain khác? Cần quyền kiểm soát DNS + chứng chỉ TLS.
5. **Tem cũ xử lý thế nào?** Đề xuất `LEGACY_UNSIGNED` + kế hoạch in lại dần.
6. **Key rotation policy**: thời hạn key, ai giữ, bao lâu thì `REVOKED`, có dùng KMS không?
7. **Có cần web fallback verify chữ ký không?** Đề xuất có, vì người dùng không cài app vẫn quét được.
8. **Ai chịu trách nhiệm vận hành khi key lộ?** Quy trình revoke + in lại tem + thông báo.

---

## 15. Tóm tắt luồng chuẩn

```text
1. Packer in tem
   Backend: snapshot root → payload EF1 → Ed25519 sign → lưu DB → QR URL (p, s)

2. User quét
   App: verify chữ ký offline bằng public key nhúng
        - sai → "QR không hợp lệ", không gọi API
        - đúng → GET trace

3. App đối chiếu
   payload QR == payload API
   root QR == root trace
   - sai → "Dữ liệu không khớp tem"

4. App verify chain
   POST /verify → backend đọc getMerkleRoot(batchIdHash) từ chain
   - MATCH → "Tem hợp lệ, dữ liệu khớp blockchain"
   - MISMATCH → "Dữ liệu đã bị sửa"
   - UNAVAILABLE → "Chưa kiểm tra được blockchain"
   - RECALLED → "Lô đã bị thu hồi"

5. Kết quả
   Hiển thị timeline + tx link + assurance level
   Không overclaim "hàng thật 100%"
```

---

## Phụ lục A — File cần sửa/tạo

| File | Việc |
|------|------|
| `infrastructure/persistence/entity/QrCode.java` | Thêm `signingKid`, `signedPayload`, `signature`, `signedAt`, `signatureAlg` |
| `modules/packaging/service/QrTokenCodec.java` | Canonical payload + Ed25519 + base64url |
| `modules/packaging/service/QrSigningService.java` | Interface ký/verify payload |
| `modules/packaging/service/QrSigningServiceImpl.java` | Implementation Ed25519 |
| `modules/packaging/service/QrSigningKeyRegistry.java` | Interface quản lý key |
| `modules/packaging/service/QrSigningKeyRegistryImpl.java` | Nạp key từ env/.env, public keyring |
| `modules/packaging/service/QrLabelExportService.java` | Build URL có `p`/`s`, không ký lại |
| `modules/packaging/facade/impl/PackagingFacadeImpl.java` | Ký khi generate |
| `modules/ver/facade/impl/TraceFacadeImpl.java` | Authenticity, snapshot theo root, cache key, confirmations |
| `modules/ver/cache/AnchorRootCache.java` | Key cache đúng |
| `infrastructure/service/impl/VerificationServiceImpl.java` | Deprecate/remove khỏi public trace |
| `common/dto/response/PublicTrace.java` | Thêm `AuthenticityInfo` |
| `common/dto/response/VerifyResult.java` | Thêm `signature`, `chain`, `confirmations`, `signatureAlg` |
| `resources/db/changes/...` | Migration |
| `NLU-ECOFARM-API.yaml` | Cập nhật schema + endpoint |
| `docs/...` | Tài liệu vận hành/key rotation |

## Phụ lục B — Lệnh kiểm tra nhanh

```bash
# Kiểm tra private key không lọt vào repo
grep -R "BEGIN PRIVATE KEY\|PRIVATE_ACCOUNT_KEY\|QR_SIGNING_PRIVATE_KEY" . \
  --exclude-dir=.git --exclude-dir=target --exclude-dir=node_modules

# Build backend
./mvnw -q -DskipTests package

# Test vector (giả định có script)
./mvnw -q -Dtest=QrSigningServiceTest test
```

## Phụ lục C — Ghi chú về "mã hóa" trong yêu cầu gốc

Yêu cầu gốc nói "bên app nắm giữ key, bên gửi mã hóa đúng ra key đó". Cách diễn đạt này thường dẫn đến HMAC/AES với key trong app. Thiết kế này **cố ý đổi** sang mô hình:

- App giữ **public key** (không phải secret).
- Backend giữ **private key** và **ký**, không "mã hóa".
- App **verify**, không "giải mã".

Lý do: mã hóa đối xứng không chứng minh được nguồn gốc, và key trong app không thể giữ bí mật. Nếu stakeholder vẫn muốn "app phải có key mới đọc được", có thể bổ sung một lớp mã hóa payload bằng key dẫn xuất từ code để tăng độ khó đọc, nhưng **không được dùng lớp đó thay cho chữ ký**. Chữ ký là lớp bảo mật chính.
