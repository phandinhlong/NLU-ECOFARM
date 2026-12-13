# Inventory — EcoFarm

## Design system
- Tokens: `src/styles/index.css` (`:root`). 3 tầng bề mặt: canvas `#F7F9F7`, sidebar `#0E1F17`, card `#FFFFFF`; accent duy nhất `#15803D`; teal `#0F766E` chỉ cho Blockchain.
- Components: `src/components/common/*` (EfPagination, EfFocusStrip, SortHeader, SoftBadge, StageRail, PagerBar), `src/components/layout/*` (AppSidebar, TopHeader, BreadcrumbsBar, MainContent, QuickSearchPalette).
- Không có script enforce design system trong repo; kiểm bằng `vue-tsc` + Playwright audit.

## Trang được audit lần này
| Route | Tên | Trạng thái |
|---|---|---|
| `/batches` | Quản lý lô dưa | có dữ liệu (20+ lô), mặc định 10 dòng/trang, 2 trạng thái: có/không có bộ lọc |

## Trạng thái cần đạt
- populated (mặc định), filtered (chọn chip trạng thái), empty (lọc không ra), loading (skeleton), mobile 390 (danh sách card), tablet 768 (ẩn 3 cột phụ).

## Viewports
`1440x900`, `768x1024`, `390x844`.

## Ngoài phạm vi lần này
`/dashboard`, `/greenhouses`, `/varieties`, `/certificates`, `/shipments`, `/batches/exported`, `/events/review`, `/batch-activation`, `/qc-harvest` — chưa audit trong lượt này (xem report.md, mục Coverage gaps).
