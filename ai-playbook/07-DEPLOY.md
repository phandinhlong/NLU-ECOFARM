# 07 — TRIỂN KHAI

Mục tiêu: bấm một lần là lên production, và bấm sai thì quay lại được trong 2 phút.
Đầu ra: hệ thống chạy trên tên miền thật, có backup, có CI/CD.

Nguyên tắc: **mọi bước deploy phải làm lại được bằng máy**, không có bước "gõ tay trên
server". Việc gõ tay hôm nay là sự cố của người trực hôm sau.

---

## 1. Ba môi trường, ba mục đích

| Môi trường | Dùng để | Dữ liệu |
|---|---|---|
| `dev` | viết mã, thử nhanh | dữ liệu mẫu, xoá được |
| `staging` | thử trước khi lên thật, tập deploy | bản sao đã ẩn thông tin |
| `prod` | người dùng thật | thật, sao lưu hằng ngày |

Dự án nhỏ có thể bỏ `staging`, nhưng phải có **một máy khác dev** để thử deploy trước
lần đầu tiên.

---

## 2. Docker Compose tối thiểu (đã dùng thật)

```yaml
name: <du-an>
services:
  db:
    image: postgres:16-alpine
    restart: unless-stopped
    environment:
      POSTGRES_DB: ${DB_NAME:?phai set}
      POSTGRES_PASSWORD: ${DB_PASSWORD:?phai set}
    volumes:
      - ./postgres/data:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U postgres"]
      interval: 10s
      retries: 12
    logging: { driver: json-file, options: { max-size: "10m", max-file: "2" } }

  backend:
    build: ./backend
    container_name: <du-an>-backend
    restart: unless-stopped
    depends_on: { db: { condition: service_healthy } }
    environment:
      DB_HOST: db
      DB_PASSWORD: ${DB_PASSWORD:?phai set}
      APP_PROFILE: prod
    volumes:
      - ./backend/deployments:/opt/app/deployments   # bản build
      - ./backend/logs:/opt/app/log              # log ra ngoài container
      - ./backend/uploads:/data/uploads          # tệp người dùng
    ports:
      - "127.0.0.1:8081:8080"                    # chỉ loopback, nginx là cửa ngõ
    logging: { driver: json-file, options: { max-size: "10m", max-file: "3" } }

networks: { <du-an>: { name: <du-an>-network } }
```

Bốn chi tiết hay bỏ sót và đều gây sự cố:

1. `:?phai set` — thiếu biến thì container dừng ngay, không chạy với cấu hình rỗng.
2. `logging.options.max-size` — thiếu thì log container phình tới khi đầy ổ đĩa.
3. Log và tệp người dùng là **volume ra ngoài** — không thì mất khi tạo lại container.
4. Cổng chỉ mở trên `127.0.0.1` — không thì lộ API trực tiếp ra internet.

---

## 3. Nginx: một cửa ngõ

```nginx
server {
    listen 443 ssl http2;
    server_name <ten-mien>;

    root /opt/<du-an>/frontend/dist;
    index index.html;

    location / { try_files $uri $uri/ /index.html; }        # SPA

    location /api/ {
        proxy_pass http://127.0.0.1:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        client_max_body_size 20m;                          # upload
    }

    location ~* \.(js|css|woff2|png|jpg|svg)$ {
        expires 30d;
        add_header Cache-Control "public, immutable";
    }
}
```

Bốn việc nginx phải làm đúng:

- `try_files … /index.html` — thiếu thì F5 ở đường dẫn con là 404.
- `client_max_body_size` — thiếu thì upload từ 1 MB trở lên bị 413.
- Chuyển `X-Forwarded-For`/`X-Forwarded-Proto` — thiếu thì log toàn IP nội bộ, cookie
  `Secure` không hoạt động.
- Gzip/brotli cho JS/CSS — thiếu thì trang tải chậm gấp 3–4 lần.

---

## 4. Trình tự deploy (thứ tự quan trọng)

```
1. Sao lưu bản đang chạy      (WAR/bản build cũ + mốc thời gian)
2. Chạy migration             (trước khi app mới phục vụ request)
3. Đẩy bản mới                (ghi đè hoặc thư mục phiên bản)
4. Khởi động lại app          (hoặc chuyển traffic sang bản mới)
5. Kiểm tra sức khoẻ          (trang chủ 200, API trả 401 khi chưa đăng nhập)
6. Kiểm tra thật 1 luồng      (đăng nhập + 1 hành động chính)
7. Ghi lại: phiên bản nào, lúc nào, ai
```

