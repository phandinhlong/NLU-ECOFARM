# BRD — <Tên hệ thống>

> Mẫu: copy thành `docs/brd.md` rồi điền. Mục nào chưa biết thì ghi `?` và đưa vào
> phần "Câu hỏi mở", đừng để trống.

- **Phiên bản**: 0.1 · **Ngày**: <dd/mm/yyyy> · **Người đặt hàng**: <tên>

---

## 1. Bối cảnh (đúng 5 câu)

1. Ai đang làm việc này: ...
2. Hiện làm bằng: ...
3. Đau nhất ở: ...
4. Muốn đạt: ...
5. Đo bằng: ...

---

## 2. Actor và quyền

| Vai trò | Mô tả | Được làm | Bị cấm |
|---|---|---|---|
|  |  |  |  |

---

## 3. Chức năng

| Mã | Chức năng | Actor | Ưu tiên | Màn hình |
|---|---|---|---|---|
| CN-01 |  |  | bắt buộc |  |
| CN-02 |  |  | nên có |  |
| CN-03 |  |  | để sau |  |

Ưu tiên chỉ có 3 mức: **bắt buộc** (không có thì không dùng được), **nên có**,
**để sau** (ghi vào mục 7).

---

## 4. Luồng chính (mỗi luồng 5–9 bước, không dùng thuật ngữ kỹ thuật)

### Luồng 1 — <tên>
1. ...
2. ...

### Luồng 2 — <tên>
1. ...

---

## 5. Quy tắc nghiệp vụ

| Mã | Quy tắc | Kiểm bằng |
|---|---|---|
| BR-01 |  |  |
| BR-02 |  |  |

Viết dạng kiểm được: "BR-03: không cho thu hoạch khi chưa có kết quả kiểm định đạt" →
kiểm bằng cách bấm nút Thu hoạch trên lô chưa kiểm định.

---

## 6. Dữ liệu mẫu (5–10 bản ghi thật, đã ẩn thông tin nhạy cảm)

```
<dán bảng hoặc JSON>
```

---

## 7. Không làm trong phiên bản này

- ...
- ...
- ...

(Bắt buộc ≥ 3 dòng. Đây là mục bảo vệ cả hai bên khỏi phạm vi phình.)

---

## 8. Giả định (AI tự quyết, người đặt hàng có quyền phủ nhận)

| # | Giả định | Nếu sai thì ảnh hưởng |
|---|---|---|
| G1 |  |  |

---

## 9. Tiêu chí nghiệm thu

| # | Khi… | Thì… | Kiểm bằng |
|---|---|---|---|
| AC-1 |  |  | mắt / lệnh |
| AC-2 |  |  |  |

---

## 10. Câu hỏi mở

| # | Câu hỏi | Ai trả lời | Hạn |
|---|---|---|---|
| Q1 |  |  |  |

---

## 11. Mốc thời gian

| Mốc | Nội dung | Ngày |
|---|---|---|
| M1 | Bản chạy được trên máy dev (bước 1–5) |  |
| M2 | Kiểm chứng xong (bước 6) |  |
| M3 | Lên production (bước 7–8) |  |
