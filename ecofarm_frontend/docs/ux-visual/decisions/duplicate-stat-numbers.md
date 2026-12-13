# Decision — duplicate-stat-numbers

**Chọn: A (Minimal)** — bỏ phần liệt kê số trong `leadHint`, chỉ giữ phạm vi dữ liệu.

- B (Restructure: bỏ 3 ô phụ, giữ dòng phụ) làm mất khả năng quét nhanh 3 nhóm trạng thái.
- C (Convention: tooltip giải thích) thêm một bước tương tác cho thông tin đã có trên màn hình.
- A giữ nguyên thông tin, chỉ bỏ phần nói lại → đúng C2 với chi phí gần bằng 0.

**Tiêu chí:** `leadHint` không chứa lại giá trị nào trong `items`; dải điểm nhấn vẫn nêu phạm vi ("trên 20 lô đã tải").
