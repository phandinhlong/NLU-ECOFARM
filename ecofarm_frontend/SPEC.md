# TÀI LIỆU ĐẶC TẢ GIAO DIỆN & TƯƠNG TÁC FRONTEND (SPEC.MD)
## HỆ THỐNG QUẢN LÝ & TRUY XUẤT NGUỒN GỐC DƯA LƯỚI SINH THÁI NLU-ECOFARM (MELON TRACE)

---

### 1. TỔNG QUAN HỆ THỐNG & MỤC TIÊU
- **Tên dự án:** NLU-ECOFARM (Melon Trace)
- **Lĩnh vực:** Nông nghiệp công nghệ cao, quản lý quy trình chuẩn VietGAP, tích hợp công nghệ đóng dấu dữ liệu Blockchain Private/Public phục vụ minh bạch và chống giả mạo nông sản.
- **Công nghệ Frontend mục tiêu:** HTML5 Semantic, CSS3 hiện đại (CSS Variables, Grid/Flexbox, Mobile-First), Vanilla JavaScript (ES6+ Modular, No Framework, No Console Errors).
- **Tiêu chuẩn thiết kế:**
  - Thiết kế Mobile-First, mượt mà trên 3 kích thước chuẩn:
    - **Mobile:** 390px × 844px (iOS/Android tiêu chuẩn)
    - **Tablet:** 768px × 1024px (iPad/Tablet đứng)
    - **Desktop:** 1440px × 900px (Màn hình Desktop/Laptop rộng)
  - Layout không gây thanh cuộn ngang (`overflow-x: hidden`), không đè chữ, ngắt dòng thông minh (`word-break: break-word`, `overflow-wrap: anywhere`).
  - Toàn bộ tài nguyên ảnh/biểu tượng sử dụng SVG thuần nhúng nội tuyến để triệt tiêu hoàn toàn lỗi 404 mạng.

---

### 2. BẢNG MÃ MÀU & HỆ THỐNG THIẾT KẾ (DESIGN TOKENS)

```css
:root {
  /* Màu chủ đạo thương hiệu Nông nghiệp Sinh thái */
  --primary-50: #f0fdf4;
  --primary-100: #dcfce7;
  --primary-200: #bbf7d0;
  --primary-500: #22c55e;
  --primary-600: #16a34a;  /* Màu thương hiệu chính: Xanh nông nghiệp sinh thái */
  --primary-700: #15803d;
  --primary-800: #166534;

  /* Màu thứ cấp (Dưa lưới chín & Nắng vàng) */
  --accent-50: #fffbeb;
  --accent-100: #fef3c7;
  --accent-500: #f59e0b;
  --accent-600: #d97706;  /* Màu cam dưa lưới ruột cam */

  /* Màu trạng thái hệ thống */
  --success: #10b981;
  --warning: #f59e0b;
  --danger: #ef4444;
  --info: #0ea5e9;
  --purple: #8b5cf6;

  /* Hệ màu trung tính (Neutrals) */
  --bg-main: #f8fafc;
  --bg-surface: #ffffff;
  --bg-sidebar: #0f172a;
  --bg-sidebar-hover: #1e293b;
  
  --text-main: #0f172a;
  --text-muted: #64748b;
  --text-light: #94a3b8;
  --text-inverse: #ffffff;

  --border-light: #e2e8f0;
  --border-focus: #16a34a;

  /* Đổ bóng & Bo góc */
  --radius-sm: 6px;
  --radius-md: 10px;
  --radius-lg: 16px;
  --radius-full: 9999px;

  --shadow-sm: 0 1px 2px 0 rgb(0 0 0 / 0.05);
  --shadow-md: 0 4px 6px -1px rgb(0 0 0 / 0.1), 0 2px 4px -2px rgb(0 0 0 / 0.1);
  --shadow-lg: 0 10px 15px -3px rgb(0 0 0 / 0.1), 0 4px 6px -4px rgb(0 0 0 / 0.1);
  --shadow-xl: 0 20px 25px -5px rgb(0 0 0 / 0.1), 0 8px 10px -6px rgb(0 0 0 / 0.1);

  /* Typography & Z-index */
  --font-family: 'Inter', system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  --transition-fast: 0.15s ease;
  --transition-normal: 0.25s ease;
  --z-sticky: 100;
  --z-drawer: 200;
  --z-modal-backdrop: 300;
  --z-modal: 310;
  --z-toast: 400;
}
```

---

### 3. ĐẶC TẢ CÁC MÀN HÌNH VÀ PHÂN HỆ CHỨC NĂNG

