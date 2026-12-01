# Feature Spec: EcoFarm UI Overhaul (BioFrame-adapted)

## 1. Scope & Objective

**Goal**: Align EcoFarm UI to professional SPA shell (BioFrame pattern) while preserving agricultural domain semantics (green/navy brand, status plates, print CSS). Fix: color harmony, missing accents, admin management pagination/sort/filter, layout clarity, component placement.

**Non-goals**: Backend API changes, blockchain logic, print template redesign.

## 2. Target Screens (Priority Order)

| Screen | Route | Current State | Required Work |
|---|---|---|---|
| **Dashboard** | `/` | KPI cards, expiring certs, recent batches | Shell integration, KPI card polish, accent rails |
| **Batch List** | `/batches` | Table 7-col, shoulder pane, filters | Pagination, sort, filter toolbar, responsive card fallback |
| **Batch Detail** | `/batches/:id` | Split log/info, stage rail | Column parity fix, log panel full width <lg, stage rail labels |
| **Events Review** | `/events/review` | Table + detail pane | Pagination, sort, filter, `is-active` accent bar |
| **Admin Users** | `/admin/users` | Basic table | **NEW**: Pagination, server-side sort, multi-column filter, role chip |
| **Admin Farms** | `/admin/farms` | Basic table | **NEW**: Pagination, sort, filter, status badge |
| **Admin Certificates** | `/admin/certificates` | Basic table | **NEW**: Pagination, sort, filter, expiry risk badge |
| **Settings / Profile** | `/settings` | Form sections | Modal confirm, toast feedback |

## 3. User Flows & States

### 3.1 Shell Navigation Flow
```
Login → Dashboard (shell loads) → Sidebar nav → [Batch List / Events / Admin]
    │
    ├─ Mobile: Hamburger → Drawer → Nav item → Close drawer
    ├─ Tablet: Hamburger → Drawer → Nav item
    └─ Desktop: Fixed sidebar → Hover/focus states
```
- Breadcrumb trail: `EcoFarm > Quản lý lô > Danh sách` (clickable parents)
- Active nav item: inset 3px teal left border, teal bg, white text

### 3.2 Batch List → Detail Flow
```
Batch List (table) → Row click → Batch Detail (split view)
    │
    ├─ Filters persist in URL query params
    ├─ Pagination state preserved
    └─ Back button → List with scroll position restored
```

### 3.3 Events Review Flow
```
Events Review → Filter toolbar (type, date range, status) → Table
    │
    ├─ Row click → Side detail pane (desktop) / Modal (mobile)
    ├─ `is-active` row: 3px teal left inset bar
    └─ Actions: Approve/Reject → Toast → Row update
```

### 3.4 Admin Management Flow (NEW)
```
Admin Users → Toolbar: Search + Role filter + Status filter + Sort dropdown
    │
    ├─ Pagination: 10/25/50 per page, server-driven
    ├─ Column sort: click header → asc/desc/none (3-state)
    ├─ Multi-filter: combine search + role + status
    └─ Row actions: Edit (modal), Delete (danger confirm modal), Reset password
```
Same pattern for Farms, Certificates.

### 3.4 Modal/Toast Flow
```
Any destructive action (delete, revoke, logout) → Danger confirm modal
    │
    ├─ Title: "Xóa lô dưa?"
    ├─ Body: "Hành động này không thể hoàn tác. Lô DL-2024-001 sẽ bị xóa vĩnh viễn."
    ├─ Actions: [Hủy (ghost)] [Xóa (danger)]
    └─ On confirm → API call → Toast success/error → List refresh
```

## 4. Component Requirements (Per Screen)

### 4.1 Shared Shell Components
- `TopHeader.vue` — Navy, brand, search (desktop), noti, user chip, hamburger
- `AppSidebar.vue` — Nav groups, active state, mobile drawer, footer
- `BreadcrumbsBar.vue` — Trail from route meta, home icon, current bold
- `MainContent.vue` — Max-width 1440px, responsive padding, scroll container

