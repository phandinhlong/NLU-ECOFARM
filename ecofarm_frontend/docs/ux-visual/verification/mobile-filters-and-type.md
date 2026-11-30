# Điện thoại / tablet: gấp bộ lọc, chữ to hơn, bỏ khối chiếm chỗ

Đo bằng Playwright trên dev server (`localhost:5173`), đăng nhập thật, 3 bề ngang
320 / 360 / 390px, 4 role. Không có số liệu ước lượng.

## 1. Bộ lọc gấp lại sau một nút (mọi trang có bộ lọc)

Component mới `src/components/common/EfFilterPanel.vue`:

- Dưới **1200px**: bộ lọc nằm sau một nút **"Bộ lọc ⌄"** cao 44px; bấm mới mở.
- Có điều kiện lọc đang bật → tự mở và hiện nhãn **"Đang lọc"** + nút **"Xoá lọc"**,
  để người dùng thấy vì sao danh sách bị rút gọn.
- Từ **1200px** trở lên: không có nút, bảng lọc luôn hiện như trước (đã kiểm tra
  ở 1200px: `nút lọc=không, bảng lọc=mở`).

Đã gắn vào 7 trang: `/batches`, `/varieties`, `/greenhouses`, `/certificates`,
`/events/review`, `/shipments`, `/batches/exported`.
Riêng `/events/review`, trạng thái mặc định "Chờ duyệt" **không** tính là bộ lọc
đang bật — nếu không trang này sẽ luôn mở bảng lọc.

Kết quả test bật/tắt (14/14 trường hợp đúng):

| Trang | 390px | 761px | 1200px |
|---|---|---|---|
| /batches | gấp → bấm mở | gấp → bấm mở | luôn mở |
| /varieties | gấp → bấm mở | gấp → bấm mở | luôn mở |
| /greenhouses | gấp → bấm mở | gấp → bấm mở | luôn mở |
| /certificates | gấp → bấm mở | gấp → bấm mở | luôn mở |
| /events/review | gấp → bấm mở | gấp → bấm mở | luôn mở |
| /shipments | gấp → bấm mở | gấp → bấm mở | luôn mở |
| /batches/exported | gấp → bấm mở | gấp → bấm mở | luôn mở |

## 2. Chữ to hơn ở điện thoại / tablet

Đo trước → sau (trang `/varieties`, thẻ danh sách):

| Thành phần | Trước | Sau |
|---|---|---|
| Mã giống trong thẻ | 14px | **16px** |
| Dòng phụ (tên giống) | 12px | 13px |
| Nhãn trong thẻ (`dt`) | 12px | 13px |
| Giá trị trong thẻ (`dd`) | 14px | **15px** |
| Chữ thân trang | 14px | **15px** |
| Nhãn ô nhập (`--fs-label`) | 12px | 13px |

Chỉ áp dụng **≤1199px**; desktop giữ nguyên thang chữ cũ.

## 3. Bỏ khối chiếm chỗ mà không có tác dụng

Trang **Kiểm định & thu hoạch** (`/qc-harvest`): nút **"Xuống phần nhập liệu"**
trong tiêu đề trang chỉ để cuộn xuống một form nằm ngay dưới — trên điện thoại/
tablet nó chiếm chỗ mà không giúp gì. Đã ẩn dưới 1200px (`d-none d-xl-inline-flex`).
Nội dung thật (chọn lô + 2 bước) bắt đầu ở **y≈320px** thay vì bị đẩy xuống nửa màn.

Hai chỗ trống khác cũng bỏ:

- Lưới 3 chỉ số (`Độ ngọt / Trọng lượng / Cách ly`) ở 390px xếp 2 cột để lại
  **một ô trống** cạnh chỉ số thứ ba → ô lẻ cuối giờ chiếm hết hàng.
- Dải số liệu tổng (`.ef-focus`) ở điện thoại: 3 ô xếp 45% nên ô thứ ba rơi
  xuống hàng dưới, lẻ loi → nay chia đều 3 ô trên một hàng.

## 4. Lỗi chặn: menu không bấm được ở <1200px (đã sửa ở lượt trước, kiểm lại)

Lớp phủ `.ef-sidebar-backdrop` (z-index 40) nằm **trên** drawer (z-index 1): mọi
cú chạm vào mục menu đều rơi vào lớp phủ → drawer đóng mà không chuyển trang.
Nay drawer ở `z-index: 45`. Kiểm lại ở 1440 / 1199 / 761 / 390px: bấm mục menu
đều ra đúng trang (`/varieties`), drawer tự đóng, `Esc` cũng đóng.

Hai lỗi nhỏ khác phát sinh khi tăng cỡ chữ, đã sửa:

- `320px`: dòng phụ trong ô chọn lô co còn 12px rồi cắt chữ — do media query bị
  khai báo **trước** rule gốc nên bị ghi đè; đã chuyển xuống cuối file.
- `320px`: nhãn bước "Kiểm định" cần 84px trong ô 81px → cho xuống 2 dòng.

## 5. Quét lại toàn bộ

```
node .audit/mob-full.cjs   → == HẾT: không còn cảnh báo nào ==
```
(3 bề ngang × 4 role × toàn bộ route của mỗi role; bắt tràn ngang, chữ bị cắt,
lỗi JS, HTTP ≥400)

`vue-tsc` sạch · `vitest` 46/46 · `npm run build` PASS · desktop 1440px và
tablet 1200px không đổi bố cục.

## 6. Chưa kiểm
Máy thật iOS/Android; xoay ngang; chế độ chữ lớn của hệ điều hành.