#### 3.1. Phân hệ 1: Tổng quan Nông trại (Dashboard)
- **Thẻ chỉ số tổng quan (KPI Metric Cards):**
  1. *Lô canh tác đang mở*: 8 lô vụ Thu Đông 2026.
  2. *Sản lượng ước tính*: 14.500 kg dưa lưới cao cấp.
  3. *Tỷ lệ chuẩn VietGAP*: 98.6% (Đạt tiêu chuẩn an toàn sinh học).
  4. *Khối Blockchain Merkle Root*: 1.428 giao dịch đã xác thực trên chuỗi khối riêng tư.
- **Biểu đồ giám sát vi khí hậu IoT Nhà màng:**
  - Nhiệt độ trung bình ($28.5^\circ\text{C}$), Độ ẩm không khí ($72\%$), EC dung dịch dinh dưỡng ($1.8\text{ mS/cm}$), pH đất/xơ dừa ($6.2$).
- **Bảng hoạt động canh tác gần nhất:**
  - Danh sách 5 tác vụ nhật ký vừa diễn ra, trạng thái phê duyệt (Đã duyệt / Chờ kiểm định).
- **Cảnh báo nông vụ tự động:**
  - Lô `BATCH-2026-ML01` chuẩn bị kiểm định độ ngọt Brix sau 3 ngày nữa.

#### 3.2. Phân hệ 2: Quản lý Lô Canh tác (Batches Management)
- **Thanh công cụ & Bộ lọc đa năng (Toolbar & Filter Bar):**
  - Ô tìm kiếm tức thì theo mã lô, tên giống, nhà màng.
  - Lọc theo Trạng thái: Tất cả, Đang ươm giống, Đang thụ phấn, Tạo vân lưới, Chờ QC, Đã thu hoạch.
  - Lọc theo Giống dưa: Kim Cô Nương, Huỳnh Long, Ruột Cam Taki Nhật Bản, Bảo Khuê.
  - Lọc theo Nhà màng: Nhà màng số 1 (GH-01), GH-02, GH-03, GH-04.
  - Nút thêm mới Lô (`+ Tạo Lô Canh Tác Mới`).
- **Danh sách Lô (Grid view trên Mobile/Tablet & Table view trên Desktop):**
  - Hiển thị: Mã lô, Giống, Nhà màng, Ngày gieo, Ngày dự kiến thu hoạch, Tiến độ ngày tuổi cây (Progress bar), Trạng thái Badge.
  - Các nút hành động nhanh: Xem nhật ký sự kiện, Xem chi tiết VietGAP/Blockchain, Quản lý tem QR.
- **Trạng thái giao diện đầy đủ:**
  - *Mặc định (Default)*: Dữ liệu mẫu 8 lô phong phú.
  - *Đang tải (Loading Skeleton)*: Hiệu ứng Shimmer mượt mà khi bấm tải lại / chuyển bộ lọc.
  - *Trống dữ liệu (Empty State)*: Khi tìm kiếm không khớp, hiển thị hình minh họa SVG + nút xóa lọc.
  - *Thông báo lỗi (Error Banner / Toast)*: Mô phỏng lỗi kết nối máy chủ với nút Thử lại.

#### 3.3. Phân hệ 3: Nhật ký Canh tác & Phê duyệt Sự kiện (Cultivation Events)
- **Dòng thời gian sự kiện (Event Timeline):**
  - Trình bày trực quan từng mốc sự kiện từ khi gieo hạt, bón phân gốc, tưới vi sinh, thụ phấn thủ công bằng ong mật, tỉa nhánh, bao trái đến đo brix.
  - Chi tiết từng sự kiện: Tên tác vụ, Thời điểm xảy ra, Kỹ sư phụ trách, Ảnh chứng thực, Mã băm giao dịch Blockchain Hash.
- **Bộ lọc sự kiện:**
  - Phân loại: Dinh dưỡng & Tưới tiêu, Phòng trừ sinh học, Tác vụ sinh trưởng, Thu hoạch & Đánh giá.

#### 3.4. Phân hệ 4: Kiểm soát Chất lượng & Thu hoạch (QC & Harvest)
- **Quy trình kiểm định chất lượng VietGAP:**
  - Tiêu chuẩn độ ngọt (Brix Refractometer) $\ge 12.5^\circ \text{Bx}$.
  - Trọng lượng tiêu chuẩn: $1.6 - 2.1\text{ kg/trái}$.
  - Độ phủ vân lưới (Netting pattern): Đạt trên 85% diện tích vỏ dưa.
  - Kiểm tra dư lượng thuốc BVTV & kim loại nặng: Âm tính (Pass).
- **Chức năng phê duyệt kết quả QC:**
  - Nút Xác nhận Đạt (Pass) $\rightarrow$ Tự động chuyển trạng thái Lô thành "Sẵn sàng thu hoạch & Đóng gói".
  - Nút Yêu cầu kiểm tra lại (Re-test) hoặc Hủy bỏ (Fail).

