# Dọn log — vì sao "thông báo đổ ra" và đã sửa gì

## Hiện tượng

Chạy local rồi lên production, terminal / `docker logs` đầy thông báo, cuộn không kịp,
lỗi thật bị che mất.

## Đo được trước khi sửa

| Nơi | Kích thước | Thành phần |
|---|---|---|
| Local `server.log` | **100 MB · 563.755 dòng** (thư mục log còn 745 MB vì luỹ kế các ngày) | 490.530 DEBUG · 70.859 INFO · 238 WARN · 6 ERROR |
| Prod `server.log` | 252 KB · 1.806 dòng | 736 dòng `LoggingFilter` |
| Prod `docker logs` | `json-file`, **không giới hạn** | tăng mãi |

Nguồn gây ngập:

1. `standalone.xml` (WildFly local) đặt `logger org.jboss.resteasy = DEBUG`
   → **386.638 dòng** "MessageBodyWriter/Provider" cho mỗi request.
2. `log4j2.xml` đặt `DEBUG` cho cả package dự án, `TRACE` cho tham số JDBC.
3. `LoggingFilter` ghi **2 dòng INFO cho mỗi request** (`[Incoming]`, `[Outgoing]`)
   → 69.846 dòng.
4. `AuthTokenInterceptor` ghi `INFO "public api"` cho mọi endpoint công khai.
5. `TraceFacadeImpl` ghi `INFO "getTrace code=…"` cho mỗi lượt quét QR.
6. Docker `json-file` không đặt `max-size` → log container phình vô hạn.

## Đã sửa

| Chỗ | Trước | Sau |
|---|---|---|
| `LoggingFilter` | 2 dòng INFO / request | chỉ ghi 4xx (trừ 401/403), 5xx, request > 1.500 ms. Cờ `-Decofarm.http.access-log=full` để soi lại toàn bộ |
| `AuthTokenInterceptor` | `INFO "public api"` | `debug` |
| `TraceFacadeImpl` | `INFO "getTrace code=…"` | `debug` (lượt quét đã nằm trong `qr_scan_logs`) |
| `log4j2.xml` | app DEBUG, Hibernate DEBUG/TRACE | app INFO, Hibernate WARN, RESTEasy/Jersey WARN |
| `standalone.xml` (local) | `org.jboss.resteasy = DEBUG` | `INFO` |
| `docker-compose.yml` (prod) | json-file không giới hạn | `max-size 10m`, backend `max-file 3`, db `max-file 2` |
| Log cũ trên máy dev | 745 MB | đã xoá, chỉ còn log hiện tại |

## Kiểm thử thật

**Local**
```
10 request 401 (chưa đăng nhập)      → 0 dòng log
15 request API + 15 lượt tra cứu QR  → 0 dòng log
1 request sai dữ liệu (400)          → đúng 1 dòng:
   INFO LoggingFilter [Request] POST /batches [Status: 400] (took 12 ms)
```

**Production** (`https://ecofarm.aguphy.id.vn`, đã deploy WAR mới)
```
20 request (10 API + 10 trang chủ)   → 0 dòng log mới trong docker logs
server.log sau restart               → chỉ còn khối khởi động WildFly
site 200 · /api/v1/auths/profile 401 (đúng, chưa đăng nhập)
```

Lỗi thật vẫn được ghi: 5xx → `error` (kèm thời gian xử lý), 4xx → `info`,
request chậm > 1,5 s → `info` — đủ để tìm nguyên nhân mà không cần bật DEBUG.

## Ghi chú

- Prod: đã sao lưu `backups/docker-compose.yml.*` và `backups/ROOT.war.*` trước khi đổi.
- Mức log đã ghi thành quy ước ở `AGENT.md` §4.9 để lần sau không lặp lại.
- Nếu vẫn thấy thông báo ở nơi khác (console trình duyệt, popup lỗi trên giao diện) thì
  đó là việc khác — cần ảnh chụp cụ thể để xử lý tiếp.
