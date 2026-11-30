# AI Playbook — bộ tài liệu để AI làm đúng từ đầu đến hoàn thiện một hệ thống

Bộ này là **quy trình + luật + mẫu** để giao việc cho AI (Claude Code, Codex, Cursor…)
xây một hệ thống phần mềm từ con số 0 tới lúc chạy production, và để nhiều phiên AI
khác nhau làm tiếp mà không lệch.

Không phải tài liệu lý thuyết: mỗi file là việc phải làm, kèm dấu hiệu "xong" và
lỗi thường gặp đã trả giá thật.

---

## 1. Cách dùng (3 bước)

**Bước 1 — Copy thư mục này vào dự án mới**

```bash
cp -r ai-playbook /duong/dan/du-an-moi/
cd /duong/dan/du-an-moi && mv ai-playbook docs/ai-playbook
```

**Bước 2 — Mở phiên AI và nạp luật trước khi giao việc**

```
Đọc docs/ai-playbook/README.md, 00-RULES.md và 01-DISCOVERY.md.
Làm đúng thứ tự trong README. Hỏi tôi những gì còn thiếu, không tự đoán.
```

**Bước 3 — Giao việc theo vòng, mỗi vòng một mục tiêu**

```
Vòng này: làm bước 2 (kiến trúc) cho module kho hàng.
Đầu vào: docs/brd.md. Đầu ra: docs/adr/0002-kho-hang.md + cấu trúc thư mục.
Xong thì báo: đã làm gì, bằng chứng (lệnh/đường dẫn), còn gì chưa.
```

Quy tắc bất di bất dịch: **mỗi vòng một mục tiêu**, xong mới sang vòng sau.

---

## 2. Thứ tự bắt buộc

| Bước | File | Đầu ra bắt buộc | Cổng kiểm soát |
|---|---|---|---|
| 0 | `00-RULES.md` | AI đã nạp luật | AI nhắc lại được 5 luật chính |
| 1 | `01-DISCOVERY.md` | `docs/brd.md`, danh sách actor + quyền, danh sách màn hình | Người đặt hàng ký xác nhận phạm vi |
| 2 | `02-ARCHITECTURE.md` | `docs/adr/0001-kien-truc.md`, cây thư mục, quy ước tên | Chạy được "hello world" cả FE và BE |
| 3 | `03-DATA.md` | `docs/schema.md`, migration đầu tiên, dữ liệu mẫu | Tạo DB từ 0 bằng 1 lệnh |
| 4 | `04-BACKEND.md` | API đầu tiên + `docs/api-contract.md` | curl đúng 200/400/401/403/404 |
| 5 | `05-FRONTEND.md` | 1 màn hình thật + token giao diện | 390px và 1440px không tràn ngang |
| 6 | `06-TESTING.md` | Biên bản kiểm chứng `docs/verification/*.md` | Có ảnh + số đo, không phải "em nghĩ là chạy" |
| 7 | `07-DEPLOY.md` | Chạy được trên server thật, có backup | Deploy lại lần 2 vẫn sạch |
| 8 | `08-OPERATIONS.md` | Log gọn, có giám sát, có kịch bản sự cố | Log 1 ngày < 5 MB, lỗi thật vẫn thấy |
| — | `09-PROMPTS.md` | Mẫu câu lệnh cho từng bước | Dùng thay vì tự nghĩ prompt |
| — | `CHECKLIST.md` | Danh sách kiểm trước khi báo xong | Không tick hết thì chưa xong |
| — | `10-TEMPLATES/` | Mẫu BRD, ADR, API contract, biên bản, AGENT.md | Copy rồi điền, không tự bịa cấu trúc |

Đi ngược thứ tự là nguồn gốc của 90% việc làm lại: viết UI khi chưa chốt dữ liệu,
viết API khi chưa chốt quyền, deploy khi chưa có migration.

---

## 3. Cấu trúc thư mục chuẩn của một dự án dùng playbook

```
du-an/
├─ docs/
│  ├─ ai-playbook/           ← thư mục này (không sửa khi đang làm dự án)
│  ├─ brd.md                 ← bước 1
│  ├─ schema.md              ← bước 3
│  ├─ api-contract.md        ← bước 4
│  ├─ adr/0001-*.md          ← quyết định kiến trúc, mỗi lần đổi ghi 1 file
│  └─ verification/*.md      ← biên bản kiểm chứng từng đợt
├─ backend/                  ← hoặc tên theo nghiệp vụ
├─ frontend/
├─ deploy/                   ← docker-compose, nginx, script
├─ .github/workflows/        ← CI/CD
├─ AGENT.md                  ← luật riêng của dự án (sinh ra từ 10-TEMPLATES/PROJECT-AGENT.md)
└─ README.md                 ← cách chạy trong 5 lệnh
```

`AGENT.md` ở gốc dự án là bản **cụ thể hoá** của playbook: vẫn giữ luật chung, thêm
tên bảng, cổng, tài khoản mẫu, lệnh build của dự án đó. AI luôn đọc file này trước.

---

## 4. Ba thói quen quyết định chất lượng

1. **Bằng chứng thay cho lời khẳng định.** Không có lệnh đã chạy + đầu ra + ảnh chụp
   thì không được nói "đã xong".
2. **Một vòng một mục tiêu.** Gộp 5 việc vào một vòng thì AI sẽ làm 5 việc nửa vời.
3. **Ghi lại quyết định.** Mỗi lần đổi kiến trúc/dữ liệu, một file ADR ngắn: bối cảnh,
   lựa chọn, lý do, hệ quả. Sáu tháng sau chỉ có ADR mới trả lời được "sao lại làm thế".

---

## 5. Giữ playbook sống

- Sau mỗi dự án, thêm **một dòng** vào mục "Lỗi đã trả giá" của file tương ứng.
- Luật nào bị vi phạm 2 lần → nâng thành luật cứng trong `00-RULES.md`.
- Không thêm file mới nếu nội dung chỉ dài 5 dòng: gộp vào file đang có.
- Khi playbook > 15 file, bắt đầu tách theo miền nghiệp vụ thay vì theo bước.

---

## 6. Playbook này KHÔNG dành cho

- Sửa một lỗi nhỏ trong dự án đã ổn định (đọc `AGENT.md` là đủ).
- Viết script một lần dùng rồi bỏ.
- Việc cần quyết định pháp lý/tài chính — AI không thay người ký.

---

## 7. Danh sách file

```
README.md            ← bạn đang đọc
00-RULES.md          luật bắt buộc, hợp đồng giữa người giao việc và AI
01-DISCOVERY.md      khảo sát, chốt phạm vi, actor, tiêu chí nghiệm thu
02-ARCHITECTURE.md   kiến trúc, phân lớp, cấu trúc thư mục, ADR
03-DATA.md           dữ liệu, schema, migration, dữ liệu mẫu
04-BACKEND.md        chuẩn API: response, lỗi, quyền, audit, bẫy JPA
05-FRONTEND.md       chuẩn giao diện: token, breakpoint, trạng thái, bẫy cuộn
06-TESTING.md        kiểm thử thật, bằng chứng, biên bản
07-DEPLOY.md         docker, nginx, CI/CD, backup, rollback
08-OPERATIONS.md     log, giám sát, sự cố, sao lưu định kỳ
09-PROMPTS.md        mẫu prompt cho từng bước
CHECKLIST.md         danh sách kiểm tổng hợp
10-TEMPLATES/        brd.md, adr.md, api-contract.md, verification.md, PROJECT-AGENT.md
```
