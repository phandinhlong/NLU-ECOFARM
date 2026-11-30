# Verification — lọc Neo blockchain ở `/batches/exported`

## Finding (F10, P1)
Bộ lọc **Neo blockchain = "Chưa neo"** trả về bảng rỗng trong khi dải điểm nhấn cùng
trang báo **18 lô chưa neo**. Bảng còn in cột "Neo blockchain" = *Đã xác nhận* cho cả
20 dòng, mâu thuẫn trực tiếp với con số 18.

## Nguyên nhân gốc
Frontend lọc và hiển thị theo `anchorStatus` do backend trả về. Trên dữ liệu thật
(`GET /api/v1/batches/exported`, 20 dòng), **mọi dòng đều có `anchorStatus = "CONFIRMED"`** —
đó là xác nhận của **sổ cái nội bộ**, không phải bằng chứng đã ghi lên chuỗi công khai.
Sự thật "đã neo công khai" chỉ nằm ở `publicTxHash` (2/20 dòng có giá trị).

Vì vậy: dải điểm nhấn đếm theo `publicTxHash` → 2 đã neo / 18 chưa neo; còn bộ lọc
`PENDING` so khớp `anchorStatus` → 0 dòng. Hai chỗ dùng hai định nghĩa khác nhau.

Đo trước khi sửa (`node .audit/exp.cjs`):

```
anchorStatus dist { CONFIRMED: 20 }
AFTER FILTER PENDING: … Đã neo chuỗi 2 | Chưa neo 18 | … (bảng: "Không có lô đã xuất")
```

## Cách sửa
`ExportedBatchView.vue`: suy ra `anchorState` **một lần** cho mỗi dòng và dùng chung cho
lọc, sắp xếp, badge và dải điểm nhấn.

| `anchorState` | Điều kiện | Nhãn badge | Tone |
|---|---|---|---|
| `FAILED` | `anchorStatus ∈ {FAILED, ANCHOR_FAILED}` | Neo lỗi | danger |
| `PUBLIC` | có `publicTxHash` | Đã neo chuỗi | success |
| `PRIVATE_ONLY` | còn lại | Chưa neo | warning |

Kèm theo: tiêu đề cột sắp xếp theo `anchorState`; badge có `title` in `publicTxHash`
để đối chiếu được; trạng thái rỗng khi lọc không khớp hiện "Không lô nào khớp bộ lọc"
thay vì bảng trắng + pager; `PagerBar` chỉ hiện khi có dòng.

## Tiêu chí nghiệm thu (đo bằng `node .audit/exp2.cjs`)

| Bộ lọc | Kỳ vọng | Kết quả đo |
|---|---|---|
| Tất cả | 10 dòng/trang, badge trộn 2 "Đã neo chuỗi" + 8 "Chưa neo" | PASS |
| Đã neo chuỗi công khai | 2 dòng, khớp ô "Đã neo chuỗi 2" | PASS (2 dòng, toàn badge "Đã neo chuỗi") |
| Chưa neo chuỗi công khai | 18 dòng (10/trang + pager) | PASS |
| Neo lỗi | 0 dòng + empty state đúng | PASS ("Không lô nào khớp bộ lọc") |
| Chưa neo + Còn tem chưa in | giao của hai điều kiện | PASS (10 dòng) |
| Đặt lại | trở về 10 dòng/trang | PASS |

Không hồi quy: `vue-tsc` sạch, `npm run build` PASS, `vitest` 42/42.
