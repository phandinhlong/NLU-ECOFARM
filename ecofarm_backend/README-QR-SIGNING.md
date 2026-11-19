# QR Signing (Ed25519) — Backend Runbook

Tem QR truy xuất được ký bằng **Ed25519**. App Flutter giữ public key và xác thực
chữ ký **offline** trước khi gọi API; backend là nguồn xác thực on-chain cuối cùng.

## 1. Sinh khoá

```bash
cd ecofarm_backend
./scripts/generate-qr-keys.sh qr-dev-01
```

Script in ra:

| Biến | Ý nghĩa |
|------|---------|
| `QR_SIGNING_PRIVATE_KEY_B64` | Private key PKCS#8 DER, base64 — chỉ đặt trong `.env`/secret manager |
| `QR_SIGNING_PUBLIC_KEY_B64` | Public key SPKI DER, base64 — dùng cho `/public/qr/keys` |
| `RAW_PUBLIC_KEY_B64URL` | 32 byte public key thô, base64url — nhúng vào app Flutter |

Thêm 2 dòng `QR_SIGNING_*` vào `ecofarm_backend/.env` (file đã gitignore).
**Không commit private key.**

Xoay khoá: thêm public key cũ vào `QR_SIGNING_PUBLIC_KEYS` trước khi đổi `QR_SIGNING_KID`:

```dotenv
QR_SIGNING_PUBLIC_KEYS=qr-old-01:<public-spki-b64>,qr-old-02:<public-spki-b64>
```

Tem đã in với khoá cũ vẫn xác thực được; app chỉ cần public key tương ứng.

## 2. Biến môi trường

```dotenv
QR_SIGNING_KID=qr-dev-01
QR_SIGNING_PRIVATE_KEY_B64=...
QR_SIGNING_PUBLIC_KEY_B64=...
# tuỳ chọn
QR_SIGNING_PUBLIC_KEYS=
```

`QR_SIGNING_KID` mặc định `qr-dev-01`. Nếu thiếu private key, hoặc dữ liệu lô/tem
không khớp canonical payload, việc in tem sẽ trả lỗi `2015 QR_SIGNING_NOT_READY`
kèm chi tiết trong `errors` thay vì in tem không ký hoặc lỗi 500.

Thứ tự nạp cấu hình: `.env` trong classpath (WAR) → `.env` trên filesystem →
biến môi trường → system property. Khi chạy WildFly, working directory là
`wildfly/bin` nên file `.env` ở project root không được tìm thấy. Chỉ định
đường dẫn tuyệt đối bằng `ECOFARM_ENV_FILE` (system property hoặc biến môi
trường), hoặc đặt `QR_SIGNING_*` trực tiếp:

```bash
-DECOFARM_ENV_FILE=/duong/dan/ecofarm_backend/.env
```

```bash
-DQR_SIGNING_KID=qr-dev-01 \
-DQR_SIGNING_PRIVATE_KEY_B64=... \
-DQR_SIGNING_PUBLIC_KEY_B64=...
```

Kiểm tra nhanh: `GET /public/qr/keys` phải trả về key `ACTIVE`; nếu trả
`{"keys":[]}` thì server chưa nạp được khoá và endpoint in tem sẽ báo
`QR_SIGNING_NOT_READY`.

## 3. API công khai

| Endpoint | Mô tả |
|----------|-------|
| `GET /public/qr/keys` | Danh sách public key: `kid`, `alg`, `publicKey` (base64url 32 byte), `status` |
| `GET /public/trace/{code}` | Trace + block `authenticity` (`SIGNED` / `LEGACY_UNSIGNED`) |
| `POST /public/trace/{code}/verify` | Xác thực thật: chữ ký → snapshot → Merkle root → tx calldata → confirmations |

`POST .../verify` trả `result`:

- `MATCH` — mọi bước khớp.
- `MISMATCH` — dữ liệu/root bị sửa.
- `STALE` — root trong tem không khớp snapshot hiện tại.
- `PENDING` — chưa đủ confirmations.
- `UNAVAILABLE` — RPC lỗi hoặc chưa có anchor.
- `SIGNATURE_INVALID`, `UNKNOWN_KEY`, `RECALLED`.

Chỉ `MATCH` mới được hiển thị là đã xác thực.

## 4. Web xem trước tem QR

Web **không tự ghép** URL từ `batchCode`. Nó gọi endpoint đã ký sẵn:

```
GET /api/v1/batches/{batchId}/qr/label?serial=1
```

Response:

```json
{
  "data": {
    "batchId": 1,
    "batchCode": "DL-NM01-20261118",
    "packageId": 1,
    "serial": 1,
    "code": "7fK2mQ9xLp4TzR8sVn1BcY6d",
    "traceUrl": "https://trace.ecofarm.vn/t/7fK2mQ9xLp4TzR8sVn1BcY6d?p=...&s=...",
    "signed": true,
    "signedAt": 1793250000000
  }
}
```

Nếu tem chưa tồn tại, endpoint sinh tem với status `GENERATED` và ký theo
Merkle snapshot của lô. Tem legacy có mã không đúng 24 ký tự base62 (ví dụ
`EF-0001`) sẽ được cấp lại mã mới trước khi ký, vì app Flutter chỉ chấp nhận
`^[0-9A-Za-z]{24}$`. Khi in lần đầu, các tem `GENERATED` này được chuyển
`PRINTED` mà không bị coi là reprint. Nếu tem đã `PRINTED`, gọi lại endpoint
vẫn trả đúng URL cũ (không đổi chữ ký).

## 5. Dữ liệu lưu trên `qr_codes`

| Cột | Ý nghĩa |
|-----|---------|
| `signing_kid` | Khoá đã dùng để ký |
| `signed_payload` | Chuỗi `EF1|1|kid|code|batch|serial|root|iat` |
| `signature` | Chữ ký Ed25519 base64url |
| `signed_at` | Thời điểm ký (epoch ms) |
| `signature_alg` | `Ed25519` |

Tem cũ không có các cột này vẫn tra cứu được và được đánh dấu `LEGACY_UNSIGNED`.

`batchCode` trong payload là mã lô do backend sinh (`DL-<mã nhà màng>-<ngày>[-n]`),
có thể dài tới ~46 ký tự và chứa ký tự phân tách thông thường. Vì vậy validate
cho phép 1–64 ký tự in được, chỉ cấm `|` (separator của payload) và ký tự điều khiển.
Phía app Flutter dùng đúng quy tắc này trong `QrTokenParser`.

## 6. Xác thực on-chain

Anchor hiện là self-transfer chứa JSON payload trong `input`:

```json
{"action":"FINALIZE_BATCH","batchId":1,"batchCode":"...","snapshotId":2,"merkleRoot":"0x...","leafCount":10,...}
```

Backend đọc `eth_getTransactionByHash(txHash).input`, decode UTF-8, lấy `merkleRoot`
và so với root dựng lại từ sự kiện. Không dùng trạng thái `anchors.status` để kết luận.

## 7. Kiểm thử

```bash
./mvnw -q -Dtest=QrTokenCodecTest,QrSigningServiceTest test
./mvnw -q test
```

## 8. Flutter

Public key thô lấy từ script được nhúng trong
`lib/core/app_config.dart` của app `qr_code_blockchain`. App cũng có thể refresh
keyring qua `GET /public/qr/keys` khi online.

Chạy app trỏ về backend:

```bash
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/ecofarm_backend-1.0-SNAPSHOT/public
# thiết bị thật: dùng IP LAN của máy chạy backend
```
