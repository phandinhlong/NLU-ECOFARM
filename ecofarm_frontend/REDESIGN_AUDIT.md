# REDESIGN AUDIT — NLU EcoFarm

**Ngày:** 2026-11-26
**Phạm vi:** toàn bộ giao diện frontend Vue 3 hiện có (8 route nghiệp vụ + 4 route công khai/xác thực)
**Đầu vào:** phản hồi thực tế *"Giao diện hiện tại nhìn rối mắt, khó quan sát, thiếu sự phân cấp và
chưa tạo được trải nghiệm chuyên nghiệp."*

Báo cáo này ghi lại **hiện trạng trước redesign**, nguyên nhân gốc của cảm giác rối mắt, và những
ràng buộc phải giữ. Ảnh "trước" là ảnh chụp thật của bản bàn giao trước, lưu tại
`artifacts/screenshots-before/` (36 ảnh, 3 viewport × 12 màn hình).

---

## 1. Phương pháp

1. Đọc mã nguồn: `SPEC.md`, `CONVENTIONS.md`, `index.html`, `src/router/router.ts`,
   `src/styles/index.css`, toàn bộ `src/views`, `src/components`, `src/layouts`, service API và store.
2. Chạy ứng dụng thật với backend WildFly (`:8082`), PostgreSQL và 4 validator Besu; đăng nhập
   bằng tài khoản thật, đi qua từng màn hình.
3. Chụp ảnh **trước** ở 3 viewport: Mobile 390×844, Tablet 768×1024, Desktop 1440×900.
4. Đối chiếu từng màn hình với 9 tiêu chí: phân cấp thị giác, bố cục, khoảng cách, typography,
   màu sắc, component, điều hướng, mật độ dữ liệu, responsive.
5. Dùng skill thiết kế **Impeccable v4.8.0** để dựng "product truth" (`PRODUCT.md`), chọn hướng
   thiết kế bằng `concept-seed` (scope `direction`, mode `operate`), và áp **craft floor** của skill
   (cấm card lồng card, cấm gradient chữ, cấm sọc màu bên trái, cấm bóng cứng, cấm emoji làm icon,
   cấm template "hero metric").
6. Không suy đoán theo sở thích: mỗi vấn đề dưới đây đều chỉ ra được màn hình và ảnh chứng minh.

---

## 2. Nguyên nhân gốc của cảm giác "rối mắt"

Đây là 6 nguyên nhân thật, không phải "màu chưa đẹp".

### 2.1 Card lồng card ở mọi màn hình danh sách

Mỗi view bọc **bộ lọc trong một card có viền** rồi bọc **kết quả trong một card khác**. Ảnh
`before/batches/desktop-default.png` cho thấy hai khối viền lồng nhau, mỗi khối lại có bóng đổ nhẹ.
Mắt phải phân giải 2 lớp khung trước khi đọc được dữ liệu.

### 2.2 Ba hệ thống trạng thái cùng tồn tại

Trong cùng một bảng lô:

- badge Bootstrap `bg-success-subtle text-success` cho "Đạt kiểm định",
- badge xám mặc định cho "Nhập",
- chip tự chế `uppercase` + padding 6px ở một số chỗ khác.

Ba kích thước, ba bán kính, ba cách thể hiện. Người dùng không học được "trạng thái trông như thế nào".

### 2.3 Ba màu nhấn tranh nhau, không có vai trò

Xanh lá thương hiệu (nút primary, nav active), **xanh dương Bootstrap** (link mã lô, nút bước tiếp
theo, icon xác thực), và hổ phách (cảnh báo). Không màu nào được gán một vai trò cố định, nên
không màu nào dẫn mắt được.

### 2.4 Bóng đổ + viền cùng lúc trên mọi card ("ghost card")

`shadow-sm` cộng `border` khiến bề mặt vừa phẳng vừa nổi — hiệu ứng mờ nhòe, không tạo được tầng.
Cộng thêm `bg-body-tertiary` lặp lại, tổng cộng có 4 độ xám nền khác nhau trong một màn hình.

### 2.5 Kích thước chữ và khoảng cách tuỳ hứng

