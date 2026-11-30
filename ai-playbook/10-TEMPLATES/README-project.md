# <Tên dự án>

> Mẫu cho `README.md` ở gốc dự án. Mục tiêu: người mới chạy được trong 5 phút.

<1–2 câu: hệ thống làm gì, cho ai.>

---

## Chạy trong 5 lệnh

```bash
cp .env.example .env          # rồi điền giá trị (không commit file .env)
<lệnh dựng DB + migration>    # ví dụ: docker compose up -d db && ./mvnw liquibase:update
<lệnh chạy backend>           # ví dụ: ./mvnw quarkus:dev  |  docker compose up -d backend
<lệnh chạy frontend>          # ví dụ: npm ci && npm run dev
<lệnh mở>                     # http://localhost:5173
```

Tài khoản mẫu (chỉ môi trường dev): `<email>` / `<mật khẩu>`

---

## Thành phần

| Thư mục | Nội dung | Cổng |
|---|---|---|
| `backend/` | API, nghiệp vụ, migration | `<cổng>` |
| `frontend/` | giao diện | `<cổng>` |
| `deploy/` | docker compose, nginx | – |
| `docs/` | tài liệu dự án + `ai-playbook/` | – |

---

## Lệnh thường dùng

```bash
# kiểm thử
./mvnw test                 # backend
npm test                    # frontend
npm run type-check && npm run build

# chất lượng
grep -rn "console.log" frontend/src | head      # rác debug
wc -l <file>                                    # giữ ≤ 500 dòng

# deploy
<lệnh deploy hoặc: gộp vào nhánh chính để CI chạy>
```

---

## Tài liệu

| File | Nội dung |
|---|---|
| `AGENT.md` | luật làm việc với AI trong dự án này (đọc trước khi giao việc) |
| `docs/brd.md` | phạm vi, actor, quy tắc nghiệp vụ, tiêu chí nghiệm thu |
| `docs/schema.md` | sơ đồ dữ liệu, bảng cấm xoá cứng |
| `docs/api-contract.md` | hợp đồng API + bảng mã lỗi |
| `docs/adr/` | các quyết định kiến trúc |
| `docs/verification/` | biên bản kiểm chứng từng đợt |
| `docs/RUNBOOK.md` | vận hành: log, backup, sự cố, ai gọi khi lỗi |
| `docs/ai-playbook/` | quy trình 8 bước dùng lại cho mọi dự án |

---

## Môi trường

| Môi trường | Ứng dụng | Cơ sở dữ liệu |
|---|---|---|
| dev | localhost | localhost |
| staging | `<host>` | `<host>` |
| production | `<tên miền>` | `<host>` |

Biến môi trường: xem `.env.example`. Giá trị thật nằm trên server, **không** trong repo.
