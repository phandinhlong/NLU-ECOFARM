# Build Handoff: EcoFarm UI Overhaul

> **For Engineering Agent(s)** — Implement per DESIGN.md + FEATURE_SPEC.md. Do not deviate without BA sign-off.

## 1. Implementation Sequence (Phased)

### Phase 0: Token Sync (Foundation)
**Files**: `src/styles/index.css`
- [ ] Update CSS variables to match DESIGN.md §2–§4 token table
- [ ] Change base font-size: `html { font-size: 14px }` (was 17px/1.0625rem)
- [ ] Recalculate all `--fs-*` rem values per DESIGN.md §3 type scale
- [ ] Add new tokens: navy, teal, accent-cyan, semantic colors, radii, shadows, layout dims, z-index, transitions
- [ ] Map old tokens → new (see DESIGN.md §8 mapping table)
- [ ] Verify: `npx vue-tsc --noEmit` PASS, `npm run build` PASS

### Phase 1: App Shell (Layout)
**Files**:
- `src/layouts/DefaultLayout.vue` → **rewrite** as shell host
- `src/components/layout/TopHeader.vue` — new
- `src/components/layout/AppSidebar.vue` — new
- `src/components/layout/BreadcrumbsBar.vue` — new (extends existing)
- `src/components/layout/MainContent.vue` — new wrapper
- `src/router/router.ts` — ensure `breadcrumb: string[]` in RouteMeta

**Requirements**:
- Navy header 64px sticky, brand mark + subtitle (accent cyan)
- Sidebar: desktop fixed 260px, mobile off-canvas drawer (backdrop blur)
- Nav items: icon + label, active = teal bg + 3px inset left border
- Breadcrumbs: trail from route meta, clickable parents, current bold
- Main content: max-width 1440px centered, responsive padding, only this scrolls at desktop
- Z-index layers per DESIGN.md §4
- Auth mode: `.is-auth-mode` hides shell (login page)

### Phase 2: Feedback System (Modal/Toast)
**Files**:
- `src/components/common/Modal.vue` — new, portal-mounted
- `src/components/common/ToastContainer.vue` — new, portal
- `src/components/common/ConfirmModal.vue` — new, pre-configured danger
- `src/composables/useToast.ts` — new, `toast.success/error/warning/info(message, options?)`
- `src/composables/useModal.ts` — new, `modal.open(component, props?)`

**Requirements**:
- Modal: backdrop navy rgba(15,23,42,0.6) + blur 3px, focus trap, ESC close, restore focus
- Toast: bottom-right stack, 360px max, left border 4px accent color, auto-dismiss 4s
- ConfirmModal: title, message, cancel (ghost), confirm (danger), returns Promise<boolean>

### Phase 3: Core Components (Button, Card, Form, Table, Badge, Pagination)
**Files** (update existing or create):
- `src/components/common/EfButton.vue` — variants per DESIGN.md §5.2
- `src/components/common/EfCard.vue` — `.card` + `.kpi-card`
- `src/components/common/EfInput.vue`, `EfSelect.vue`, `EfTextarea.vue` — focus ring teal + 3px rgba ring
- `src/components/common/EfTable.vue` — `.data-table` wrapper, sticky header, hover/selected
- `src/components/common/EfBadge.vue` — 7 variants per DESIGN.md §5.8
- `src/components/common/EfTabs.vue`, `EfChip.vue` — tabs/chip groups
- `src/components/common/EfPagination.vue` — server-driven, page size select
- `src/components/common/EfSwitch.vue` — `.switch-btn`
- `src/components/common/EfStatePanel.vue` — empty/loading/error/skeleton
- `src/components/common/EfAlertBanner.vue` — error/warning/info

### Phase 4: Screen Implementations

#### 4.1 Dashboard (`src/views/DashboardView.vue`)
- KPI grid: 4-col desktop, 2-col tablet, 1-col mobile (`.kpi-grid`)
- Expiring certs panel: card + badge risk (warning)
- Recent batches: table (4-col) + "Xem tất cả" link
- Stage rail accent on active stage

#### 4.2 Batch List (`src/views/batches/BatchListView.vue`)
- Toolbar: search input, status chip group, date range, sort select
- Table: 7-col desktop, 4-col tablet, card mobile (`.ef-mcard` pattern)
- Pagination: server, page size 10/25/50
- Shoulder pane: ≥1440px only, status index, collapsible
- URL query params sync for filters/pagination/sort

