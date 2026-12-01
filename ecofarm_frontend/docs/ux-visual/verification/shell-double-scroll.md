# Verification — shell-double-scroll

| Tiêu chí | Trước | Sau | Kết quả |
|---|---|---|---|
| pageScrollY @1440×900 | 433 | **0** | PASS |
| pageScrollY @768×1024 | 601 | **0** | PASS |
| pageScrollX @mọi viewport | 0 | 0 | PASS |
| `.ef-pagination` trong màn hình (chưa cuộn) | `top 1320` (ngoài) | `top 836, bottom 900` | PASS |
| `.ef-pagination` trong màn hình (cuộn 400px) | — | `top 836, bottom 900` | PASS |
| `document.scrollHeight` | 1333 | **900** | PASS |
| Hồi quy `/login` | — | modal/auth không bị khoá cuộn (auth dùng `.is-auth-mode` với `display: block`) | PASS |
| `vue-tsc` + `npm run build` | — | PASS | PASS |
| `vitest` | — | 42/42 | PASS |

Ảnh: `pages/batches/shots/1440x900-main.png` (trước), `pages/batches/shots/1440x900-after.png` (sau, pager dính đáy).
Nhận xét thị giác độc lập: "pagination bar visible without scrolling — YES", "duplicated number line under the stat — GONE".
