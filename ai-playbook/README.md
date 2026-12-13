# AI Playbook — bộ tài liệu để AI làm đúng từ đầu đến hoàn thiện một hệ thống

Bộ này là **quy trình + luật + mẫu + script** để giao việc cho AI (Claude Code, Codex,
Cursor…) xây một hệ thống phần mềm từ con số 0 tới lúc chạy production, và để nhiều
phiên AI khác nhau làm tiếp mà không lệch.

Tự chứa: copy **cả thư mục này** sang dự án mới, chạy 1 script là có đủ khung tài liệu.
Không phụ thuộc file nào bên ngoài.

---

## 1. Cách dùng (3 lệnh)

```bash
# 1. Copy thư mục vào dự án mới
mkdir -p /duong/dan/du-an-moi/docs
cp -r ai-playbook /duong/dan/du-an-moi/docs/

# 2. Tạo khung tài liệu (không ghi đè file đã có)
cd /duong/dan/du-an-moi && bash docs/ai-playbook/init-project.sh

# 3. Điền 3 file: AGENT.md · docs/brd.md · .env  → rồi giao việc cho AI
```

Script sinh ra: `AGENT.md`, `AGENT-LESSONS.md`, `README.md`, `.env` + `.env.example`,
`.gitignore`, `docs/{brd,schema,api-contract,RUNBOOK}.md`, `docs/adr/0001-kien-truc.md`,
`docs/verification/_mau.md`, `deploy/{docker-compose.yml,nginx-site.conf}`,
`.github/workflows/deploy.yml`.

Mở phiên AI và nạp luật trước khi giao việc:

```
Đọc docs/ai-playbook/README.md, 00-RULES.md và 01-DISCOVERY.md, và AGENT.md.
Cho tôi biết đang ở bước nào và cần hỏi tôi gì. Không viết mã ở lượt này.
```

Mỗi vòng sau giao việc theo mẫu ở `09-PROMPTS.md`; kết thúc vòng bằng `CHECKLIST.md`.
Một vòng một mục tiêu, xong mới sang vòng sau.

---

## 2. Thứ tự bắt buộc

| Bước | File | Đầu ra bắt buộc | Cổng kiểm soát |
|---|---|---|---|
| 0 | `00-RULES.md` | AI đã nạp luật | AI nhắc lại được 5 luật chính |
| 1 | `01-DISCOVERY.md` | `docs/brd.md`, bảng actor × quyền, danh sách màn hình | Người đặt hàng xác nhận phạm vi |
| 2 | `02-ARCHITECTURE.md` | `docs/adr/0001`, cây thư mục, vỏ API | Chạy được "hello" cả hai đầu |
| 3 | `03-DATA.md` | `docs/schema.md`, migration đầu, seed | Tạo DB từ 0 bằng một lệnh |
| 4 | `04-BACKEND.md` | API đầu tiên + `docs/api-contract.md` | curl đủ 200/400/403/404 |
| 5 | `05-FRONTEND.md` | 1 màn hình thật + token giao diện | 390px và 1440px không tràn ngang |
| 6 | `06-TESTING.md` | `docs/verification/*.md` | Có ảnh + số đo, không phải "em nghĩ" |
| 7 | `07-DEPLOY.md` | Chạy trên server thật, có backup | Deploy lần 2 vẫn sạch, rollback được |
| 8 | `08-OPERATIONS.md` | Log gọn, có giám sát, `docs/RUNBOOK.md` | Log 1 ngày < 5 MB, lỗi thật vẫn thấy |
| — | `09-PROMPTS.md` | Mẫu câu lệnh cho từng bước | Dùng thay vì tự nghĩ prompt |
| — | `CHECKLIST.md` | Danh sách kiểm trước khi báo xong | Không tick hết thì chưa xong |

Đi ngược thứ tự là nguồn gốc của 90% việc làm lại: viết UI khi chưa chốt dữ liệu,
viết API khi chưa chốt quyền, deploy khi chưa có migration.

---

## 3. Cấu trúc dự án sau khi chạy `init-project.sh`

