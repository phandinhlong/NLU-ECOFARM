# Trang truy xuất nguồn gốc — bố cục cho máy tính bảng & máy tính để bàn

Tệp: `src/views/trace/CustomerTraceView.vue`
Đo bằng Playwright thật (`node .audit/trace-resp.cjs`) trên dữ liệu thật của lô
`DL-GHMWZ4836A-010826` (mã QR `jwUoIhyWT2nnWCEwJztPfGyz`, HTTP 200).

## Vấn đề trước khi sửa

1. Khung trang bị chặn cứng `max-width: 460px`, riêng ≥768px nới lên **520px**. Trên
   màn 1440px, khung chỉ chiếm ~36% bề ngang: hai bên là ~270px nền xám trống, các
   chuỗi hash 66 ký tự bị bẻ dòng trong hộp hẹp.
2. Chỉ có duy nhất một breakpoint (`min-width: 768px`), không có bố cục nào cho
   máy tính bảng/desktop.
3. **Trang không cuộn được.** `src/styles/index.css` đặt `html, body { height: 100%;
   overflow: hidden }` cho app shell (chỉ `.ef-main-content` cuộn). Trang công khai
   này cuộn theo document nên phần dưới bị cắt vĩnh viễn: đo được nội dung **998px**
   trong màn 844px, chân trang nằm ở y=982 → không bao giờ tới được.

## Thay đổi

| Bề ngang | Bố cục |
|---|---|
| < 768px | Giữ nguyên như cũ (một cột, khung tràn màn hình) |
| 768–999px | Một cột, khung **720px**, mỗi khối thành panel riêng (viền + bo góc + đệm 20px) |
| 1000–1199px | Một cột, khung **880px** (máy tính bảng nằm ngang không còn ~300px nền trống) |
| ≥ 1200px | Khung **1080px**, 2 cột: trái = thẻ sản phẩm, phải = hành trình sinh trưởng, dưới cùng = blockchain trải hết bề ngang. Hai thẻ trên cao bằng nhau (`align-self: stretch`) |
| ≥ 1440px | Khung **1160px**, tỉ lệ cột 1.2fr / 1fr |

Chi tiết khác:

- **Blockchain trải hết bề ngang** ở desktop thay vì nhét vào cột phải: hash nằm gọn
  một dòng, và cột phải không còn khoảng trống ~190px dưới thẻ hành trình.
- **TxHash rút gọn** `0x3341aa…92f3` (giá trị đầy đủ trong `title` + link Polygonscan).
  Trước đây hash 66 ký tự bị bẻ dòng, ký tự cuối rơi xuống dòng một mình.
- **Mở khoá cuộn document**: thêm class `ef-doc-scroll` vào `<html>`/`<body>` khi
  view mount, gỡ ra khi unmount (`onUnmounted`). Quy tắc trong `index.css`:
  `height: auto; overflow-y: auto`.
- Nhãn phụ (`.meta-label-dim`, `.footer-desc`) 11px → 12px, `--ink-500` → `--ink-700`.
- Hash ở 1000–1199px dùng cỡ 14px thay vì 13px.

## Kết quả đo

| Viewport | Khung | Cột | Tràn ngang |
|---|---|---|---|
| 390×844 | 390 (x=0) | 1 | không |
| 768×1024 | 720 (x=24) | 1 | không |
| 1024×768 | 880 (x=72) | 1 | không |
| 1440×900 | 1160 (x=140) | 590 + 492 | không |

Desktop 1440: thẻ sản phẩm `590×322 @y=104`, thẻ hành trình `492×322 @y=104` (cao
bằng nhau), blockchain `1102×329 @y=446`, chân trang `1102×107 @y=795`.

Cuộn trên iPhone 13: `scrollY 0 → 335` sau một lần vuốt → chân trang hiển thị trọn vẹn.

Hộp chứng nhận VietGAP: mở được ở cả 390px (`358×283`, trong khung) và 1440px
(`380×283`), không tràn ngang.

Rời trang: `body` không còn class `ef-doc-scroll`; đăng nhập lại app shell vẫn
`overflow: hidden` như cũ → không ảnh hưởng trang bên trong.

## Kiểm tra cuối

- `vue-tsc --noEmit` sạch
- `vitest run`: 46/46 pass
- `npm run build`: PASS
