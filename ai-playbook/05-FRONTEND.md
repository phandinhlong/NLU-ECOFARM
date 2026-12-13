# 05 — FRONTEND / GIAO DIỆN

Mục tiêu: người dùng mở điện thoại là dùng được, không phải phóng to, không phải đoán.
Đầu ra: một màn hình thật, có token giao diện, có đủ trạng thái, không tràn ngang ở 390px.

Thứ tự ưu tiên khi phải chọn: **đọc được > bấm được > đẹp**. Ba thứ này hiếm khi mâu
thuẫn, nhưng khi mâu thuẫn thì đừng hy sinh hai cái đầu.

---

## 1. Token giao diện: khai báo một lần, dùng khắp nơi

```css
:root {
  --ink-900: #0f172a;  --ink-700: #334155;  --ink-500: #64748b;
  --surface: #ffffff;  --surface-2: #f8fafc;  --line: #e2e8f0;
  --brand-600: #15803d; --brand-700: #166534;
  --warn-600: #b45309;  --bad-700: #b91c1c;
  --fs-xs: .75rem; --fs-sm: .875rem; --fs-md: 1rem; --fs-lg: 1.125rem;
  --r-md: 8px; --r-lg: 12px;
  --z-popover: 99999;
}
```

Luật:

- Không viết mã màu trực tiếp trong component. Cần màu mới → thêm token.
- Chữ nhỏ nhất 12px; nội dung chính 14–16px; trên điện thoại **không dưới 16px cho ô nhập**
  (dưới 16px, iOS tự phóng to trang khi chạm vào ô).
- Chỉ phần tử bấm được mới có màu xanh hoặc gạch chân. Chữ thường không gạch chân.

---

## 2. Breakpoint và ý đồ từng mức

| Mức | Ý đồ | Kiểm cái gì |
|---|---|---|
| 390px | điện thoại, một tay | không tràn ngang, nút ≥ 40px, nội dung chính trong màn đầu |
| 768px | máy tính bảng dọc | 2 cột, bộ lọc vẫn thu gọn |
| 1024–1199px | laptop nhỏ | bảng bắt đầu dùng được |
| ≥1200px | desktop | bảng đầy đủ cột, bố cục 2 cột nội dung |
| ≥1440px | màn rộng | tăng khoảng thở, không kéo nội dung quá rộng (giới hạn 1080–1200px) |

Dùng `@media (pointer: coarse)` cho thiết bị cảm ứng, **không** dùng riêng chiều rộng:
iPad nằm ngang rộng 1366px nhưng vẫn là cảm ứng, vẫn cần nút to và bộ lọc thu gọn.

---

## 3. Bảng thành thẻ: khuôn cho mọi danh sách

```
≥1200px  : bảng đầy đủ cột, sắp xếp được, dòng cao ~56px
<1200px  : thẻ, mỗi thẻ 3–5 dòng thông tin, hành động nằm cuối thẻ
```

Luật khi chuyển:

- Cột nào không quan trọng với người dùng điện thoại thì bỏ khỏi thẻ, đừng nhồi hết.
- Mỗi thẻ phải có **một hành động chính** rõ ràng (ví dụ "Ghi nhật ký").
- Mã dài (mã lô, mã tem) dùng `white-space: nowrap` + `text-overflow: ellipsis` + `title`,
  **không** dùng `overflow-wrap: anywhere` (chuỗi bị cắt giữa từ, không đọc được).
- Trạng thái luôn là nhãn (badge) có màu theo nghĩa, không chỉ là chữ.

---

## 4. Sáu trạng thái bắt buộc cho mọi vùng dữ liệu

| Trạng thái | Nội dung |
|---|---|
| Đang tải | khung xương (skeleton) đúng số dòng, không phải vòng xoay giữa màn hình |
| Rỗng | "Chưa có …" + việc cần làm tiếp ("Tạo lô đầu tiên") |
| Lỗi | câu tiếng Việt nói việc phải làm + nút "Thử lại" |
| Có dữ liệu | danh sách/bảng/thẻ |
| Không có quyền | ẩn hành động, không hiện nút bấm ra rồi báo lỗi |
| Dữ liệu dài | cắt bằng `…` + `title`, hoặc xuống dòng có kiểm soát |

Thiếu trạng thái rỗng là lỗi hay gặp nhất: màn hình trắng, người dùng tưởng hệ thống hỏng.

---

## 5. Hộp thoại và menu: dùng portal, đừng tin `overflow`

Kiến trúc chuẩn:

```
1. Nội dung hộp thoại/menu render qua portal vào <body>
2. Định vị bằng getBoundingClientRect của phần tử neo
3. z-index lấy từ token --z-popover (phải cao hơn thư viện UI đang dùng)
4. Khi không đủ chỗ bên dưới → lật lên trên, neo theo cạnh bottom
5. Đóng khi: chọn xong, bấm ra ngoài, nhấn Esc
6. Trên điện thoại: hộp chọn thành tấm trượt từ đáy, cao tối đa 70vh, cuộn được
```

Dấu hiệu sai: menu bị cắt bởi khung cha (`overflow: hidden`), menu chui dưới modal,
menu không đóng khi bấm ra ngoài.