#### 3.5. Phân hệ 5: Đóng gói & Tem QR Blockchain (Packaging & QR Trace)
- **Mô phỏng Xem trước Tem nhãn truy xuất nguồn gốc (Interactive Sticker Preview):**
  - Tem thông minh kích thước chuẩn với Mã QR Vector trực quan.
  - Mã truy xuất duy nhất (UUID/Nonce), Chữ ký điện tử Ed25519 chứng thực không thể làm giả.
  - Quy cách đóng gói: Hộp quà tặng 1 trái cao cấp, Thùng 2 trái, Thùng 4 trái xuất khẩu.
  - Nút kích hoạt phát hành tem lên Blockchain và in tem.

#### 3.6. Phân hệ 6: Cổng Tra cứu Dành cho Người Tiêu Dùng (Public Consumer Portal)
- **Trải nghiệm khách hàng quét mã QR trên điện thoại:**
  - Giao diện thân thiện tối ưu cho màn hình di động.
  - Huy hiệu xanh: "ĐÃ XÁC THỰC BẢN QUYỀN BẰNG BLOCKCHAIN NLU".
  - Toàn bộ thông tin nguồn gốc: Tên trang trại, Chứng nhận VietGAP số hiệu 2026/VG-MELON, Bản đồ vị trí nông trại tại ĐH Nông Lâm TP.HCM, Hình ảnh trực tiếp từ nhà màng, Lịch sử bón phân hữu cơ và kết quả đo độ ngọt đạt $13.2^\circ\text{Bx}$.

---

### 4. ĐẶC TẢ CÁC THÀNH PHẦN TƯƠNG TÁC JAVASCRIPT (INTERACTIVE COMPONENTS)

1. **Mobile Drawer Navigation (Menu trượt di động):**
   - Nút Hamburger mở menu trượt với hiệu ứng trơn tru từ cạnh trái.
   - Lớp phủ tối mờ (Backdrop overlay) làm mờ nền; bấm ra ngoài hoặc bấm nút [X] để đóng.
   - Phím `Escape` tự động đóng menu. Khóa cuộn trang `body.no-scroll`.
2. **Tabs Switching (Chuyển đổi phân hệ không tải lại trang):**
   - Chuyển đổi giữa 6 phân hệ (Dashboard, Batches, Events, QC, Packaging, Public Trace) tức thì.
   - Cập nhật URL hash (`#dashboard`, `#batches`, `#events`, `#qc`, `#packaging`, `#trace`) hỗ trợ Back/Forward trình duyệt và bookmark.
3. **Modal Dialogs (Cửa sổ tương tác):**
   - *Modal Tạo Lô Canh Tác*: Form nhập liệu có validation kiểm tra dữ liệu bắt buộc, thông báo lỗi trường nhập, tính ngày thu hoạch tự động.
   - *Modal Chi tiết Lô & Bằng chứng Blockchain*: Hiển thị cấu trúc cây Merkle Tree proof, mã băm giao dịch, dữ liệu gốc.
   - *Modal Kiểm định QC Harvest*: Nhập số đo brix, cân nặng, tự động tính Pass/Fail.
   - Bấm backdrop hoặc bấm nút đóng để thoát; hỗ trợ phím `ESC`.
4. **Hệ thống Toast Notification:**
   - Hộp thông báo nổi góc trên màn hình: Success (xanh), Warning (vàng), Error (đỏ), Info (xanh dương).
   - Tự động mờ dần và biến mất sau 3.5 giây; có nút đóng thủ công.
5. **Bộ lọc & Tìm kiếm Thời gian Thực (Live Filter & Search):**
   - Gõ từ khóa tìm kiếm phản hồi tức thì với debounce 150ms.
   - Kết hợp nhiều bộ lọc đồng thời (Trạng thái AND Giống dưa AND Nhà màng).
   - Hiển thị badge số lượng kết quả tìm thấy.
6. **Mô phỏng Trạng thái Tải & Trống (Loading & Empty States):**
   - Nút "Mô phỏng Tải lại Dữ liệu (Simulate Reload)" hiển thị trạng thái Loading Skeleton trong 600ms.
   - Bộ lọc khi không có kết quả hiển thị Empty State với nút "Đặt lại bộ lọc".

---

### 5. TIÊU CHUẨN ĐÁNH GIÁ VÀ NGHIỆM THU (ACCEPTANCE CRITERIA)
- [x] Responsive 100% không cuộn ngang trên 390px, 768px, 1440px.
- [x] Tách bạch rõ ràng file HTML, file CSS và file JS thuần.
- [x] Dữ liệu mẫu phong phú, sinh động, thực tế đúng ngữ cảnh nông sản dưa lưới công nghệ cao NLU.
- [x] Không có lỗi trên Console DevTools (`console.error = 0`, không lỗi 404 hình ảnh/font).
- [x] Mọi tương tác Modal, Drawer, Tab, Form, Filter, Toast hoạt động mượt mà.
