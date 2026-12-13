# 06 — KIỂM THỬ & BẰNG CHỨNG

Mục tiêu: biết chắc hệ thống chạy, không phải tin là nó chạy.
Đầu ra: bộ test chạy được bằng một lệnh + biên bản kiểm chứng có số liệu.

Câu thần chú: **"chưa chạy thì chưa xong"**. Mọi câu "em nghĩ là chạy được" đều phải
đổi thành một lệnh đã chạy kèm đầu ra.

---

## 1. Ba tầng test, đừng trộn mục đích

| Tầng | Kiểm cái gì | Tốc độ | Số lượng |
|---|---|---|---|
| Unit | quy tắc nghiệp vụ, tính toán, chuyển đổi dữ liệu | mili giây | nhiều nhất |
| Tích hợp API | quyền, validation, mã lỗi, phân trang, transaction | giây | vừa |
| Giao diện (E2E) | luồng người dùng thật, hình dạng ở từng breakpoint | chục giây | ít, chọn lọc |

Tỉ lệ lành mạnh: nhiều unit, ít E2E. E2E nhiều sẽ chậm và hay lỗi vặt, người ta bắt đầu
bỏ qua kết quả — lúc đó test vô dụng.

---

## 2. Unit test: kiểm hành vi, không kiểm cài đặt

```java
@Test
void khong_cho_thu_hoach_khi_chua_dat_kiem_dinh() {
    var ex = assertThrows(ConflictException.class,
        () -> service.harvest(batchWithoutPassedQc(), request()));
    assertEquals(ErrorCode.PRE_HARVEST_QC_REQUIRED.getCode(), ex.getCode());
}
```

Luật: mỗi test một lý do hỏng; tên test nói ra quy tắc nghiệp vụ; không mock thứ mình
đang cần kiểm chứng; không assert số lần gọi hàm (dễ vỡ khi refactor).

---

## 3. Tích hợp API: ma trận bắt buộc cho mỗi endpoint

| Nhánh | Kỳ vọng |
|---|---|
| Thành công | 200/201 + dữ liệu đúng hình dạng |
| Không tồn tại | 404 + mã lỗi tương ứng |
| Không có quyền | 403 + mã 1008 (thử bằng tài khoản **thiếu quyền**, không chỉ thiếu đăng nhập) |
| Dữ liệu sai | 400 + danh sách trường lỗi có câu nói việc phải làm |
| Xung đột trạng thái | 409 + mã lỗi riêng |
| Gọi hai lần | lần 2 không tạo bản ghi thứ hai (hoặc báo lỗi rõ) |
| Phân trang | `totalElements` khớp số bản ghi thật; trang cuối không rỗng |
| Dữ liệu lớn | 100.000 bản ghi: phản hồi < 1 s, `size=100000` bị chặn |

---

## 4. E2E: sáu phép thử dùng lại được cho mọi dự án

```js
// 1. Bố cục: tràn ngang + vùng bấm nhỏ
overflow: document.documentElement.scrollWidth > innerWidth + 1
small:    số phần tử bấm được cao < 36px

// 2. Cuộn tới được nội dung cuối
scrollHeight → scrollTo(bottom) → phần tử cuối nằm trong khung nhìn

// 3. Ảnh chụp từng breakpoint (390, 768, 1200, 1440) để so bằng mắt

// 4. Luồng chính: đăng nhập → làm việc → thấy kết quả (kiểm bằng chữ trên trang)

// 5. Quyền: đăng nhập vai trò thấp → không thấy nút cấm; gọi API trực tiếp → 403

// 6. Trạng thái rỗng & lỗi: chặn API (hoặc dùng dữ liệu rỗng) → thấy câu hướng dẫn
```

Đừng viết 50 test E2E cho 50 màn hình. Viết 1 test cho **mỗi luồng quan trọng**; phần
còn lại kiểm bằng ảnh + số đo.

---

## 5. Biên bản kiểm chứng: định dạng cố định

Lưu ở `docs/verification/<việc>-<ngày>.md`:

```markdown
# Màn hình danh sách lô — kiểm chứng 2026-11-30

## Đã kiểm
| Nội dung | Cách kiểm | Kết quả |
|---|---|---|
| Danh sách 20 dòng/trang | mở /batches, đếm dòng | 20 dòng, tổng 137 lô |
| Tìm theo mã lô | gõ "GHMW" | 3 lô khớp, đúng |
| Vai trò nông dân chỉ thấy lô được giao | đăng nhập farmer@ | 4/137 lô |
| 390px không tràn ngang | đo scrollWidth | ok |
| Nút bấm ≥ 40px | đo chiều cao | 0 nút nhỏ hơn |

## Ảnh
verify/batches-390.png, verify/batches-1440.png

## Chưa kiểm được
- Safari thật trên iPhone (chỉ mô phỏng bằng Chromium).
- Dữ liệu > 10.000 lô (chưa có môi trường).

## Lỗi phát hiện & đã sửa trong đợt này
- Bộ lọc trạng thái hiện cả trạng thái không có lô nào → đã ẩn.
```

Ba mục **"Đã kiểm" / "Chưa kiểm được" / "Lỗi đã sửa"** là bắt buộc. Mục "chưa kiểm được"
là thứ khiến biên bản đáng tin.

---

## 6. Kiểm thử dữ liệu và môi trường

- Test không phụ thuộc thứ tự chạy, không phụ thuộc dữ liệu có sẵn trong DB dev.
- Test tạo dữ liệu của mình với tiền tố rõ (`test-<timestamp>`) và dọn sau khi chạy.
- Không chạy test phá dữ liệu trên môi trường có người dùng thật.
- Dọn dữ liệu test bằng script có `--dry-run` in ra số bản ghi sẽ xoá trước khi xoá.

---

## 7. Trước khi báo xong một việc

```bash
# backend
./mvnw -B test            # phải xanh, đếm số test
# frontend
npm test                  # unit
npm run type-check        # kiểu dữ liệu
npm run build             # build thật, không chỉ dev
# giao diện
node scripts/verify-ui.js # đo + chụp ảnh, in bảng số liệu
# giả lập hồi quy
<lệnh chạy toàn bộ luồng chính>
```

Nếu một bước không chạy được vì lý do môi trường, ghi rõ vào "Chưa kiểm được".

---

## 8. Cổng kiểm soát bước 6

- [ ] Unit test cho mọi quy tắc nghiệp vụ mới.
- [ ] Ma trận 4 nhánh (200/400/403/404) đã chạy bằng curl cho endpoint mới.
- [ ] Ảnh chụp ở ≥3 breakpoint cho màn hình mới, có số đo tràn ngang/vùng bấm.
- [ ] Biên bản trong `docs/verification/` có đủ 3 mục bắt buộc.
- [ ] Bộ test cũ vẫn xanh (không làm hỏng việc trước).

---

## 9. Lỗi đã trả giá

- **Test xanh nhưng chức năng sai** vì test chỉ kiểm kiểu dữ liệu, không kiểm hành vi.
- **"Đã kiểm tra giao diện"** mà không ảnh, không số đo → 3 ngày sau phát hiện tràn ngang.
- **Test phụ thuộc dữ liệu dev** → chạy trên máy khác là đỏ, cả nhóm mất niềm tin vào test.
- **Chỉ test bằng tài khoản admin** → quyền của vai trò thấp hở, phát hiện muộn.
- **Không ghi "chưa kiểm được"** → người đặt hàng tưởng mọi thứ đã được xác minh trên thiết bị thật.