#### 4.3 Batch Detail (`src/views/batches/BatchDetailView.vue`)
- **FIX**: Log panel `col-12` (full width <lg), Info panel `col-12` (stacked <lg)
- ≥lg: Log `col-12 col-lg-8`, Info `col-12 col-lg-4` (equal visual width)
- Stage rail: vertical, labels 12px, active = teal accent bar
- Cert badges: plate colors, QR actions

#### 4.4 Events Review (`src/views/events/EventReviewView.vue`)
- Toolbar: type chips, date range, status select
- Table: `is-active` row → 3px teal inset left border
- Detail: slide-over pane (desktop) / modal (mobile)
- Pagination + sort + filter server-driven

#### 4.5 Admin Screens (NEW) — `src/views/admin/`
**Shared**: `src/views/admin/AdminTableView.vue` (generic), `AdminToolbar.vue`, `AdminFilters.vue`, `AdminRowActions.vue`

| Screen | Route | Columns | Filters | Actions |
|---|---|---|---|---|
| Users | `/admin/users` | Avatar, Name, Email, Role, Status, Last login | Search, Role (multi), Status (multi), Date range | Edit (modal), Delete (confirm), Reset pwd |
| Farms | `/admin/farms` | Name, Owner, Province, Status, Cert count | Search, Province, Status, Date range | Edit, Delete, View certs |
| Certificates | `/admin/certificates` | Code, Farm, Type, Issue/Expiry, Status | Search, Type, Status (risk), Expiry range | View, Revoke (confirm), Reissue |

- All: server pagination, 3-state column sort (asc/desc/none), multi-filter combine
- Row actions: Edit → modal form, Delete → ConfirmModal danger, custom per screen

### Phase 5: Polish & Verification
- [ ] Global focus-visible cyan ring on all interactive
- [ ] Reduced motion media query in `index.css`
- [ ] Skip link in DefaultLayout
- [ ] ARIA roles on shell components
- [ ] Print CSS regression test (50×30mm)
- [ ] Visual regression: screenshot dashboard, batch list, batch detail, events, admin users at 3 breakpoints
- [ ] `npx vue-tsc --noEmit` PASS
- [ ] `npm run build` PASS
- [ ] Playwright e2e: login → each screen → CRUD action → toast appears

## 2. File Targets Summary

### New Files
```
src/components/layout/TopHeader.vue
src/components/layout/AppSidebar.vue
src/components/layout/BreadcrumbsBar.vue
src/components/layout/MainContent.vue
src/components/common/Modal.vue
src/components/common/ToastContainer.vue
src/components/common/ConfirmModal.vue
src/components/common/EfButton.vue
src/components/common/EfCard.vue
src/components/common/EfInput.vue
src/components/common/EfSelect.vue
src/components/common/EfTextarea.vue
src/components/common/EfTable.vue
src/components/common/EfBadge.vue
src/components/common/EfTabs.vue
src/components/common/EfChip.vue
src/components/common/EfPagination.vue
src/components/common/EfSwitch.vue
src/components/common/EfStatePanel.vue
src/components/common/EfAlertBanner.vue
src/composables/useToast.ts
src/composables/useModal.ts
src/views/admin/AdminTableView.vue
src/views/admin/AdminToolbar.vue
src/views/admin/AdminFilters.vue
src/views/admin/AdminRowActions.vue
src/views/admin/UsersView.vue
src/views/admin/FarmsView.vue
src/views/admin/CertificatesView.vue
```

### Modified Files
```
src/styles/index.css                    ← Token sync (Phase 0)
src/layouts/DefaultLayout.vue           ← Shell rewrite (Phase 1)
src/router/router.ts                    ← Breadcrumb meta
src/views/DashboardView.vue             ← KPI grid, shell integration
src/views/batches/BatchListView.vue     ← Toolbar, pagination, shoulder
src/views/batches/BatchDetailView.vue   ← Column fix, stage rail
src/views/events/EventReviewView.vue    ← is-active accent, pagination
src/components/common/PageHeader.vue    ← Breadcrumbs prop (existing)
src/components/common/StageRail.vue     ← Labels 12px, accent
```

## 3. Verification Commands

```bash
# Type check
cd /home/wanmin/1.Work/03.Project/2026/NLU-ECOFARM/ecofarm_frontend
npx vue-tsc --noEmit

# Build
npm run build

# Dev server (for visual check)
npm run dev
# → http://localhost:5175

# Playwright screenshots (3 breakpoints each screen)
npx playwright test --project=chromium --grep "visual"

# Print CSS test
# Open print preview on batch detail → verify 50×30mm layout intact
```

## 4. Quality Gates (Must Pass Before Merge)

