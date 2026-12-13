# Verification — chọn lô có tìm kiếm ở `/batch-activation`

## Finding (F11, P1)
1. Ô "Lô canh tác" là `<select>` native 21 dòng: chỉ in `mã lô — giống (nhà màng)`,
   **không có trạng thái, không có tìm kiếm** → muốn biết "lô này neo được chưa" phải
   chọn từng dòng rồi đọc badge ở panel dưới; muốn tìm một lô phải cuộn mò.
2. Khối đối soát in **số liệu VietGAP không có thật**: `Brix 0°Bx` (vì lô chưa có bản
   ghi public trace) và `thời gian cách ly 17/14 ngày` (hằng số), cho mọi lô kể cả lô
   Nháp. Modal "Quy chuẩn VietGAP" còn in cứng `14.2° Bx / 17 ngày / Âm tính` dưới cột
   **"Thực tế lô dưa"**.

## Cách sửa
- `src/components/batch/BatchPicker.vue` (mới): combobox tìm kiếm thay `<select>`.
  Mỗi dòng = mã lô (mono) · giống/nhà màng · badge trạng thái · kết luận neo
  (`Sẵn sàng neo` / `Đã neo xong` / `Đang neo` / `Thiếu ngày thu hoạch` /
  `Chưa đạt kiểm định` / `Đã xuất kho`). Tìm không dấu; điều hướng
  ↑ ↓ Home End Enter Esc; đóng khi bấm ra ngoài; `role="listbox"/"option"`,
  `aria-expanded`, `aria-selected`.
- `BatchActivationView.vue`: thay `<select>` bằng `BatchPicker`; `brix` lấy
  `publicTrace.brix → QC.avgBrix → null`; câu đối soát dựng từ dữ liệu thật
  ("chưa có số liệu …" khi thiếu).
- `VietGapModal.vue`: nhận `brix / phiActual / phiRequired`, in "Chưa có dữ liệu"
  cho dòng chưa kiểm (dư lượng BVTV, nguồn nước) thay vì con số mẫu.

## Tiêu chí nghiệm thu (đo bằng `node .audit/picker.cjs`, `.audit/picker2.cjs`, `.audit/vietgap2.cjs`)

| Tiêu chí | Kết quả |
|---|---|
| Danh sách hiện đủ 21 lô kèm trạng thái + kết luận neo | PASS (`Đã kích hoạt · Đã neo xong`, `Đã thu hoạch · Sẵn sàng neo`) |
| Tìm theo mã lô (`dl-ghmwz4bg1q`) | PASS — 1 dòng |
| Tìm không dấu (`dat kiem`, `san sang`, `nha mang nm`) | PASS — 14 / 3 / 1 dòng |
| Tìm không khớp (`zzz`) | PASS — "Không lô nào khớp “zzz”." |
| ↑↓ + Enter chọn được lô, trang cập nhật mã/trạng thái/checklist | PASS |
| Không lỗi runtime khi mở/đóng/chọn | PASS (0 pageerror) |
| Câu đối soát dùng Brix thật | PASS — "đạt độ ngọt Brix 14°Bx, chưa có số liệu thời gian cách ly" |
| Modal VietGAP in thật/su Thật: 14° Bx "Đạt chuẩn", PHI & dư lượng "Chưa có dữ liệu" | PASS |

Không hồi quy: `vue-tsc` sạch, `npm run build` PASS, `vitest` 42/42.

## Còn lại
- `Brix` của lô chưa QC là `null` → StickerPreview in "—" (đúng). Khi backend trả
  `quarantineDays*` cho mọi bản ghi QC thì dòng PHI sẽ tự có số.
- Dải "Sẵn sàng neo" xếp trước trong danh sách chưa có bộ lọc nhanh theo trạng thái
  (gõ "san sang" là được) — cân nhắc thêm chip lọc nếu danh sách vượt ~50 lô.
