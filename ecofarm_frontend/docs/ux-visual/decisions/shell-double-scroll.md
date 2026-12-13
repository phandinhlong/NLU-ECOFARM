# Decision — shell-double-scroll

**Chọn: B (Restructure), ghép thêm một ý của C** — CTA phụ "phân trang dính đáy" chính là ý tưởng sticky footer của C, áp ở mức component chứ không đổi cấu trúc bảng.

## Điểm
| Phương án | Dùng được | Thủ công | Kỹ thuật | Tổng |
|---|---|---|---|---|
| A Minimal | 2/5 (hết cuộn kép, pager vẫn ngoài màn hình) | 4/5 | 5/5 | 11 |
| **B Restructure** | **5/5** | **4/5** | **4/5** | **13** |
| C Convention | 5/5 | 5/5 | 1/5 (phải đổi 7 trang) | 11 |

## Biện luận
- A chỉ sửa triệu chứng: hết thanh cuộn thứ hai nhưng người dùng vẫn phải cuộn tìm phân trang.
- C là đích đến đúng về lâu dài nhưng đòi đổi `.ef-table-wrap` ở 7 trang — quá đắt cho một lỗi P0 xuất hiện ở mọi route.
- B sửa đúng gốc (nhốt phần tử absolute + một mô hình cuộn) và mang lại giá trị của C (pager luôn thấy) với 3 file thay đổi.

## Tiêu chí nghiệm thu
1. `document.scrollingElement.scrollHeight - innerHeight = 0` trên `/batches` ở 1440×900 và 768×1024.
2. `.ef-pagination` có `bottom <= innerHeight` ở cả trạng thái chưa cuộn và đã cuộn 400px.
3. Không hồi quy: `/login` vẫn cuộn được (auth dùng layout khác), `vue-tsc` + `vitest` xanh.