Rất nhiều `style="font-size: 12px"`, `style="width: 36px; height: 36px"`, `py-2.5`, `mb-1.5`,
`gap-1.5` nằm rải rác trong template. Không có thang nào; nhịp dọc thay đổi giữa các khối cùng
cấp, khiến trang "lệch" dù từng khối riêng lẻ vẫn ổn.

### 2.6 Không có câu trả lời chung cho "lô này đang ở đâu trong vòng đời"

Mỗi màn hình thể hiện vòng đời lô một kiểu: danh sách chỉ có chip trạng thái, chi tiết lô không có
tiến trình, màn kích hoạt có stepper riêng 3 bước không liên quan tới 6 trạng thái thật. Người dùng
phải tự ghép thông tin giữa các màn hình.

### 2.7 Hệ quả phụ: mật độ thấp giả tạo

Hàng bảng cao 83px, mỗi hàng chỉ 2 dòng chữ nhưng pad rộng; màn 900px chỉ thấy 8 lô. "Thoáng" nhưng
không hiệu quả — đúng loại khoảng trắng làm người dùng phải cuộn nhiều hơn.

---

## 3. Đánh giá 9 tiêu chí theo màn hình

Thang 1–5 (1 = kém, 5 = tốt). Cột "Trước" là đánh giá trên ảnh `screenshots-before/`; cột "Sau" là
đánh giá trên ảnh `screenshots/` sau khi triển khai, kèm bằng chứng ở các báo cáo khác.

| Màn hình | Phân cấp | Bố cục | Khoảng cách | Typography | Màu | Component | Điều hướng | Mật độ | Responsive |
|---|---|---|---|---|---|---|---|---|---|
| Dashboard | 2 → 4 | 3 → 4 | 2 → 4 | 2 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 2 → 4 | 3 → 4 |
| Danh sách lô | 2 → 4 | 2 → 4 | 2 → 4 | 3 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 2 → 5 | 3 → 5 |
| Chi tiết lô | 3 → 4 | 3 → 4 | 3 → 4 | 3 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 2 → 4 | 3 → 4 |
| Duyệt nhật ký | 2 → 4 | 3 → 4 | 3 → 4 | 2 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 2 → 4 | 2 → 4 |
| Kiểm định & Thu hoạch | 2 → 4 | 2 → 4 | 2 → 4 | 2 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 2 → 4 | 2 → 4 |
| Kích hoạt & In tem | 3 → 4 | 3 → 4 | 2 → 4 | 2 → 4 | 2 → 5 | 3 → 5 | 4 → 4 | 3 → 4 | 3 → 4 |
| Tra cứu công khai | 3 → 4 | 3 → 3 | 3 → 4 | 3 → 4 | 2 → 5 | 2 → 4 | 4 → 4 | 3 → 3 | 3 → 4 |
| Nhà màng / Giống / Chứng nhận | 2 → 4 | 2 → 4 | 2 → 4 | 3 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 2 → 5 | 3 → 5 |
| Nông dân (Lô của tôi) | 3 → 4 | 3 → 4 | 3 → 4 | 3 → 4 | 2 → 5 | 2 → 4 | 3 → 4 | 3 → 4 | 2 → 4 |
| Đăng nhập / Quên / Đặt lại | 3 → 4 | 3 → 4 | 3 → 4 | 3 → 4 | 2 → 5 | 2 → 5 | 4 → 4 | 4 → 4 | 3 → 4 |

Ghi chú trung thực:

- Điểm "Sau" là tự đánh giá dựa trên ảnh chụp và kiểm tra DOM, **không phải** kết quả khảo sát
  người dùng. Không có buổi test với người dùng thật trong phạm vi nhiệm vụ này.
- Tra cứu công khai vẫn giữ một cột hẹp ~520px trên desktop: đây là trang người tiêu dùng mở bằng
  điện thoại từ mã QR, nên bố cục ưu tiên điện thoại là quyết định có chủ đích, không phải bỏ sót.
- Điều hướng giữ 4/5 vì cấu trúc sidebar vốn đã đúng; thay đổi chủ yếu là trạng thái active và
  cách nhóm nhãn.

---

## 4. Vấn đề chi tiết theo màn hình

### 4.1 Dashboard

- 4 thẻ KPI rời, mỗi thẻ một icon nền màu khác nhau (xanh lá, xanh lá, **xanh dương**, **hổ phách**)
  → 4 điểm nhấn cùng lúc, không điểm nào là chính.