### 4.2 Batch List
- `BatchTable.vue` — `.data-table`, sticky header, hover/selected states
- `BatchFilters.vue` — Toolbar: search, status chip group, date range, sort select
- `BatchPagination.vue` — Server pagination, page size select, total count
- `ShoulderPane.vue` — ≥1440px only, status index, collapsible

### 4.3 Batch Detail
- `StageRail.vue` — Vertical timeline, labels 12px, active accent bar
- `LogPanel.vue` — Full width <lg, 8/12 split ≥lg (FIX: was 8/4)
- `InfoPanel.vue` — Card grid, cert badges, QR actions

### 4.4 Events Review
- `EventTable.vue` — `.data-table`, `is-active` row highlight (3px teal inset)
- `EventFilters.vue` — Type chips, date range, status select
- `EventDetailPane.vue` — Slide-over (desktop) / Modal (mobile)

### 4.5 Admin Tables (Users/Farms/Certificates) — NEW PATTERN
- `AdminTable.vue` — Generic: columns config, server sort/filter/pagination
- `AdminToolbar.vue` — Search input + filter chips + sort select + page size
- `AdminRowActions.vue` — Edit modal, Delete danger modal, custom actions
- `AdminFilters.vue` — Multi-select chips (role, status), date range, clear all

### 4.6 Feedback System
- `Modal.vue` — Portal-mounted, focus trap, ESC close, backdrop click close
- `ToastContainer.vue` — Portal, stack bottom-right, auto-dismiss 4s, action button support
- `ConfirmModal.vue` — Pre-configured danger confirm (title, message, confirm variant=danger)

## 5. Responsive Behavior

| Component | Mobile (<768) | Tablet (768-1199) | Desktop (≥1200) |
|---|---|---|---|
| Sidebar | Off-canvas drawer | Off-canvas drawer | Fixed 260px |
| Header | Hamburger + brand | Search + user chip | Full: search, role, lang |
| Breadcrumbs | Single line wrap | Full trail | Full trail |
| Tables | Horizontal scroll | Horizontal scroll | Full, sticky header |
| KPI Grid | 1-col | 2-col | 4-col |
| Split Views | Stacked (log top) | Stacked | Side-by-side (65/35) |
| Modal | Full-screen sheet | Centered 90vw | Centered 640px max |
| Toast | Full-width bottom | 360px right | 360px right |

## 6. Accessibility Checklist (Per Screen)

- [ ] Skip link to main content
- [ ] Focus order logical (header → sidebar → breadcrumbs → main)
- [ ] Focus visible on all interactive (2px cyan outline)
- [ ] ARIA roles: banner, navigation, main, dialog, alert, status
- [ ] Modal: focus trap, restore focus on close, ESC close
- [ ] Toast: aria-live=polite, aria-atomic=true
- [ ] Color + text for all status (never color-only)
- [ ] Touch targets ≥ 44×44px
- [ ] Reduced motion respected

## 7. Acceptance Criteria

### Visual
- [ ] App bg `#F8FAFC`, cards white, navy header/sidebar
- [ ] Primary actions teal `#00909E`, danger red `#DC2626`
- [ ] Focus ring cyan `#4CE0D2` 2px offset 2px
- [ ] Active nav: teal bg + 3px inset left border
- [ ] `is-active` table row: 3px teal inset left
- [ ] No magic colors, no magic numbers in CSS

### Functional
- [ ] Admin tables: pagination + sort + filter all server-driven
- [ ] Batch Detail log/info columns equal width at ≥lg
- [ ] Breadcrumbs clickable, reflect route hierarchy
- [ ] Modal focus trap works, ESC closes, backdrop click closes
- [ ] Toast appears on all CRUD actions, auto-dismiss

### Technical
- [ ] `npx vue-tsc --noEmit` PASS
- [ ] `npm run build` PASS
- [ ] No console errors in dev
- [ ] Design tokens in `src/styles/index.css` match DESIGN.md
- [ ] No regression in print CSS (50×30mm)

## 8. Out of Scope

- Blockchain transaction UI
- QR code generation/printing logic
- Backend pagination/sort/filter API (assumed existing)
- Dark mode
- Internationalization beyond vi/en (current)