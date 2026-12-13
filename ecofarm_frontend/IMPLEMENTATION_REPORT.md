# IMPLEMENTATION REPORT

**Project:** NLU-ECOFARM – Melon Trace frontend
**Delivered:** Vue 3 + TypeScript SPA aligned with `SPEC.md`, verified against the real backend
**Date:** 2026-11-26

---

## 1. Result summary

| Gate | Command | Result |
|---|---|---|
| Unit tests | `npm run test` (Vitest) | 36 / 36 passed, 7 files |
| Type check | `npm run type-check` (`vue-tsc --build`) | 0 errors |
| Production build | `npm run build-only` | success, `dist/` generated |
| E2E tests | `npx playwright test` | **297 / 297 passed, 0 failed, 0 skipped** (19.0 min) |
| Screenshots | `npm run capture-screenshots` | 36 full-page PNGs under `artifacts/screenshots/`, zero horizontal overflow |
| Preview | `npm run preview` | serves `dist/` on `:4173`, login/logout/redirects verified, 0 console errors |

Architecture preserved: Vue 3 + TypeScript, Vue Router, Pinia, Vue Query, Axios, Bootstrap 5 + bootstrap-vue-next. No route was removed and no API contract was changed.

---

## 2. Changes made in this delivery

### 2.1 Vitest configuration (`vitest.config.ts`)

- Restricted collection to `tests/unit/**/*.spec.ts`. Previously Vitest also picked up `tests/e2e/**` and `tests/remote/**`, which import `@playwright/test` and failed with "Playwright Test did not expect test.describe() to be called here".
- Replaced the invalid `timeout` key with Vitest's `testTimeout`.
- Cast the Vue plugin to `any` because Vitest 3 bundles Vite 6 while the app uses Vite 8 (rolldown); the plugin types are structurally incompatible and broke `vue-tsc`.

### 2.2 Sidebar unit spec (`tests/unit/components/Sidebar.spec.ts`)

- Import corrected to the real component location: `@/components/Layout/Sidebar.vue` (the old `components/common/Sidebar.vue` was replaced by the responsive drawer implementation).
- Installed a memory router with the named routes the sidebar links to; the component calls `useRoute()` to compute the active item.
- Assertions now describe the real role matrix enforced by `router.ts`: ADMIN/ENGINEER see 8 items, PACKER only activation, QUALITY_CONTROL only QC, FARMER batches + catalog, anonymous none.

### 2.3 Router guard (`src/router/router.ts`)

The working tree had changed the guard to resolve the profile only for `requiresAuth` routes. As a result `/login` no longer redirected an already-authenticated user, failing `auth-forms.spec.ts` on all three projects.

Fix: always call `resolveUser(false)`. `resolveUser` returns `null` immediately when `hasSessionHint()` is false, so real guests still trigger no `/auths/profile` request. Authenticated users now land on `homeFor(user)`.

### 2.4 Axios interceptor (`src/api/clients/axios.ts`)

After logout, in-flight requests can still receive 401. The interceptor tried `POST /auths/refresh-token`; because the refresh cookie was already cleared, the backend threw an NPE and answered **500**, which failed the demo flow's `watch.serverErrors` assertion.

Fix: only refresh when `hasSessionHint()` is true. Otherwise the 401 is handled by the normal "redirect to login" branch. This is a frontend-only change; the backend contract is untouched.

### 2.5 Viewport-aware E2E helpers (`tests/e2e/helpers.ts`)

The sidebar becomes an off-canvas drawer below 992 px. Added:

- `openMobileNav(page)` — opens the drawer when `viewportSize().width < 992`, waits for `.ef-sidebar.is-open` and the 200 ms slide transition.
- `clickNav(page, name)` — opens the drawer then clicks the sidebar link.
- `firstBatchLink(page)` — returns the first **visible** `/batches/:id` link (table on desktop, card list on mobile).

Consumers updated:

- `navigation.spec.ts` — uses `clickNav` for every menu item.
- `demo.spec.ts` — uses `clickNav` for all sidebar steps and `firstBatchLink` instead of a table-only locator (the table is hidden below 768 px).
- `ui-states.spec.ts` — opens the drawer before hovering a nav link, closes it with `Escape`, and uses `:visible` when checking the restored batch list.
- `batches.spec.ts` — list/detail locators accept either the desktop table or the mobile card list.
- `responsive.spec.ts` — waits for the drawer close transition before taking the dashboard screenshot.

### 2.6 Screenshot capture (`scripts/capture-screenshots.ts`, `package.json`)

Added `npm run capture-screenshots` (Node 24 native TypeScript). It:

1. Logs in through the API for admin and farmer contexts.
2. Iterates mobile 390×844, tablet 768×1024, desktop 1440×900.
3. Visits `/login`, `/trace`, the eight admin routes, `/batches/:id` and `/farmer`.
4. Saves full-page PNGs to `artifacts/screenshots/<route>/<viewport>-default.png`.
5. Fails with a non-zero exit code if any page has horizontal overflow.