- Bộ lọc nằm trong một card riêng phía trên bảng → card lồng card.
- Bảng rỗng chiếm 1/3 màn hình mà không có hướng dẫn hành động.
- Nhãn "Chỉ đọc" màu xanh lá nằm cùng hàng tiêu đề, cạnh tranh với tiêu đề.

### 4.2 Danh sách lô

- Mã lô là link **xanh dương**, trạng thái là badge xám, nút tạo là xanh lá → 3 màu.
- Cột "Công nhân" hiển thị icon + "0 người" → icon không mang thêm thông tin.
- Không có cột tiến trình; trạng thái chỉ là một từ, không cho biết còn cách kích hoạt bao xa.
- Toolbar dùng 3 nút icon không nhãn (`filter`, `arrow-rotate-left`, `sliders`) — người dùng phải
  đoán.

### 4.3 Chi tiết lô

- Khối "Thông tin lô" là một card lớn với các dòng `border-bottom` tự chế, không có lưới nhãn/giá
  trị nhất quán; nhãn và giá trị cùng cỡ chữ nên khó quét.
- Nhật ký canh tác hiển thị **toàn bộ** key dữ liệu thô (`avgBrix`, `quarantineDaysRequired`,
  `systemSuggestedPassed`, `daysSinceSowing`…) dưới dạng `key: value` → 12 dòng dữ liệu kỹ thuật
  cho một sự kiện QC, không có nhãn tiếng Việt.
- Không có StageRail; người dùng không biết lô đang ở bước nào.

### 4.4 Duyệt nhật ký

- Hai cột nhưng cột trái và cột phải cùng "nặng" thị giác; không rõ đâu là hàng đợi, đâu là chi tiết.
- Nút "Duyệt" (primary), "Từ chối" (danger), "Đính chính" (secondary) đứng cạnh nhau với 3 màu đặc
  → 3 hành động cùng cấp, không hành động nào là chính.
- Trên mobile, chi tiết nằm **dưới** toàn bộ danh sách 20 sự kiện: chọn một sự kiện xong phải cuộn
  qua 20 thẻ mới thấy nội dung.

### 4.5 Kiểm định & Thu hoạch

- Không có tab; form QC và form thu hoạch nằm chung một luồng dài, người dùng không biết đang ở bước nào.
- Bảng 5 mẫu cuộn ngang trên mobile, cột "Đặc điểm vỏ lưới" bị cắt mất.
- Kết quả gợi ý đặt trong khối màu không có tiêu đề rõ; trạng thái đạt/không đạt dựa vào màu là chính.

### 4.6 Kích hoạt & In tem

- Stepper 3 bước không ánh xạ tới 6 trạng thái lô thật.
- Nút "Tiếp tục: Bước 2" dùng **xanh dương Bootstrap** hard-code trong `<style scoped>`, không theo
  hệ thống.
- Cảnh báo bất biến dùng nền đỏ nhạt + icon SVG tự vẽ, không phải component chung.

### 4.7 Tra cứu công khai

- Dùng xanh dương cho icon xác thực và tiêu đề hành trình → lệch bản sắc.
- Nút "Tra cứu" khi disabled vẫn nền xanh nhạt + chữ trắng → tương phản dưới 3:1.
- Khối blockchain trộn 3 hệ màu (xanh lá, xanh dương, hổ phách).

### 4.8 Danh mục (Nhà màng / Giống / Chứng nhận)

- Cùng lỗi card lồng card; bảng 20 dòng với 1 nút "Sửa" mỗi dòng nhưng không có trạng thái rỗng
  phân biệt "chưa có dữ liệu" và "lọc không ra".
- Ngày hiệu lực hiển thị ISO thô `2026-01-01 → 2027-01-01`.

### 4.9 Nông dân

- Card lô không có tiến trình, chỉ có chip trạng thái.
- Trên desktop vẫn hiện bottom-nav một mục, tạo cảm giác "app điện thoại bị kéo giãn".
- Mã lô dài xuống 3 dòng, làm các card cao thấp khác nhau.

### 4.10 Xác thực

- Trang đăng nhập là một card trắng giữa nền xám, không có bối cảnh thương hiệu.
- Các trang Quên/Đặt lại mật khẩu dùng `BCard` + `shadow` + input `border-0 shadow-sm` — input
  không có viền nên gần như vô hình trên nền trắng.

