# Decision — table-cell-typography

**Chọn: A (Minimal)** — `.ef-daycount` về `--fs-sm` (14px), giữ `font-weight 600` + `tabular-nums`; cột "Công nhân" in `n người` / `—`.

- B (dùng badge cho số ngày) làm hàng bảng nặng thêm một lớp màu không cần thiết.
- C (right-align toàn bộ cột số) đã áp dụng sẵn cho cột Công nhân; riêng cột ngày cần đọc kèm "Dự kiến …" nên giữ căn trái.

**Tiêu chí:** không còn ô chữ nào > 14px trong bảng; ô rỗng là "—"; các cột số căn phải, `tabular-nums`.
