# AGENT.md — luật của dự án <TÊN DỰ ÁN>

> Mẫu: copy thành `AGENT.md` ở gốc dự án rồi điền. Đây là file **AI đọc đầu tiên**.
> Giữ ngắn (≤ 500 dòng); phần lý luận dài nằm trong `docs/ai-playbook/`.

---

## 1. Dự án là gì

<2–3 câu: hệ thống cho ai, giải việc gì, ai dùng chính.>

| Thành phần | Công nghệ | Cổng / đường dẫn |
|---|---|---|
| Backend |  | http://localhost:<cổng>/<context> |
| Frontend |  | http://localhost:<cổng> |
| Database |  | localhost:5432/<db> |
| Triển khai |  | <tên miền> |

---

## 2. Mười luật không thương lượng

1. Không bịa dữ liệu/chức năng; thiếu thì ghi "Chưa có dữ liệu".
2. Chưa chạy lệnh/mở trang/đọc log thì không nói "đã xong".
3. Một vòng một mục tiêu.
4. Không xoá dữ liệu, không đổi cấu hình server, không thao tác không hoàn tác được
   mà chưa hỏi.
5. Không sửa ứng dụng/dịch vụ ngoài dự án trên cùng máy chủ.
6. Không commit `.env`, khoá, mật khẩu; không in toàn bộ file cấu hình.
7. File ≤ 500 dòng; quá thì tách module.
8. Sửa gốc, không che lỗi (`catch {}`, hạ log, `if (test)`).
9. Lỗi lặp 2 lần → dừng, đọc mã nguồn/log đầy đủ, đổi hướng.
10. Báo cáo phải có mục "chưa kiểm được".

Chi tiết và mẫu báo cáo: `docs/ai-playbook/00-RULES.md`.

---

## 3. Lệnh thường dùng

```bash
# Backend
export JAVA_HOME=<đường dẫn JDK>
./mvnw -DskipTests package
./mvnw test
cp target/<app>.war <thư mục deploy>/

# Frontend
npm ci
npm run dev
npm run type-check
npm test
npm run build

# Database
<lệnh migration> / <lệnh seed>

# Kiểm tra nhanh
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:<cổng>/health
```

---

## 4. Tài khoản mẫu (chỉ môi trường dev)

| Vai trò | Email | Mật khẩu |
|---|---|---|
|  |  |  |

Mật khẩu môi trường thật **không** nằm trong repo.

---

## 5. Bản đồ mã nguồn

```
<backend>/
  modules/<miền>/          ← Resource → Facade → FacadeImpl
  infrastructure/service/  ← nghiệp vụ
  infrastructure/persistence/{entity,repository}/
  common/{dto,enums,exception}/
<frontend>/src/
  api/{clients,services,types}/
  components/{common,<miền>}/
  composables/ views/<miền>/ layouts/ router/ stores/ styles/
```

Quy ước tên, ranh giới tầng, vỏ response: `docs/ai-playbook/02-ARCHITECTURE.md`.

---

## 6. Quy ước của dự án này

| Việc | Quy ước |
|---|---|
| Ngôn ngữ giao diện | <tiếng Việt> |
| Ngôn ngữ mã lỗi/log/commit | tiếng Anh |
| Ngày giờ trên API | <ISO-8601 / epoch ms> |
| Phân trang | `page` từ 0, `size` mặc định 20, tối đa 100 |
| Đặt tên nhánh | `feat/<việc>`, `fix/<việc>` |
| Commit | `type(scope): việc đã làm` |
| Mã lỗi | <1000 người dùng, 2000 lô, ...> |

---

## 7. Định nghĩa "xong" của dự án này

- [ ] Chạy trên môi trường dev, có ảnh 390 và 1440.
- [ ] API mới: curl đủ 200/400/403/404; có test 403.
- [ ] Ghi audit cho mọi thao tác ghi.
- [ ] `docs/api-contract.md` cập nhật cùng lúc.
- [ ] Biên bản trong `docs/verification/` có 3 mục bắt buộc.
- [ ] Bộ test cũ vẫn xanh.

---

## 8. Bẫy riêng của dự án (điền dần khi gặp)

| Bẫy | Cách xử lý |
|---|---|
|  |  |

---

## 9. Khi cần trợ giúp

- Quy trình từ đầu đến cuối: `docs/ai-playbook/README.md`
- Mẫu prompt: `docs/ai-playbook/09-PROMPTS.md`
- Checklist trước khi báo xong: `docs/ai-playbook/CHECKLIST.md`