---

## 5. Ràng buộc phải giữ (không được phá khi redesign)

### 5.1 Nghiệp vụ

- Vòng đời lô: `DRAFT → GROWING → HARVESTED → QC_PASSED → ANCHORING → ACTIVE`, cộng `SHIPPED`,
  `REJECTED`, `ANCHOR_FAILED`, `RECALLED`. Luật chuyển trạng thái nằm ở backend.
- QC: 5 mẫu, Brix 13.0–15.0, khối lượng 1.2–1.8 kg, cách ly ≥ 15 ngày, tối đa 3 lần kiểm tra.
- Kích hoạt: khoá dữ liệu vĩnh viễn (FR-BAT-007), Merkle root, neo Besu QBFT + tuỳ chọn Polygon.
- Tem in 50 × 30 mm, 1 tem/lô hoặc 1 tem/trái, xuất ZPL cho Zebra.
- Phân quyền theo vai trò: ENGINEER, ADMIN, FARMER, PACKER, QUALITY_CONTROL.

### 5.2 Hợp đồng kiểm thử (không được đổi)

Các `id`, nhãn và chuỗi tiếng Việt sau được test E2E bám vào và **phải giữ nguyên**:

`#batchSelect`, `#activationBatchSelect`, `#batch-search`, `#batch-greenhouse`, `#batch-status`,
`#new-gh`, `#new-variety`, `#new-sow`, `#new-code`, `#gh-*`, `#v-*`, `#cert-*`, `#passedSwitch`,
`#harvestDateInput`, `#review-status`, `#review-greenhouse`, `#reject-reason`, `#amend-note`,
`#amend-occurred-at`, `#amend-reason`, `#task-worker`, `#task-type`, `#task-note`,
`#task-occurred-at`, `#unitCountInput`, `#publishPublicInput`, `#trace-code-input`,
`#edit-sow`, `#add-workers`, `.review-scroll button`, `.vietgap-cert-row`,
`.alert-success`, `.alert-danger`, `.ef-sidebar.is-open`,
`table tbody tr input[type="number"]`.

Chuỗi: "Thông tin lô", "Nhật ký canh tác", "Công việc", "Chứng nhận sắp hết hạn",
"Gợi ý: ĐẠT", "Gợi ý: CHƯA ĐẠT", "5/5 ĐÃ NHẬP", "Chọn một sự kiện để xem chi tiết.",
"Không tìm thấy lô phù hợp", "Xóa lọc", "Chưa có lô nào", "Quy chuẩn VietGAP",
"Lịch sử kích hoạt", "Khóa dữ liệu lô & Neo Blockchain", "In 1 tem QR lô dưa",
"Tổng quan hệ thống EcoFarm", "Quản lý lô dưa", "Danh sách lô dưa", "Lô của tôi".

### 5.3 Kỹ thuật

- Vue 3 + TypeScript, Router, Pinia, Vue Query, Axios — không đổi kiến trúc.
- Không mock dữ liệu, không hard-code số liệu để chụp ảnh đẹp.
- Không đổi API contract; mọi màn hình vẫn gọi đúng service hiện có.
- CSS in tem là ràng buộc cứng (xem `DESIGN_SYSTEM.md` §7).

---

## 6. Mục tiêu của hướng mới

| Mục tiêu | Cách đạt |
|---|---|
| Phân cấp rõ | Một tiêu đề trang, một hành động primary, panel phẳng có nhãn khối |
| Bớt nhiễu | Bỏ card lồng card; bộ lọc ra khỏi card; bỏ icon trang trí; bỏ bóng đổ trên card |
| Nhất quán | Một `.ef-chip` cho mọi trạng thái; một StageRail cho mọi nơi nói về vòng đời lô |
| Màu có luật | Xanh = hành động/bản sắc; đỏ = từ chối/lỗi; hổ phách = chờ; lam = thông tin |
| Đọc được | Thang chữ 11–28px, hai trọng lượng, số liệu dùng `tabular-nums` |
| Responsive thật | Bảng → card ở <768px; master–detail ở <992px; KPI 2×2 ở tablet |
| Giữ nghiệp vụ | Không đổi route, store, service, luật backend, hợp đồng test |
