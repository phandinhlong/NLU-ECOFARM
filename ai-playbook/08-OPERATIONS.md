# 08 — VẬN HÀNH

Mục tiêu: khi có sự cố, người trực tìm được nguyên nhân trong 10 phút.
Đầu ra: log gọn và đọc được, có giám sát, có kịch bản cho 6 sự cố hay gặp.

Vận hành tốt là **không phải xem log** vì hệ thống yên. Chỉ khi có việc mới phải mở,
và lúc mở thì phải thấy ngay cái cần thấy.

---

## 1. Chính sách log

| Mức | Ghi khi | Ví dụ |
|---|---|---|
| `error` | hỏng chức năng | không gửi được mail, không neo được chuỗi, 5xx |
| `warn` | bất thường nhưng vẫn chạy | thử lại lần 2, dữ liệu cũ, lệch số nhỏ |
| `info` | mốc nghiệp vụ | tạo lô, ký tem, duyệt nhật ký, xuất kho |
| `debug` | vòng lặp nội bộ, mỗi request | tắt ở môi trường thật |

**Cấm ở mức info trở lên:**

- một dòng cho mỗi request (chỉ log 4xx/5xx và request chậm > 1,5 s),
- một dòng cho mỗi lượt xem trang công khai hay mỗi lượt quét mã,
- SQL và tham số truy vấn,
- mật khẩu, token, số thẻ, nội dung tệp.

Mọi dòng log của một request mang cùng `requestId`; trả `X-Request-Id` về client để
người dùng đọc mã lỗi cho người trực.

**Số đo để biết log đang sai:** một dự án nhỏ, lưu lượng vừa, log phải < 5 MB/ngày.
Thấy 100 MB là log đang ghi thứ không ai đọc.

Thiết lập tối thiểu:

- Ứng dụng: một handler ra file, mức INFO, xoay theo ngày hoặc theo dung lượng (20 MB).
- Container: `max-size 10m`, `max-file 3`.
- Máy chủ: `logrotate` cho thư mục log của ứng dụng (`copytruncate`), giữ 14 bản.

---

## 2. Giám sát tối thiểu (không cần hệ thống lớn)

| Cái gì | Cách kiểm | Ngưỡng báo động |
|---|---|---|
| Trang chủ | HTTP 200 | 2 lần liên tiếp khác 200 |
| API còn sống | `/api/v1/<endpoint công khai>` trả 401 | 502/000 |
| Cơ sở dữ liệu | `pg_isready` hoặc healthcheck compose | unhealthy > 1 phút |
| Ổ đĩa | `df -h` | còn < 20% |
| Bộ nhớ | `free -m`, `docker stats` | swap tăng liên tục |
| Lỗi ứng dụng | đếm `ERROR` trong log theo giờ | > 10 lỗi/giờ |
| Sao lưu | file backup mới nhất | cũ hơn 30 giờ |

Cách rẻ nhất: một cron 5 phút gọi 2 lệnh curl + `df`, sai thì gửi mail/Telegram.
Không có giám sát thì người phát hiện sự cố luôn là khách hàng.

---

## 3. Sáu sự cố và cách xử lý trong 10 phút

### 3.1 Trang trắng / 502
```
1. docker ps                      → container còn chạy?
2. docker logs --tail 100 <app>   → lỗi khởi động? thiếu biến môi trường?
3. docker compose config          → biến :?phai set đã có giá trị?
4. curl -I http://127.0.0.1:<cổng>/ → app trả lời trực tiếp không?
5. nginx -t && systemctl status nginx
```

### 3.2 Đăng nhập được nhưng mọi API 401
Sai lệch cookie/domain: kiểm `SameSite`/`Secure` (phải `None` + `Secure` khi FE và BE
khác tên miền), thời hạn token, đồng hồ máy chủ lệch, và biến môi trường khoá JWT có
bị đổi giữa hai lần deploy.

### 3.3 API chậm dần
```
1. Bật log request chậm (đã có sẵn: > 1,5 s) → xem đường dẫn nào chậm
2. EXPLAIN ANALYZE câu truy vấn đó  → thiếu index?
3. Kiểm N+1: 20 dòng mà hàng trăm câu SQL
4. Kiểm kích thước response: có trả cả cột/tệp không cần?
```

### 3.4 Số liệu lệch giữa hai màn hình
Tìm nơi **thứ hai** cùng tính. Sửa để chỉ một nơi tính, nơi khác đọc lại. Ghi ADR.
Đừng sửa con số hiển thị — sửa nguồn.

### 3.5 Ổ đĩa đầy
```
du -sh /opt/* /var/lib/docker/* | sort -h | tail
docker system df ; docker image prune -a --filter "until=168h"
# log: xoay + nén, đặt lại max-size cho container
```

### 3.6 Deploy xong nhưng tính năng mới không có
Trình duyệt còn giữ bundle cũ: kiểm tên file JS mới có trong `dist/` và trong HTML;
nếu đúng thì `try_files`/cache header sai (đừng cache `index.html`).

---

## 4. Sao lưu và khôi phục (phải thử, không chỉ viết)

```bash
# sao lưu hằng ngày (cron 02:00)
pg_dump -Fc "$DB_URL" > /opt/backups/db-$(date +%F).dump
find /opt/backups -name 'db-*.dump' -mtime +14 -delete

# THỬ KHÔI PHỤC mỗi tháng một lần, trên DB tạm
createdb restore_test
pg_restore -d restore_test /opt/backups/db-<ngày>.dump
psql -d restore_test -c "select count(*) from <bảng_chính>"
dropdb restore_test
```

Không thử khôi phục thì không biết bản sao lưu có dùng được không. Đây là việc bị bỏ
qua nhiều nhất và cũng đắt nhất khi cần.

---

## 5. Bàn giao

Một trang `docs/RUNBOOK.md` cho người tiếp nhận:

- Hệ thống chạy ở đâu, tên miền, IP, ai giữ quyền.
- 5 lệnh hay dùng: xem log, restart, sao lưu, khôi phục, deploy.
- Tài khoản quản trị đầu tiên lấy ở đâu (không ghi mật khẩu vào repo).
- Việc định kỳ: sao lưu (ngày), kiểm ổ đĩa (tuần), thử khôi phục (tháng),
  cập nhật phụ thuộc bảo mật (quý).
- Ai gọi khi sự cố, theo thứ tự nào.

---

## 6. Cổng kiểm soát bước 8

- [ ] Log 1 ngày < 5 MB với lưu lượng thật; lỗi thật vẫn thấy kèm `requestId`.
- [ ] Có cron giám sát và đã thử tắt app để xem có cảnh báo.
- [ ] Sao lưu tự động tồn tại; **đã thử khôi phục** một lần.
- [ ] Ổ đĩa còn ≥ 20%; log đã có giới hạn ở cả app và container.
- [ ] `docs/RUNBOOK.md` có đủ 5 mục ở phần 5.

---

## 7. Lỗi đã trả giá

- **Log mỗi request** → 100 MB/ngày, lỗi thật bị 490.000 dòng DEBUG che mất.
- **Bật DEBUG cho thư viện** (RESTEasy/Hibernate) rồi quên tắt → log phình, chậm.
- **Không có cảnh báo** → biết hệ thống chết vì khách gọi điện.
- **Sao lưu nhưng chưa từng khôi phục** → đến lúc cần mới biết file hỏng.
- **Đổi khoá JWT khi deploy** → toàn bộ người dùng bị đăng xuất, tưởng hệ thống lỗi.
- **Xoá log để "cho gọn"** → mất dấu vết đúng lúc cần điều tra.
