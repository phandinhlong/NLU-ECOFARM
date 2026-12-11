# EcoFarm Deploy

## Cấu trúc
```
deploy/
├── docker-compose.yml          # Coolify-ready (Traefik labels)
├── .env.example                # Template biến môi trường
├── backend/Dockerfile          # WildFly 32 + Maven build WAR
├── frontend/Dockerfile         # Node 22 build + Nginx serve
└── postgres/init/01-extensions.sql
```

---

## Deploy lên Coolify

### 1. Tạo project trên Coolify
- New Resource → Docker Compose
- Repository: trỏ repo này
- Compose file: `deploy/docker-compose.yml`
- Base directory: `/` (root project)

### 2. Cấu hình Environment Variables (Coolify UI)
Vào **Environment Variables** tab, thêm:

| Variable | Value | Required |
|----------|-------|----------|
| `DB_NAME` | `ecofarm_db` | ✅ |
| `DB_USER` | `postgres` | ✅ |
| `DB_PASSWORD` | `strong_random_password` | ✅ |
| `JWT_SECRET` | `very_long_random_string_64+` | ✅ |
| `BESU_BOOTNODE` | `enode://...@172.28.0.11:30303` | ✅ |
| `BESU_RPC_URL` | `http://besu-node-1:8545` | ✅ |
| `BESU_CHAIN_ID` | `1337` | ✅ |

### 3. Domain & SSL
- Coolify tự cấp Let's Encrypt SSL
- Traefik labels trong compose đã config routing:
  - `PathPrefix(/api)` → backend:8080
  - `PathPrefix(/health)` → backend:8080
  - `PathPrefix(/)` → frontend:80

### 4. Deploy
- Bấm **Deploy**
- Coolify sẽ build images, pull Besu/Postgres, khởi động stack

---

## Lần đầu: Lấy Besu Bootnode

Sau deploy đầu tiên, Besu node-1 sẽ generate enode. Cần cập nhật `BESU_BOOTNODE`:

```bash
# Xem log besu-node-1 trên Coolify (hoặc SSH vào server)
docker logs ecofarm-besu-node-1 | grep "enode://"
# Copy enode ID (ví dụ: enode://abc123@172.28.0.11:30303)

# Cập nhật trong Coolify Environment Variables
BESU_BOOTNODE=enode://abc123@172.28.0.11:30303

# Redeploy besu-node-2,3,4 (Coolify: restart services)
```

---

## Local Development (không dùng Coolify)

```bash
cd /path/to/NLU-ECOFARM

cp deploy/.env.example deploy/.env
# edit deploy/.env

mkdir -p ecofarm_backend/block_chain/node-data-1

docker compose -f deploy/docker-compose.yml up -d --build

# Lấy bootnode, cập nhật .env, restart node 2-4
docker compose -f deploy/docker-compose.yml logs besu-node-1 | grep enode://
docker compose -f deploy/docker-compose.yml up -d besu-node-2 besu-node-3 besu-node-4
```

---

## Truy cập sau khi deploy

| Service | URL |
|---------|-----|
| Frontend | `https://your-domain.coolify.io` |
| Backend API | `https://your-domain.coolify.io/api` |
| Health Check | `https://your-domain.coolify.io/health` |

---

## Rebuild

Coolify UI → Services → chọn service → **Rebuild**  
Hoặc push code mới → auto deploy nếu config webhook.

---

## Volumes (persistent data)

| Volume | Dùng cho |
|--------|----------|
| `postgres_data` | Database |
| `backend_uploads` | User uploads |
| `backend_logs` | WildFly logs |
| `besu_node1_data`...`besu_node4_data` | Blockchain data |

---

## Notes

- `context: ..` → build context là **root project** (NLU-ECOFARM)
- Besu nodes dùng fixed IP `172.28.0.11-14` trong network `ecofarm-net`
- Traefik labels tự động route: `/api/*` → backend, `/` → frontend
- SSL do Coolify/Traefik handle → không cần config nginx SSL