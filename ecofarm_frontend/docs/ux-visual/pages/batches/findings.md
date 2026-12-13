# Findings — /batches (Quản lý lô dưa)

## Kết luận theo khung hình
- **1440×900** — `shots/1440x900-main.png`. Bố cục rõ, một CTA chính ("+ Tạo lô mới"), nhưng trang **cuộn 433px** trong khi `<main>` cũng tự cuộn: hai thanh cuộn, thanh phân trang ở y=1320 (ngoài màn hình 900px). Thẻ số liệu lặp lại 3 con số ở cả dòng phụ và 3 ô bên phải.
- **768×1024** — `shots/768x1024-main.png`. Cùng lỗi cuộn kép (601px), thêm một dải trắng chết dưới bảng.
- **390×844** — `shots/390x844-main.png`. Danh sách card, không tràn ngang, không có lỗi tương phản; cuộn dọc là bình thường với danh sách mobile.

## Bảng lỗi
| id | level | element | problem | norm | evidence | severity | loại |
|---|---|---|---|---|---|---|---|
| F1 | page | `html` | Document cuộn thêm 433px dù shell là 900px | L1, L6 | audit.json → `viewport.pageScrollY = 433` | **P0** | measured |
| F2 | page | `.ef-pagination` | Phân trang ở y=1320, ngoài màn hình, phải cuộn trong `<main>` mới thấy | L2 | `pagerTop: 1320` | **P1** | measured |
| F3 | component | `span.visually-hidden` (absolute) | Phần tử absolute thoát khỏi vùng cuộn của `<main>` (top=1332), kéo dài `<html>` | L1 | `positioned[] top:1332` | **P0** | measured |
| F4 | component | `.ef-focus__hint` | Dòng phụ lặp lại đúng 3 con số đã hiện ở 3 ô bên phải (12/5/3) | C2 | ảnh 1440x900-main | P2 | observed |
| F5 | component | `.ef-daycount` | "80 ngày" 18px đậm giữa bảng 14px → nặng hơn cả tiêu đề cột | H3, D1 | CSS `--fs-lg` | P2 | measured |
| F6 | table | cột "Công nhân" | Giá trị trần `0` / `1`, thiếu đơn vị, lệch quy ước "—" của các cột khác | C1, H6 | ảnh 1440x900-main | P2 | observed |
| F7 | table | cột "Tiến trình" | 5/10 dòng chỉ có vạch nhạt, không đọc được đang ở bước nào | C3 | ảnh 1440x900-main | P2 | observed |
| F8 | toolbar | hàng 11 chip lọc | Dày, chiếm trọn một dòng, không có nhóm | D2 | geom `unevenRows: batch-status-chips` | P3 | measured |
| F9 | table | `a.ef-code` | Vùng chạm cao 14px (chỉ là dòng chữ) | — | `smallTargets` 10 mục | P3 | measured |

## Đạt tốt, giữ nguyên
- Không tràn ngang ở cả 3 khung hình (`pageScrollX = 0`).
- 0 vi phạm tương phản; 5 cỡ chữ (12/14/18/24/30) — đúng ngân sách H3.
- Chỉ **một** nút primary trên màn hình; nút phá huỷ dùng đỏ nhạt, không lấn át CTA.
- Chip lọc phản ánh trạng thái thật; bảng có sắp xếp 3 trạng thái và phân trang 10/25/50.