Sai thứ tự hay gặp: khởi động app trước rồi mới chạy migration → app đọc bảng chưa có
và chết; kiểm tra sức khoẻ chỉ `curl /` nên không phát hiện API hỏng.

---

## 5. CI/CD: gộp vào nhánh chính là lên production

```yaml
on:
  push: { branches: [main, master] }
  workflow_dispatch:
concurrency: { group: <du-an>-prod, cancel-in-progress: false }

jobs:
  verify:   # mvnw test + npm test — đỏ thì không đi tiếp
  build:    # đóng gói, lưu artifact
  deploy:   # sao lưu → đẩy → khởi động lại → kiểm tra → in hướng dẫn rollback
```

Bắt buộc trong job deploy:

- `environment: production` — sau này thêm người duyệt bằng một dòng.
- Khoá SSH để trong **secret**, không trong mã; `ssh-keyscan` ghi `known_hosts`.
- **Sao lưu trước khi ghi đè** — không có backup thì không có rollback.
- Sức khoẻ kiểm bằng vòng lặp có giới hạn (ví dụ 30 lần × 10 s), thất bại thì in lệnh
  rollback ra log.
- Không deploy song song (`concurrency`), tránh hai bản ghi đè nhau.

Bộ secret tối thiểu: `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY`;
tuỳ chọn: `DEPLOY_PORT`, `DEPLOY_PATH`, `SITE_URL`.

Tạo khoá cho runner:

```bash
ssh-keygen -t ed25519 -C "ci-<du-an>" -f ~/.ssh/ci_deploy -N ""
ssh-copy-id -i ~/.ssh/ci_deploy.pub <user>@<host>
# dán nội dung ~/.ssh/ci_deploy vào secret DEPLOY_SSH_KEY
```

---

## 6. Rollback: viết sẵn, đừng nghĩ lúc đang cháy

```bash
cd /opt/<du-an>
ls -1 backups/                              # chọn bản gần nhất trước sự cố
cp backups/ROOT.war.<moc-thoi-gian> backend/deployments/ROOT.war
tar -xzf backups/frontend-dist.<moc>.tar.gz -C frontend/ --strip-components=1
docker restart <du-an>-backend
curl -s -o /dev/null -w "%{http_code}\n" https://<ten-mien>/
```

Điều kiện để rollback dùng được: migration phải **tương thích ngược** (thêm cột thì
được, đổi tên/xoá cột thì bản cũ sẽ chết). Nếu buộc phải phá vỡ, ghi rõ trong ADR và
chuẩn bị migration ngược.

---

## 7. Kiểm tra sau deploy (dán vào biên bản)

```bash
curl -s -o /dev/null -w "trang chủ: %{http_code}\n"  https://<ten-mien>/
curl -s -o /dev/null -w "/login:    %{http_code}\n"  https://<ten-mien>/login
curl -s -o /dev/null -w "api:       %{http_code}\n"  https://<ten-mien>/api/v1/auths/profile  # 401 là đúng
docker logs --tail 30 <du-an>-backend | grep -c ERROR
df -h / | tail -1
```

Số 401 ở API là dấu hiệu **tốt**: chứng minh API còn sống và đang chặn người lạ.
Nếu thấy 200 thì có vấn đề về quyền; 502 thì app chưa lên; 000 thì nginx/TLS hỏng.

---

## 8. Cổng kiểm soát bước 7

- [ ] `.env.example` đầy đủ; `docker compose config` không lỗi.
- [ ] nginx đúng 4 việc ở mục 3; F5 ở đường dẫn con không 404.
- [ ] Có script deploy chạy lại được; lần thứ hai vẫn sạch.
- [ ] Đã thử rollback **một lần** trên môi trường thật (hoặc staging).
- [ ] CI/CD chạy khi gộp nhánh; job verify đỏ thì không deploy.
- [ ] Dung lượng ổ đĩa còn ≥ 20%; log đã có giới hạn.

---

## 9. Lỗi đã trả giá

- **Deploy không backup** → bản mới lỗi, không có gì để quay lại.
- **Quên `client_max_body_size`** → ảnh minh chứng 3 MB không tải lên được.
- **Không đặt `max-size` cho log docker** → container log chiếm chục GB.
- **`docker restart` mà không chờ** → kiểm tra sức khoẻ chạy lúc app chưa lên, báo fail giả.
- **Migration chạy sau khi app đã phục vụ** → 500 hàng loạt trong 30 giây.
- **Sửa trực tiếp trên server** → lần deploy sau ghi đè mất, không ai biết đã sửa gì.
