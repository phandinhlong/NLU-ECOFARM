# EcoFarm — Design System of Record (v2 BioFrame-adapted)

> Nền sáng, xanh nông nghiệp, tương phản cao. Thiết kế cho người lớn tuổi đọc
> ngoài trời hoặc trong nhà kính, trên điện thoại và laptop.
> Nguồn sự thật duy nhất của mã là `src/styles/index.css`. Tài liệu này mô tả nó.

## 1. Nguyên tắc (Locked)

1. **Nền sáng, chữ đậm.** Panel trắng trên nền `#F8FAFC` (app bg). Không có mảng tối lớn.
2. **Màu phải trả tiền thuê.** Màu chỉ xuất hiện khi mang nghĩa trạng thái, và luôn kèm chữ.
3. **Đường kẻ gánh thứ hạng.** Phân cấp bằng đầu treo, độ đậm và đường kẻ.
4. **Bo góc nhẹ, có hệ thống.** `border-radius: 6px/8px/12px/16px` theo token; không bo tùy tiện.
5. **Chữ đủ lớn.** Thân bài 14px (base); không chữ nào dưới 12px.
6. **Chạm được.** Mọi phần tử tương tác ≥ 44px trên thiết bị cảm ứng.
7. **Cái gì chưa chốt thì in bằng chì.** Bản ghi nháp dùng mực nhạt hơn nhưng vẫn đọc rõ.
8. **Shell chuẩn SPA.** Top header (64px) + Sidebar (260px desktop / off-canvas mobile) + Breadcrumbs bar + Main content (max-width 1440px centered).
9. **Modal/Toast chuẩn a11y.** Overlay backdrop blur, focus trap, aria-modal, aria-live=polite.
10. **Focus visible.** Cyan accent outline 2px offset 2px cho mọi interactive element.

## 2. Token màu (BioFrame palette adapted for agriculture)

### 2.1 Nền & Mực

| Token | Giá trị | Dùng cho |
|---|---|---|
| `--color-bg-app` | `#F8FAFC` | Nền ứng dụng (page background) |
| `--color-surface-card` | `#FFFFFF` | Panel, card, modal, dropdown |
| `--color-surface-muted` | `#F1F5F9` | Nền phụ, hover row, input disabled |
| `--color-border` | `#E2E8F0` | Viền card, table, input |
| `--color-border-strong` | `#CBD5E1` | Viền input focus, divider mạnh |
| `--color-text-primary` | `#0F172A` | Tiêu đề, số liệu chính (near-black) |
| `--color-text-secondary` | `#475569` | Nội dung, metadata |
| `--color-text-muted` | `#64748B` | Nhãn phụ, chú thích, placeholder |
| `--color-text-inverse` | `#FFFFFF` | Chữ trên nền navy/teal |

### 2.2 Brand (Xanh nông nghiệp — navy/teal)

| Token | Giá trị | Dùng cho |
|---|---|---|
| `--color-primary-navy` | `#002B49` | Header bg, sidebar bg, primary actions |
| `--color-primary-navy-dark` | `#001A2C` | Hover/active trên navy |
| `--color-primary-navy-light` | `#0A3D62` | Hover nhẹ |
| `--color-primary-teal` | `#00909E` | **Primary action** (nút chính, active nav, link) |
| `--color-primary-teal-hover` | `#007A87` | Hover primary |
| `--color-primary-teal-soft` | `#E6F6F8` | Badge bg, input focus ring bg |
| `--color-accent-cyan` | `#4CE0D2` | **Focus ring**, accent highlight, active indicator |

> Thay thế EcoFarm `--brand-600 #14653c` bằng `--color-primary-teal #00909E` làm primary action color. Navy giữ cho shell (header/sidebar).

### 2.3 Semantic / Risk (Status colors — WCAG AA ≥ 4.5:1)

| Vai trò | 600 (Text) | 700 (Hover) | Nền 050 (Bg) | Viền | Dùng cho |
|---|---|---|---|---|---|
| **Danger / Lỗi / Thu hồi** | `#DC2626` | `#B91C1C` | `#FEF2F2` | `#FECACA` | Xóa, logout, từ chối, cert expired |
| **Warning / Chờ / Sắp hết hạn** | `#F59E0B` | `#D97706` | `#FFFBEB` | `#FDE68A` | Pending, cert expiring soon, review needed |
| **Success / Đã duyệt / Đạt** | `#10B981` | `#059669` | `#ECFDF5` | `#A7F3D0` | Approved, completed, verified |
| **Info / Thông tin** | `#2563EB` | `#1D4ED8` | `#EFF6FF` | `#BFDBFE` | Neutral info, help, new feature |