| Gate | Command | Threshold |
|---|---|---|
| TypeScript | `npx vue-tsc --noEmit` | 0 errors |
| Build | `npm run build` | Success |
| Lint | `npm run lint` | 0 errors (if configured) |
| Unit tests | `npm run test:unit` | 100% pass |
| E2E critical path | `npx playwright test --project=chromium` | 100% pass |
| Visual regression | Manual screenshot compare | Match DESIGN.md |
| Print CSS | Browser print preview | No layout shift |

## 5. Design Token Sync Checklist (Index.css)

After Phase 0, verify these exist in `src/styles/index.css`:

```css
/* App bg */
--ground: #F8FAFC;           /* was #fff → CHANGE */
--surface: #FFFFFF;
--surface-2: #F1F5F9;
--surface-3: #E2E8F0;

/* Text */
--ink-900: #0F172A;
--ink-700: #475569;
--ink-500: #64748B;
--ink-400: #94A3B8;
--ink-300: #CBD5E1;
--ink-pencil: #64748B;

/* Brand */
--brand-800: #002B49;   /* navy */
--brand-700: #001A2C;
--brand-600: #00909E;   /* PRIMARY ACTION = teal */
--brand-500: #007A87;
--brand-300: #4CE0D2;   /* accent cyan */
--brand-100: #E6F6F8;
--brand-050: #F0FDFF;

/* Semantic */
--plate-reject-600: #DC2626;
--plate-reject-700: #B91C1C;
--plate-reject-050: #FEF2F2;
--plate-reject-border: #FECACA;

--plate-warn-600: #F59E0B;
--plate-warn-700: #D97706;
--plate-warn-050: #FFFBEB;
--plate-warn-border: #FDE68A;

--plate-approve-600: #10B981;
--plate-approve-700: #059669;
--plate-approve-050: #ECFDF5;
--plate-approve-border: #A7F3D0;

--plate-info-600: #2563EB;
--plate-info-700: #1D4ED8;
--plate-info-050: #EFF6FF;
--plate-info-border: #BFDBFE;

/* Layout */
--header-height: 64px;
--sidebar-width: 260px;
--max-content-width: 1440px;

/* Radii */
--radius-sm: 6px;
--radius-md: 8px;
--radius-lg: 12px;
--radius-xl: 16px;
--radius-full: 9999px;

/* Shadows */
--shadow-sm: 0 1px 2px 0 rgba(15,23,42,0.05);
--shadow-md: 0 4px 6px -1px rgba(15,23,42,0.08), 0 2px 4px -2px rgba(15,23,42,0.05);
--shadow-lg: 0 10px 25px -5px rgba(15,23,42,0.12), 0 8px 10px -6px rgba(15,23,42,0.08);

/* Z-index */
--z-base: 1;
--z-sticky: 20;
--z-header: 30;
--z-backdrop: 40;
--z-drawer: 50;
--z-modal: 60;
--z-toast: 70;

/* Transitions */
--transition-fast: 150ms cubic-bezier(0.4, 0, 0.2, 1);
--transition-base: 220ms cubic-bezier(0.4, 0, 0.2, 1);

/* Typography (14px base) */
--fs-2xs: 0.857rem;   /* 12px */
--fs-xs: 0.857rem;    /* 12px */
--fs-sm: 1rem;        /* 14px */
--fs-base: 1rem;      /* 14px - BODY */
--fs-md: 1.286rem;    /* 18px */
--fs-lg: 1.286rem;    /* 18px */
--fs-xl: 1.429rem;    /* 20px */
--fs-2xl: 1.714rem;   /* 24px */
```

## 6. BA Supervision Notes

- **Phase gates**: Each phase requires BA review before next phase starts.
- **Evaluator agent**: Runs in parallel from Phase 1, captures screenshots at 3 breakpoints, reports visual/code drift vs DESIGN.md.
- **Coding agent**: Implements per this handoff. Questions → BA, not evaluator.
- **Scope creep**: Any new component/screen not in FEATURE_SPEC → new spec cycle.
- **Print CSS**: Protected. Any change affecting `@media print` requires explicit BA sign-off.

## 7. Estimated Effort (Reference)

| Phase | Components | Est. Days |
|---|---|---|
| 0 Token Sync | 1 file | 0.5 |
| 1 Shell | 5 components | 1.5 |
| 2 Feedback | 3 components + 2 composables | 1 |
| 3 Core UI | 11 components | 2 |
| 4 Screens | 8 views + 4 admin shared | 3 |
| 5 Polish | Cross-cutting | 1 |
| **Total** | | **~9 days** |

> Actual velocity depends on agent parallelism. Evaluator runs continuously from Phase 1.