### 2.7 Playwright browsers

`npx playwright install webkit` was required: the `mobile` project uses `devices['iPhone 12']`, whose default browser is WebKit. Only Chromium was present, so every mobile test failed instantly with "Executable doesn't exist". Chromium 1255 and WebKit 2388 are now installed under `~/.cache/ms-playwright`.

### 2.8 WebKit modal stabilisation (`tests/e2e/helpers.ts`, `catalog-crud.spec.ts`)

On WebKit the first `fill()` into a CRUD modal occasionally landed while the modal fade transition was still running; the value was then lost and the backend rejected the empty required field. `settleModal(dialog)` waits for `element.getAnimations({ subtree: true })` to finish before typing. Applied to every create/edit modal in `catalog-crud.spec.ts`.

### 2.9 Deterministic tests (no skips)

Two tests were conditionally skipped depending on leftover database state. Both now create their own fixtures and always run:

- `events.spec.ts` seeds a greenhouse → variety → batch → farmer assignment → pending event through the API before opening the review queue.
- `blockchain-activation.spec.ts` seeds a batch, records QC, approves it if required, harvests it, then opens step 2 of the activation page and checks the confirmation modal.

### 2.10 Responsive test timeout

The 9-route × 3-viewport responsive test plus the drawer interaction exceeds the default 90 s on WebKit. Both tests in `responsive.spec.ts` now use `test.setTimeout(180_000)`.

### 2.11 Production preview proxy (`vite.config.ts`)

`npm run preview` serves the production bundle, where `VITE_BACKEND` is empty (same-origin `/api/...`). Added a preview-only proxy that mirrors the nginx rule:

```ts
preview: { proxy: { '/api': { target: 'http://localhost:8082', rewrite: p => p.replace(/^\/api/, '/ecofarm_backend-1.0-SNAPSHOT/api') } } }
```

Production behaviour is unchanged — nginx still proxies `/api` to WildFly.

### 2.12 Local blockchain availability

The Besu QBFT network needs a quorum. With only `besu-node-1` running, anchors stayed pending and the tx pool eventually dropped transactions, producing `Transaction nonce is too distant from current sender nonce` on the reject-event flow. Starting `besu-node-2/3/4` (3 peers, blocks finalising) removed the flake. This is test infrastructure only; no application code depends on it.

### 2.13 UI work retained from the responsive refactor

- `src/components/Layout/Sidebar.vue`: role-filtered navigation, brand header, public-trace shortcut, mobile drawer + backdrop.
- `src/layouts/DefaultLayout.vue`: hamburger button (`aria-label="Mở menu điều hướng"`), `Escape` handler, user chip, logout.
- `src/components/auth/LoginForm.vue`: password rule relaxed to "at least 8 characters" (the backend accepts seeded passwords such as `admin123`), error text comes from the API instead of the generic "Lỗi hệ thống".
- `src/views/batch/BatchActivationView.vue`: responsive 3-step layout, VietGAP/history/Merkle modals, QR preview and PDF/ZPL export.
- `src/styles/index.css`: design tokens, `overflow-x: hidden`, wrapping rules, focus-visible outline, dark-mode-safe surfaces.
- `src/views/catalog/*`, `BatchListView`, `DashboardView`: responsive tables/cards and empty/error states.
- `src/utils/session.ts`: `hasSessionHint` / `markSession` / `clearSessionHint` so the router avoids a 401 profile call for first-time guests.

---

## 3. Files touched in this session

```
vitest.config.ts
vite.config.ts                         (preview /api proxy)
src/router/router.ts
src/api/clients/axios.ts
tests/unit/components/Sidebar.spec.ts
tests/e2e/helpers.ts
tests/e2e/navigation.spec.ts
tests/e2e/demo.spec.ts
tests/e2e/ui-states.spec.ts
tests/e2e/batches.spec.ts
tests/e2e/batch-crud.spec.ts
tests/e2e/catalog-crud.spec.ts
tests/e2e/events.spec.ts
tests/e2e/blockchain-activation.spec.ts
tests/e2e/responsive.spec.ts
scripts/capture-screenshots.ts        (new)
package.json                          (capture-screenshots script)
```

No component markup, route definition or API service path was removed.

---

## 4. How to reproduce

```bash
# Backend (already running in this environment on :8082)
# Real WAR on WildFly 40, PostgreSQL 16, Besu :8545

npm ci
npm run test            # 36 unit tests
npm run type-check      # 0 errors
npm run build-only      # dist/
npm run dev             # :5173
npx playwright test     # 297 E2E tests
npm run capture-screenshots
npm run preview         # :4173
```

---

## 5. Remaining issues

- None blocking the delivery. The only known functional limitation is the pre-existing reset-password screen, which validates locally and does not forward the reset token to `POST /auths/change-password`; that flow is outside the requested scope and was left untouched.
- The test database accumulates rows created by CRUD specs (codes are timestamp-unique). This does not affect correctness but explains the large counts on the dashboard screenshots.