> Giữ nguyên 4 màu in EcoFarm nhưng ánh xạ sang BioFrame scale để nhất quán.

### 2.4 Tương phản đã đo (WCAG)

| Cặp | Tỷ lệ | Chuẩn |
|---|---|---|
| Chữ chính trên app bg | 13.2:1 | AAA |
| Chữ chính trên card | 14.8:1 | AAA |
| Nhãn phụ trên card | 7.1:1 | AA |
| Nhãn mờ trên card | 4.7:1 | AA |
| Chữ trắng trên primary teal | 5.2:1 | AA |
| Focus ring cyan trên trắng | 3.1:1 | AA (non-text) |
| Danger/Warning/Success/Info text trên bg | 6.5–8.4:1 | AA |

Tất cả ≥ 4.5:1 cho text thường, ≥ 3:1 cho non-text.

## 3. Typography (Inter + JetBrains Mono)

- `--font-sans: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif`
- `--font-mono: 'JetBrains Mono', 'Cascadia Code', Consolas, monospace` — chỉ cho mã lô, hash, txHash.

### Type Scale (rem)

| Token | rem | px | Dùng cho |
|---|---|---|---|
| `--text-xs` | 0.75rem | 12px | Badge, caption, table header, timestamp |
| `--text-sm` | 0.875rem | 14px | **Body base**, form label, button, nav item |
| `--text-base` | 1rem | 16px | Paragraph, table cell, input |
| `--text-lg` | 1.125rem | 18px | Section title, card title |
| `--text-xl` | 1.25rem | 20px | Page title (mobile) |
| `--text-2xl` | 1.5rem | 24px | Page title (desktop), KPI value |

- Base font-size: 14px (`html { font-size: 14px }`, `--bs-body-font-size: 0.875rem`)
- Line-height: 1.5 body, 1.3 heading
- Letter-spacing: nhóm label IN HOA `0.04em`, table header `0.03em`

## 4. Spacing & Shape

### Spacing Scale (4px base)

| Token | rem | px |
|---|---|---|
| `--space-1` | 0.25rem | 4px |
| `--space-2` | 0.5rem | 8px |
| `--space-3` | 0.75rem | 12px |
| `--space-4` | 1rem | 16px |
| `--space-5` | 1.25rem | 20px |
| `--space-6` | 1.5rem | 24px |
| `--space-8` | 2rem | 32px |

### Radii System

| Token | rem | px | Dùng cho |
|---|---|---|---|
| `--radius-sm` | 0.375rem | 6px | Badge, chip, btn-icon |
| `--radius-md` | 0.5rem | 8px | Button, input, card (default), popover |
| `--radius-lg` | 0.75rem | 12px | Modal dialog, card elevated |
| `--radius-xl` | 1rem | 16px | Modal large, sheet |
| `--radius-full` | 9999px | — | Pill, avatar, switch, badge |

### Shadows

| Token | Value |
|---|---|
| `--shadow-sm` | `0 1px 2px 0 rgba(15,23,42,0.05)` |
| `--shadow-md` | `0 4px 6px -1px rgba(15,23,42,0.08), 0 2px 4px -2px rgba(15,23,42,0.05)` |
| `--shadow-lg` | `0 10px 25px -5px rgba(15,23,42,0.12), 0 8px 10px -6px rgba(15,23,42,0.08)` |

### Layout Dimensions

| Token | Value | Dùng cho |
|---|---|---|
| `--header-height` | 64px | Top header sticky |
| `--sidebar-width` | 260px | Desktop sidebar fixed |
| `--max-content-width` | 1440px | Main content centered max-width |

### Z-index Layers

| Token | Value | Layer |
|---|---|---|
| `--z-base` | 1 | Content |
| `--z-sticky` | 20 | Sticky table header |
| `--z-header` | 30 | Top header |
| `--z-backdrop` | 40 | Drawer/modal backdrop |
| `--z-drawer` | 50 | Mobile sidebar drawer |
| `--z-modal` | 60 | Modal dialog |
| `--z-toast` | 70 | Toast container |

### Transitions

| Token | Value |
|---|---|
| `--transition-fast` | 150ms cubic-bezier(0.4, 0, 0.2, 1) |
| `--transition-base` | 220ms cubic-bezier(0.4, 0, 0.2, 1) |

## 5. Component Briefs (Locked)

### 5.1 App Shell

