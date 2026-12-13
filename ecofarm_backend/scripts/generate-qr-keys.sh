#!/usr/bin/env bash
#
# Sinh cặp khoá Ed25519 dùng cho việc ký tem QR truy xuất.
#
# Kết quả in ra 3 giá trị:
#   1. QR_SIGNING_PRIVATE_KEY_B64 : private key dạng PKCS#8 DER, base64 (dán vào .env, KHÔNG commit)
#   2. QR_SIGNING_PUBLIC_KEY_B64  : public key dạng SPKI DER, base64 (dán vào .env)
#   3. RAW_PUBLIC_KEY_B64URL      : 32 byte public key thô, base64url (nhúng vào app Flutter)
#
# Cách dùng:
#   ./scripts/generate-qr-keys.sh                 # kid mặc định qr-dev-01
#   ./scripts/generate-qr-keys.sh qr-2026-01      # đặt kid cụ thể
#   ./scripts/generate-qr-keys.sh qr-2026-01 >> .env   # ghi thẳng vào .env (nhớ kiểm tra)
#
# Yêu cầu: openssl >= 1.1.1 (hỗ trợ Ed25519), base64 của coreutils.

set -euo pipefail

KID="${1:-qr-dev-01}"

if ! printf '%s' "$KID" | grep -Eq '^[a-z0-9-]{1,32}$'; then
  echo "LỖI: kid '$KID' không hợp lệ. Chỉ dùng [a-z0-9-], tối đa 32 ký tự." >&2
  exit 1
fi

if ! command -v openssl >/dev/null 2>&1; then
  echo "LỖI: không tìm thấy openssl trong PATH." >&2
  exit 1
fi

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

KEY_PEM="$WORK_DIR/qr-signing-key.pem"

# Ed25519 private key (PEM, PKCS#8).
openssl genpkey -algorithm ed25519 -out "$KEY_PEM" 2>/dev/null

PRIVATE_B64="$(openssl pkey -in "$KEY_PEM" -outform DER 2>/dev/null | base64 -w0)"
PUBLIC_B64="$(openssl pkey -in "$KEY_PEM" -pubout -outform DER 2>/dev/null | base64 -w0)"
RAW_PUBLIC_B64URL="$(openssl pkey -in "$KEY_PEM" -pubout -outform DER 2>/dev/null \
  | tail -c 32 | base64 -w0 | tr '+/' '-_' | tr -d '=')"

cat <<EOF
# ---------------------------------------------------------------------------
# QR signing keys (Ed25519) - sinh cho kid: ${KID}
# Dán 2 dòng QR_SIGNING_* vào ecofarm_backend/.env (file này đã được gitignore).
# TUYỆT ĐỐI không commit private key, không gửi qua chat/log.
# ---------------------------------------------------------------------------
QR_SIGNING_KID=${KID}
QR_SIGNING_PRIVATE_KEY_B64=${PRIVATE_B64}
QR_SIGNING_PUBLIC_KEY_B64=${PUBLIC_B64}

# Public key thô (base64url, 32 byte) để nhúng vào app Flutter:
#   lib/core/app_config.dart -> AppConfig.embeddedPublicKeys['${KID}']
RAW_PUBLIC_KEY_B64URL=${RAW_PUBLIC_B64URL}

# Xoay khoá: giữ public key cũ để tem đã in vẫn xác thực được.
#   QR_SIGNING_PUBLIC_KEYS=<kid-cu>:<public-spki-b64>,<kid-cu-2>:<public-spki-b64>
EOF