```
du-an/
├─ AGENT.md                  ← luật riêng của dự án (AI đọc đầu tiên)
├─ AGENT-LESSONS.md          ← bảng lỗi đã trả giá, ghi thêm dần
├─ README.md                 ← cách chạy trong 5 lệnh
├─ .env.example / .env       ← .env bị gitignore
├─ .gitignore
├─ docs/
│  ├─ ai-playbook/           ← thư mục này (không sửa khi đang làm dự án)
│  ├─ brd.md                 ← bước 1
│  ├─ schema.md              ← bước 3
│  ├─ api-contract.md        ← bước 4
│  ├─ RUNBOOK.md             ← bước 8
│  ├─ adr/0001-kien-truc.md  ← quyết định kiến trúc, mỗi lần đổi thêm 1 file
│  └─ verification/_mau.md   ← biên bản kiểm chứng
├─ deploy/                   ← docker-compose.yml, nginx-site.conf
├─ .github/workflows/deploy.yml
├─ backend/                  ← hoặc tên theo nghiệp vụ
└─ frontend/
```

---

## 4. Ba thói quen quyết định chất lượng

1. **Bằng chứng thay cho lời khẳng định.** Không có lệnh đã chạy + đầu ra + ảnh chụp
   thì không được nói "đã xong".
2. **Một vòng một mục tiêu.** Gộp 5 việc vào một vòng thì AI sẽ làm 5 việc nửa vời.
3. **Ghi lại quyết định.** Mỗi lần đổi kiến trúc/dữ liệu, một ADR ngắn: bối cảnh,
   lựa chọn, lý do, hệ quả. Sáu tháng sau chỉ có ADR mới trả lời được "sao lại làm thế".

---

## 5. Giữ playbook sống

- Sau mỗi dự án, thêm **một dòng** vào mục "Lỗi đã trả giá" của file tương ứng, hoặc
  vào `AGENT-LESSONS.md` của dự án.
- Luật nào bị vi phạm 2 lần → nâng thành luật cứng trong `00-RULES.md`.
- Không thêm file mới nếu nội dung chỉ dài 5 dòng: gộp vào file đang có.
- Khi playbook > 30 file, bắt đầu tách theo miền nghiệp vụ thay vì theo bước.

---

## 6. Playbook này KHÔNG dành cho

- Sửa một lỗi nhỏ trong dự án đã ổn định (đọc `AGENT.md` là đủ).
- Viết script một lần dùng rồi bỏ.
- Việc cần quyết định pháp lý/tài chính — AI không thay người ký.

---

## 7. Danh sách file (27 file: 13 quy trình + 14 mẫu, tự chứa)

**Quy trình**

| File | Nội dung |
|---|---|
| `README.md` | bạn đang đọc: cách dùng, thứ tự, cấu trúc |
| `00-RULES.md` | 10 luật cứng, mẫu báo cáo, khi nào hỏi, 10 bẫy |
| `01-DISCOVERY.md` | 19 câu hỏi khảo sát → brd, actor, tiêu chí nghiệm thu |
| `02-ARCHITECTURE.md` | phân lớp, cấu trúc thư mục, quy ước tên, vỏ API, ADR |
| `03-DATA.md` | cột chuẩn, migration, seed, 4 bẫy truy vấn, sao lưu |
| `04-BACKEND.md` | khuôn endpoint, 3 lớp quyền, audit, validate, ma trận curl |
| `05-FRONTEND.md` | token, breakpoint, bảng→thẻ, 6 trạng thái, 3 bẫy cuộn |
| `06-TESTING.md` | 3 tầng test, 6 phép thử E2E, biên bản kiểm chứng |
| `07-DEPLOY.md` | docker, nginx, thứ tự deploy, CI/CD, rollback |
| `08-OPERATIONS.md` | chính sách log, giám sát, 6 kịch bản sự cố, backup |
| `09-PROMPTS.md` | 11 mẫu prompt copy nguyên khối |
| `CHECKLIST.md` | kiểm trước khi báo xong + bảng tra 14 triệu chứng |
| `init-project.sh` | sinh khung tài liệu cho dự án mới |

**Mẫu (`10-TEMPLATES/`) — copy vào đâu**

| File | Đích trong dự án |
|---|---|
| `PROJECT-AGENT.md` | `AGENT.md` |
| `lessons.md` | `AGENT-LESSONS.md` |
| `README-project.md` | `README.md` |
| `brd.md` | `docs/brd.md` |
| `schema.md` | `docs/schema.md` |
| `api-contract.md` | `docs/api-contract.md` |
| `RUNBOOK.md` | `docs/RUNBOOK.md` |
| `adr.md` | `docs/adr/0001-*.md` |
| `verification.md` | `docs/verification/<việc>-<ngày>.md` |
| `env.example` | `.env.example` |
| `gitignore.txt` | `.gitignore` |
| `docker-compose.yml` | `deploy/docker-compose.yml` |
| `nginx-site.conf` | `/etc/nginx/sites-available/<du-an>` |
| `deploy-workflow.yml` | `.github/workflows/deploy.yml` |