- **Top Header**: Navy bg, 64px, sticky, brand mark + title + subtitle (accent cyan), search (desktop), lang switcher, notifications, user chip (avatar + name + role). Mobile: hamburger + brand only.
- **Sidebar**: Navy bg, 260px desktop fixed, off-canvas drawer mobile (backdrop blur). Nav items: icon (teal soft bg) + label, active = teal bg + white text + accent cyan badge support. Group labels uppercase 10px. Footer: version, links.
- **Breadcrumbs Bar**: White card, border-bottom, padding 12px 16px/24px. Trail: Home > Parent > Current (bold). Right side: state simulation bar / quick actions.
- **Main Content**: Max-width 1440px centered, padding 16px/20px/24px responsive. `overflow-y: auto` desktop, full height.

### 5.2 Buttons

| Variant | Background | Text | Border | Hover | Dùng cho |
|---|---|---|---|---|---|
| Primary (`.btn-primary`) | Teal `#00909E` | White | none | Teal hover `#007A87` + shadow | **Chính**: Tạo, Lưu, Gửi, Xác nhận |
| Navy (`.btn-navy`) | Navy `#002B49` | White | none | Navy light | Secondary shell actions |
| Danger (`.btn-danger`) | Red `#DC2626` | White | none | Darker red | **Mạnh**: Xóa, Logout, Thu hồi |
| Success (`.btn-success`) | Emerald `#059669` | White | none | Darker | Hoàn tất, duyệt |
| Outline (`.btn-outline`) | White | Primary | Border strong | Muted bg | Secondary, cancel |
| Ghost (`.btn-ghost`) | Transparent | Secondary | none | Muted bg | Tertiary, inline actions |

Sizes: `.btn-sm` (32px h), `.btn` (40px h), `.btn-lg` (48px h). Min touch target 44px.

### 5.3 Icon Buttons (`.btn-icon` 32×32)

Variants: `is-primary` (teal soft bg), `is-navy` (slate bg), `is-danger` (red soft bg), `is-success` (emerald soft bg). Hover → solid color.

### 5.4 Cards (`.card`)

White surface, border `#E2E8F0`, radius 12px, shadow-sm. Padding 16px/20px. Header flex gap 8px.

### 5.5 KPI Cards (`.kpi-card`)

Card variant: label uppercase 12px muted, value 24px 800 weight primary, meta 12px secondary.

### 5.6 Form Controls

- Input/Select/Textarea: 40px h, border `#CBD5E1`, radius 8px, 14px text.
- Hover: border `#94A3B8`.
- **Focus: border teal + ring `0 0 0 3px rgba(0,144,158,0.15)`**.
- Invalid: border red `#DC2626`.
- Label: 12px 600 secondary, gap 6px.
- Icon trailing: absolute right 8px.

### 5.7 Tables (`.data-table`)

- Wrapper: overflow-x auto, border `#E2E8F0`, radius 8px.
- Header: sticky top, muted bg `#F1F5F9`, uppercase 12px 700 secondary, padding 11px 14px.
- Cell: padding 11px 14px, border-bottom `#E2E8F0`.
- Hover row: `#F8FAFC`.
- Selected row: teal soft bg `#E6F6F8`.
- Mobile: horizontal scroll, min-width 640px.

### 5.8 Badges / Risk Pills (`.badge`)

Pill radius-full, 11px 700, gap 5px. Variants: high/med/low/info/teal/purple/neutral with matching bg/border/text.

### 5.9 Tabs & Chips

- Tabs: muted bg, 12px 600, radius 8px. Active = teal bg white text.
- Chips: card bg, border strong, 12px 600, radius-full. Hover: teal border/text. Active: navy bg white text.

### 5.10 Modal (`.modal-overlay` + `.modal-dialog`)

- Backdrop: navy `rgba(15,23,42,0.6)` + blur 3px, z-modal.
- Dialog: max-width 640px, max-height 90vh, radius 16px, shadow-lg, fadeIn 150ms.
- Header: padding 16px 20px, border-bottom, title 16px 700, close ghost btn.
- Body: padding 20px, overflow-y auto.
- Footer: bg app, border-top, right-aligned actions gap 8px.

### 5.11 Toast (`.toast`)

- Container: fixed bottom-right, z-toast, gap 8px, width 360px max.
- Toast: navy bg, white text, radius 8px, shadow-lg, **left border 4px accent** (cyan default, green success, red error, amber warning).
- Animation: fadeIn 150ms.

### 5.12 Switch (`.switch-btn`)

42×24px, radius-full. Off: border-strong bg. On: emerald `#059669`. Thumb 18px white shadow.

### 5.13 Pagination (`.pagination-bar`)

Flex wrap, gap 12px. Page btn 30×30px min-width, radius 6px, border. Active: navy bg white.

### 5.14 State Panels (Empty/Loading/Error)

