#!/usr/bin/env bash
# Tạo khung dự án từ bộ mẫu trong ai-playbook.
#
# Cách dùng (từ thư mục gốc dự án):
#   bash docs/ai-playbook/init-project.sh
#
# Không ghi đè file đã có: file tồn tại thì bỏ qua và ghi SKIP.
set -euo pipefail

ROOT="$(pwd)"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TPL="$HERE/10-TEMPLATES"

if [ ! -d "$TPL" ]; then
  echo "Không thấy $TPL — hãy copy cả thư mục ai-playbook vào docs/ai-playbook." >&2
  exit 1
fi

mkdir -p "$ROOT/docs/adr" "$ROOT/docs/verification" "$ROOT/deploy" "$ROOT/.github/workflows"

created=0
skipped=0

copy() { # copy <nguồn> <đích>
  local src="$1" dst="$2"
  if [ -e "$dst" ]; then
    printf 'SKIP  %s (đã có)\n' "${dst#"$ROOT"/}"
    skipped=$((skipped + 1))
  else
    mkdir -p "$(dirname "$dst")"
    cp "$src" "$dst"
    printf 'TẠO   %s\n' "${dst#"$ROOT"/}"
    created=$((created + 1))
  fi
}

copy "$TPL/PROJECT-AGENT.md"        "$ROOT/AGENT.md"
copy "$TPL/lessons.md"              "$ROOT/AGENT-LESSONS.md"
copy "$TPL/README-project.md"       "$ROOT/README.md"
copy "$TPL/env.example"             "$ROOT/.env.example"
copy "$TPL/gitignore.txt"           "$ROOT/.gitignore"
copy "$TPL/brd.md"                  "$ROOT/docs/brd.md"
copy "$TPL/schema.md"               "$ROOT/docs/schema.md"
copy "$TPL/api-contract.md"         "$ROOT/docs/api-contract.md"
copy "$TPL/RUNBOOK.md"              "$ROOT/docs/RUNBOOK.md"
copy "$TPL/adr.md"                  "$ROOT/docs/adr/0001-kien-truc.md"
copy "$TPL/verification.md"         "$ROOT/docs/verification/_mau.md"
copy "$TPL/docker-compose.yml"      "$ROOT/deploy/docker-compose.yml"
copy "$TPL/nginx-site.conf"         "$ROOT/deploy/nginx-site.conf"
copy "$TPL/deploy-workflow.yml"     "$ROOT/.github/workflows/deploy.yml"

if [ ! -e "$ROOT/.env" ] && [ -e "$ROOT/.env.example" ]; then
  cp "$ROOT/.env.example" "$ROOT/.env"
  printf 'TẠO   .env (từ .env.example — điền giá trị thật, KHÔNG commit)\n'
  created=$((created + 1))
fi

cat <<SUMMARY

────────────────────────────────────────────────────────────
Đã tạo $created file, bỏ qua $skipped file đã có.

Việc tiếp theo:
  1. Mở AGENT.md        → điền tên dự án, cổng, lệnh build, tài khoản mẫu
  2. Mở docs/brd.md     → viết phạm vi phiên bản 0.1 (mục nào chưa biết ghi ?)
  3. Điền .env          → rồi .gitignore đã chặn .env, kiểm lại trước khi commit
  4. Giao việc cho AI   → dùng mẫu prompt trong 09-PROMPTS.md, bắt đầu từ bước 1

Kiểm tra nhanh:
  find docs .github deploy -type f | sort
  grep -c . .gitignore            # phải > 0
────────────────────────────────────────────────────────────
SUMMARY
