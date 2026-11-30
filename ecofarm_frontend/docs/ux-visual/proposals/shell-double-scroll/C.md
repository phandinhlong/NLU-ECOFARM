# C — Convention: bảng dữ liệu có header + footer dính (sticky table)

- **Thay đổi:** theo mẫu bảng của Linear/Gmail: header bảng `sticky top`, phân trang `sticky bottom`, chỉ phần thân bảng cuộn.
- **Vấn đề khi áp vào EcoFarm:** bảng nằm trong `.ef-table-wrap` có `overflow-x: auto` → `sticky top` sẽ bám theo scrollport ngang của wrapper, không bám theo `<main>`, nên header không dính như mong đợi. Muốn đúng phải bỏ wrapper cuộn ngang (đổi sang `overflow: clip` + cột co giãn), ảnh hưởng 7 trang danh sách.
- **Effort:** 2–3 giờ, rủi ro cao (đổi cấu trúc bảng toàn hệ thống).
- **Tiêu chí:** đạt cả hai, nhưng vượt ngân sách cho một lỗi P0.
