# AGENT-LESSONS.md — Bảng lỗi đã gặp & dặn dò khi làm dự án

> Phần phụ lục của `AGENT.md` (quy chuẩn chính). Tách riêng để mỗi file gọn dưới 500
> dòng. Đọc `AGENT.md` trước, rồi tra **L1** khi gặp lỗi lạ và **L2** trước khi bắt đầu dự án mới.

## L1. Bảng lỗi đã từng gặp (tra nhanh)

| Triệu chứng | Nguyên nhân thật | Cách sửa |
|---|---|---|
| Trang trắng, `VUE_ROUTER_R0009` `/login ⇄ /home` | guard redirect về chính route, hoặc user còn trong store sau khi 401 | `redirectHome` có chốt; xoá store khi 401 |
| Chỉ thấy 2–3 thẻ, không cuộn được | layout cấp trang thiếu `overflow-y: auto` (body bị `overflow: hidden`) | §5.8 |
| Chân trang/modal không scroll tới | như trên, hoặc `overflow: hidden` ở khung có bo góc | cho khung cuộn hoặc `ef-doc-scroll` |
| Mở select thấy mũi tên lật nhưng danh sách vô hình | popup `z-index` thấp hơn modal (1055) | `--z-popover: 99999` |
| Popup lệch 35–38px khi lật lên | neo theo `top` | neo theo `bottom` |
| Lịch/date native văng ra ngoài | dùng `<input type=date>` | `EfDatePicker` |
| Upload trả 415 | axios tự set `Content-Type: multipart` | `headers: { 'Content-Type': undefined }` |
| Mã bị bẻ giữa chừng (`GH-` / `MWZ…`) | trình duyệt coi `-` là điểm ngắt | `.ef-nowrap`, `overflow-wrap: break-word` |
| Nhãn cột tiến trình lệch so với đoạn | `justify-content: space-between` | lưới N cột trùng số đoạn |
| Bảng danh sách tràn ngang ở 768px | bảng 5–7 cột cần ≥780px | chuyển sang thẻ < 1200px |
| Không cuộn tới thẻ cuối; nút bị thanh đáy che | `padding-bottom` không đủ / nav 1 mục | bỏ nav vô nghĩa hoặc chừa đệm ≥ 96px |
| iOS tự zoom khi chạm ô nhập | `font-size < 16px` | ép 16px khi `pointer: coarse` |
| Nút bấm không ăn khi sidebar mở | backdrop có z-index cao hơn drawer | drawer `z-index: var(--z-backdrop) + 5` + `pointer-events: auto` |
| Số liệu tổng mâu thuẫn (20 lô, 3 ô đều 0) | các ô đếm thiếu nhóm trạng thái | ô phụ phải cộng đúng bằng tổng |

---


## L2. Dặn dò người làm dự án (kinh nghiệm từ chính dự án này)

### L2.1 Khi giao việc

- Nói đủ **3 thứ**: vai trò nào · màn hình nào · **việc chính** trên màn hình đó. Thiếu
  "việc chính" là AI tự đoán và làm sai trọng tâm (trang công nhân từng đặt "Xem chi
  tiết" làm CTA trong khi việc thật là "Ghi nhật ký").
- Ảnh chụp mạnh hơn mô tả bằng chữ. Có ảnh ở 390px và 1440px thì gần như không phải
  hỏi lại.
- Nếu muốn **đổi chuẩn** (breakpoint, màu, giọng văn), nói rõ là "đổi chuẩn" để
  `AGENT.md` được cập nhật cùng lúc — tránh mỗi màn hình một kiểu.
- Ưu tiên từng vòng một mục tiêu, duyệt rồi làm tiếp. Gộp 5 việc vào một lượt thì rất
  khó biết việc nào làm hỏng cái gì.

### L2.2 Dữ liệu & môi trường

- Giữ **một tài khoản test cho mỗi vai trò** và ghi vào README. Đừng đổi mật khẩu tài
  khoản seed: hôm nay tôi không đăng nhập được production nên **không** kiểm thử được
  nhánh quản trị sau khi deploy.
- Không thử thao tác xoá/khoá trên DB production. Nếu cần dữ liệu thử, dựng bản local
  hoặc bản staging.
- Cài sẵn công cụ đọc DB (`psql`) hoặc cấp một script đọc schema. Thiếu thì AI phải suy
  ra bảng/cột từ entity — dễ sai và tốn thời gian.
- Có sẵn đường **dọn dữ liệu test**: API xoá mềm hoặc script. Hiện tại tài khoản thử chỉ
  khoá được, không xoá được.

### L2.3 Bảo mật & deploy

- Không dán mật khẩu/khoá bí mật vào chat. Trên server giữ chúng trong `.env` (quyền
  `600`) và chỉ tham chiếu tên biến.
- Mỗi lần deploy: **sao lưu trước, biết lệnh rollback trước** (xem §7.2). Bản deploy
  hôm nay đã có sẵn `backups/ROOT.war.<mốc>` và `frontend/dist.prev`.
- Sau deploy, tự mở đúng 2–3 màn hình vừa sửa và thử một thao tác thật; log không có
  ERROR **không** đồng nghĩa với tính năng chạy đúng.

### L2.4 Về việc "nhờ nhiều AI đánh giá"

- Nên làm: 1 bên **đo bằng script** (số liệu DOM) + 1 bên **đọc ảnh** (bố cục, cảm giác).
  Hai nguồn này bù nhau; chỉ dùng một nguồn là dễ bỏ sót.
- **Đừng tin tuyệt đối AI đọc ảnh**: nó hay đọc sai dấu tiếng Việt ("Nhã mạng", "Ngày thu
  phân", "Chờ ghi chuối") và đôi khi báo "bị cắt" chỉ vì ảnh chụp dừng ở đáy màn hình.
  Mọi kết luận phải đối chiếu lại mã nguồn hoặc DOM trước khi sửa.
- Khi hai nhận xét trái nhau, ưu tiên cái có **số đo** kèm theo.

### L2.5 Chuẩn bị cho dự án mới (15 phút, tiết kiệm nhiều ngày)

1. Chốt **ngôn ngữ giao diện**, **bộ vai trò**, và **3 màn hình quan trọng nhất**.
2. Chốt **hạ tầng**: deploy ở đâu (Docker / systemd / PaaS), DB migrate bằng gì, ai giữ
   dữ liệu mẫu.
3. Copy `AGENT.md` sang repo mới, cập nhật §5.2 (token), §5.3 (breakpoint), §4.2 (đường
   dẫn), §7 (deploy) — phần còn lại giữ nguyên.
4. Dựng trước 3 component lõi: `EfSelect`, `EfDatePicker`, `EfFilterPanel`.
5. Viết script audit Playwright **trước** trang đầu tiên, để mỗi vòng đều có số đo.
