#!/usr/bin/env bash
# Render datasource + build image + chạy stack + cấu hình nginx cho ecofarm.aguphy.id.vn.
# Chạy trên server: bash /opt/ecofarm/scripts/deploy.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

set -a
# shellcheck disable=SC1091
. ./.env
set +a

: "${ECOFARM_DB_HOST:=db}"
: "${ECOFARM_DB_PORT:=5432}"
: "${ECOFARM_DB_NAME:=ecofarm_db}"
: "${ECOFARM_DB_USER:=postgres}"
: "${ECOFARM_DB_PASSWORD:?ECOFARM_DB_PASSWORD chua set trong .env}"

echo "==> Render datasource tu .env"
sed \
  -e "s|__DB_HOST__|${ECOFARM_DB_HOST}|g" \
  -e "s|__DB_PORT__|${ECOFARM_DB_PORT}|g" \
  -e "s|__DB_NAME__|${ECOFARM_DB_NAME}|g" \
  -e "s|__DB_USER__|${ECOFARM_DB_USER}|g" \
  -e "s|__DB_PASSWORD__|${ECOFARM_DB_PASSWORD}|g" \
  backend/ecofarm-ds.xml.template > backend/deployments/ecofarm-ds.xml
chmod 640 backend/deployments/ecofarm-ds.xml

echo "==> Build WAR"
( cd "${ROOT}/.." && ./mvnw -q -B -DskipTests package )
rm -f backend/deployments/ecofarm_backend-1.0-SNAPSHOT.war \
      backend/deployments/ecofarm_backend-1.0-SNAPSHOT.war.* \
      backend/deployments/ROOT.war.failed \
      backend/deployments/ROOT.war.undeployed
cp "${ROOT}/../target/ecofarm_backend-1.0-SNAPSHOT.war" backend/deployments/ROOT.war
ls -lh backend/deployments/ROOT.war

echo "==> Build backend image"
docker compose build backend

echo "==> Khoi dong stack"
docker compose up -d

echo "==> Cap nhat nginx"
install -m 644 nginx/ecofarm.aguphy.id.vn.conf /etc/nginx/sites-available/ecofarm.aguphy.id.vn.conf
ln -sfn /etc/nginx/sites-available/ecofarm.aguphy.id.vn.conf /etc/nginx/sites-enabled/ecofarm.aguphy.id.vn.conf
nginx -t
systemctl reload nginx

echo "==> Xong"
