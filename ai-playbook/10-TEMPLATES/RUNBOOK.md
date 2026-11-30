# RUNBOOK — <Tên hệ thống>

> Mẫu: copy thành `docs/RUNBOOK.md`. Người trực đọc file này lúc 2 giờ sáng phải làm được.

- Cập nhật lần cuối: <dd/mm/yyyy> · Người cập nhật: <tên>

---

## 1. Hệ thống ở đâu

| Thành phần | Giá trị |
|---|---|
| Tên miền | `<https://...>` |
| Máy chủ | `<ip>` · nhà cung cấp `<...>` |
| Đường dẫn | `<số>'` thư mục `/opt/<du-an>` |
| Container | `<tên>-backend`, `<tên>-db` |
| Cơ sở dữ liệu | `<db>@<host>:<cổng>` (không ghi mật khẩu vào đây) |
| Ai giữ quyền root | <tên, liên hệ> |
| Repo mã nguồn | <url> · nhánh chính `<main/master>` |

Mật khẩu, khoá: nằm ở `<nơi lưu an toàn: 1Password/Bitwarden/hộp thư quản trị>`.

---

## 2. Năm lệnh hay dùng

```bash
# xem log ứng dụng
docker logs --tail 100 <ten>-backend

# xem log file trong container
tail -f /opt/<du-an>/backend/logs/server.log

# khởi động lại
docker restart <ten>-backend

# sao lưu ngay
pg_dump -Fc "$DB_URL" > /opt/backups/manual-$(date +%F-%H%M).dump

# kiểm tra sức khoẻ
curl -s -o /dev/null -w "%{http_code}\n" https://<ten-mien>/          # 200
curl -s -o /dev/null -w "%{http_code}\n" https://<ten-mien>/api/v1/health  # 200/401
```

---

## 3. Deploy và rollback

```bash
# deploy: gộp vào nhánh chính; CI tự chạy (xem .github/workflows/deploy.yml)
# deploy tay khi CI hỏng:
cd /opt/<du-an>
cp backend/deployments/ROOT.war backups/ROOT.war.$(date +%Y%m%d-%H%M%S)
scp <bản mới> root@<ip>:/opt/<du-an>/backend/deployments/ROOT.war
docker restart <ten>-backend

# rollback
ls -1 backups/                                  # chọn bản trước sự cố
cp backups/ROOT.war.<moc> backend/deployments/ROOT.war
tar -xzf backups/frontend-dist.<moc>.tar.gz -C frontend/
docker restart <ten>-backend
```

---

## 4. Sự cố thường gặp → xem ở đâu

| Hiện tượng | Bước đầu tiên |
|---|---|
| Trang trắng / 502 | `docker ps` → `docker logs --tail 100` → `docker compose config` |
| Đăng nhập được, API toàn 401 | cookie `SameSite/Secure`, hạn token, giờ máy chủ, khoá JWT có bị đổi |
| Chậm dần | log request > 1,5 s → `EXPLAIN ANALYZE` → thiếu index / N+1 |
| Số liệu lệch giữa 2 màn | tìm nơi thứ hai cùng tính, sửa về một nguồn |
| Ổ đĩa đầy | `du -sh /opt/* \| sort -h` → xoay/nén log → `docker image prune -a` |
| Deploy xong vẫn thấy bản cũ | bundle cũ trong cache: kiểm tên file JS mới, đừng cache `index.html` |

Chi tiết: `ai-playbook/08-OPERATIONS.md` §3.

---

## 5. Việc định kỳ

| Việc | Nhịp | Ai |
|---|---|---|
| Kiểm sao lưu có file mới | hằng ngày (tự động) | cron + cảnh báo |
| Kiểm ổ đĩa, dung lượng log | hằng tuần | người trực |
| **Thử khôi phục** từ backup | hằng tháng | người trực |
| Cập nhật phụ thuộc bảo mật | hằng quý | người phát triển |
| Xem lại ADR cũ có còn đúng | hằng quý | người phát triển |

---

## 6. Liên hệ khi sự cố

| Thứ tự | Ai | Việc phụ trách | Liên hệ |
|---|---|---|---|
| 1 |  | máy chủ, deploy | |
| 2 |  | mã nguồn | |
| 3 |  | người đặt hàng / nghiệp vụ | |