---

## 6. Ba bẫy cuộn (đã làm hỏng thật)

| Bẫy | Triệu chứng | Cách sửa |
|---|---|---|
| App shell khoá `html, body { overflow: hidden }` | Trang công khai dài không cuộn được | Thêm class cho `html/body` khi vào trang tài liệu, gỡ khi rời |
| Khung vai trò cao `100vh` nhưng nội dung dài hơn | Chỉ thấy 3/20 thẻ, không vuốt được | `height: 100dvh; overflow-y: auto; overscroll-behavior: contain` |
| Thanh điều hướng dưới cố định che nội dung | Dòng cuối không bấm được | Đệm dưới ≥ chiều cao thanh + 16px, hoặc bỏ thanh nếu chỉ có 1 mục |

Kiểm bằng số: `document.documentElement.scrollHeight` so với `window.innerHeight`,
và cuộn tới cuối xem có tới được phần tử cuối không.

---

## 7. Ô nhập và nút bấm

- Chiều cao tối thiểu: ô nhập 44px, nút 40px, vùng bấm nhỏ nhất 36px (desktop).
- Ô nhập tìm kiếm có icon, có nút xoá, có nhãn cho trình đọc màn hình.
- Nút chính mỗi màn hình **một** cái; hành động phụ dùng nút viền.
- Nút nguy hiểm (xoá, huỷ) tách khỏi nút chính, có xác nhận, và **chặn trước** khi người
  dùng bấm nếu biết chắc sẽ thất bại (ví dụ: nút xoá mờ + `title` giải thích vì sao).
- Trạng thái đang gửi: nút đổi chữ ("Đang lưu…") và khoá bấm, không để bấm 2 lần.

---

## 8. Câu lỗi: dịch theo mã, không hiển thị tiếng Anh

```ts
const MESSAGES: Record<number, string> = {
  1003: 'Email hoặc mật khẩu không đúng.',
  2010: 'Lô không còn ở trạng thái “Nháp” nên không xoá được.',
  2028: 'Lô chưa đạt kiểm định chất lượng trước thu hoạch.',
}
export const describeProblem = (err: unknown, fallback = 'Thao tác thất bại.') => {
  const code = (err as Problem | undefined)?.code
  if (code != null && MESSAGES[code]) return MESSAGES[code]
  return fallback   // tuyệt đối không trả câu tiếng Anh của backend ra giao diện
}
```

Khi thêm mã lỗi mới ở backend, **thêm dòng dịch cùng lúc**.

---

## 9. Định tuyến và phiên đăng nhập

- Route khai báo `roles`; guard kiểm quyền trước khi vào.
- Hết phiên (401): xoá người dùng trong store **rồi** điều hướng về đăng nhập.
- Không điều hướng về chính trang đang đứng; không điều hướng tới trang mà vai trò
  không vào được — hai điều này tạo vòng lặp vô hạn, trang trắng.

---

## 10. Kiểm chứng giao diện (bắt buộc)

```js
// đo tràn ngang + vùng bấm + chiều cao dòng, ở mỗi breakpoint
const r = await page.evaluate(() => ({
  overflow: document.documentElement.scrollWidth > innerWidth + 1 ? 'TRÀN' : 'ok',
  small: [...document.querySelectorAll('button, a[href]')]
    .filter(el => { const b = el.getBoundingClientRect(); return b.height > 0 && b.height < 36 }).length,
  rows: document.querySelectorAll('tbody tr').length,
}))
await page.screenshot({ path: `verify/${label}.png`, fullPage: true })
```

Dán số đo + ảnh vào biên bản. Nói "em đã kiểm tra giao diện" mà không có ảnh là chưa xong.

---

## 11. Cổng kiểm soát bước 5

- [ ] Token dùng khắp nơi, không có mã màu/chữ viết trực tiếp trong component.
- [ ] 390 / 768 / 1200 / 1440: không tràn ngang, nút ≥ 36px (cảm ứng ≥ 40px).
- [ ] Mọi vùng dữ liệu có đủ 6 trạng thái.
- [ ] Hộp chọn/menu dùng portal, không bị cắt, đóng đúng cách, dùng được bằng bàn phím.
- [ ] Không hiển thị câu tiếng Anh của backend cho người dùng.
- [ ] Ảnh + số đo đã lưu trong `docs/verification/`.

---

## 12. Lỗi đã trả giá

- **`overflow-wrap: anywhere` cho mã lô** → `GH-MWZ4BG1Q` bị cắt thành hai dòng vô nghĩa.
- **Nhãn bước dùng `space-between`** → nhãn "Kiểm định" lệch khỏi cột của nó.
- **Bảng 6 cột ở 768px** → tràn ngang, người dùng phải vuốt ngang mới thấy nút.
- **Ô nhập 14px trên iOS** → chạm vào là trang tự phóng to, không bấm được nút.
- **Thanh dưới cố định 55px với 1 mục** → che mất nội dung mà không đem lại gì.
- **Hiển thị nguyên câu lỗi tiếng Anh** → người dùng không hiểu phải làm gì.