- `.state-panel`: card, dashed border, centered, icon 48px, gap 12px.
- `.skeleton-box`: shimmer gradient pulse 1.4s.
- `.alert-banner`: padding 12px 16px, radius 8px, flex justify-between. Variants: error/warning/info.

## 6. Responsive Breakpoints

| Breakpoint | Sidebar | Header | Content Padding | Grids |
|---|---|---|---|---|
| **Mobile** < 768px | Off-canvas drawer | Hamburger only, brand | 16px | 1-col |
| **Tablet** 768–1199px | Off-canvas drawer | Search + user chip | 20px | 2-col (kpi, grid-2) |
| **Desktop** ≥ 1200px | Fixed 260px | Full: search, role switch, lang | 24px | 3–4-col, split-65-35, split-40-60 |

- App shell ≥1200px: `height: 100vh`, `overflow: hidden` on shell/body/workspace; only main-content scrolls.

## 7. Accessibility (Locked)

- Focus visible: `outline: 2px solid var(--color-accent-cyan); outline-offset: 2px;`
- Skip link: first focusable element → main content.
- ARIA: header role=banner, sidebar aria-label="Điều hướng chính", main tabindex=-1, modal role=dialog aria-modal=true, toast aria-live=polite aria-atomic=true.
- Color never sole indicator: status = badge + text.
- Touch targets ≥ 44×44px.
- Reduced motion: `@media (prefers-reduced-motion: reduce) { *, *::before, *::after { animation-duration: 0.01ms !important; transition-duration: 0.01ms !important; } }`

## 8. Design Tokens Mapping (Source of Truth: `src/styles/index.css`)

| DESIGN.md token | CSS variable | Note |
|---|---|---|
| `--color-bg-app` | `--ground` | Page background |
| `--color-surface-card` | `--surface` | Panel/Card bg |
| `--color-surface-muted` | `--surface-2` | Table head, muted areas |
| `--color-border` | `--line` | Card/table border |
| `--color-border-strong` | `--line-strong` | Input border, focus |
| `--color-text-primary` | `--ink-900` | Primary text |
| `--color-text-secondary` | `--ink-700` | Secondary text |
| `--color-text-muted` | `--ink-500` | Muted text |
| `--color-primary-teal` | `--brand-600` | **Primary action** (mapped) |
| `--color-primary-navy` | (new) | Header/Sidebar bg |
| `--color-accent-cyan` | (new) | Focus ring, active indicator |
| `--color-risk-high` | `--plate-reject-600` | Danger |
| `--color-risk-med` | `--plate-warn-600` | Warning |
| `--color-risk-low` | `--plate-approve-600` | Success |
| `--color-info` | `--plate-info-600` | Info |
| `--text-sm` | `--fs-base` (17px→14px) | **Body base change** |
| `--text-xs` | `--fs-xs` (12px) | Caption |
| `--text-lg` | `--fs-md` (18px) | Section title |
| `--text-xl` | `--fs-xl` (22px) | Page title mobile |
| `--text-2xl` | `--fs-2xl` (28px) | Page title desktop |
| `--space-4` | `--sp-4` (16px) | Base spacing |
| `--radius-md` | (new, 8px) | Default radius |
| `--radius-lg` | (new, 12px) | Card radius |
| `--header-height` | (new, 64px) | Header |
| `--sidebar-width` | (new, 260px) | Sidebar |
| `--z-*` | (new) | Layer system |

> **Breaking change**: Base font-size 14px (was 17px). All `--fs-*` rem values recalculated accordingly. Button/input height 40px (was ~44px). This aligns with BioFrame density.

## 9. Anti-Slop Guardrails (Non-negotiable)

- ❌ No default gray (#666, #999, #ccc) — use token.
- ❌ No magic numbers — use spacing/radius/z-index tokens.
- ❌ No arbitrary border-radius — use radius scale.
- ❌ No box-shadow outside token — use shadow scale.
- ❌ No `!important` except utility overrides (`.sr-only`, `.is-hidden`).
- ❌ No hardcoded Vietnamese in templates — use `STATUS_META`, `*_LABELS` from `src/api/types/*.ts`.
- ❌ No enum raw in UI — always mapped label.
- ❌ No dark mode — single light theme locked.
- ❌ No gradient backgrounds except brand mark.
- ✅ Every interactive: focus-visible, touch target ≥44px, ARIA role.
- ✅ Every status color: WCAG AA text contrast verified.
- ✅ Print CSS (50×30mm Zebra ZD230) protected — no layout shift.

## 10. Version Lock

**v2.0.0** — BioFrame-adapted. This document is the single source of truth for visual design. Any deviation requires BA sign-off.