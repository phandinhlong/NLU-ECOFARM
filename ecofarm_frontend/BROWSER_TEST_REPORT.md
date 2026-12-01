# BROWSER TEST REPORT

**Project:** NLU-ECOFARM – Melon Trace frontend
**Runner:** Playwright 1.65.1
**Command:** `npx playwright test --reporter=list,html`
**Result:** **297 / 297 passed · 0 failed · 0 skipped** (19.0 minutes)
**HTML report:** `playwright-report/index.html` (open with `npx playwright show-report`)

---

## 1. Environment

| Component | Value |
|---|---|
| App under test | Vite 8 dev server `http://localhost:5173` |
| Backend | WildFly 40, real `ecofarm_backend-1.0-SNAPSHOT.war`, `http://localhost:8082/ecofarm_backend-1.0-SNAPSHOT` |
| Database | PostgreSQL 16 (`ecofarm_db`, seeded accounts) |
| Blockchain | Besu QBFT private network, 4 validators (node-1..4), RPC `:8545` |
| Desktop project | Chromium 1255, 1440 × 900 |
| Tablet project | Chromium 1255, 768 × 1024 |
| Mobile project | WebKit 2388 (iPhone 12 emulation), 390 × 844 |

Browsers were installed with `npx playwright install webkit` (Chromium was already present). WebKit is required because the `mobile` project uses `devices['iPhone 12']`.

---

## 2. Results per spec file

Each file runs in all three projects (desktop, tablet, mobile).

| Spec | Tests / project | Total | Passed |
|---|---:|---:|---:|
| `activation.spec.ts` | 3 | 9 | 9 |
| `auth-forms.spec.ts` | 19 | 57 | 57 |
| `auth.spec.ts` | 4 | 12 | 12 |
| `batch-crud.spec.ts` | 4 | 12 | 12 |
| `batches.spec.ts` | 4 | 12 | 12 |
| `blockchain-activation.spec.ts` | 9 | 27 | 27 |
| `catalog-crud.spec.ts` | 7 | 21 | 21 |
| `catalog.spec.ts` | 4 | 12 | 12 |
| `dashboard.spec.ts` | 2 | 6 | 6 |
| `demo.spec.ts` | 1 | 3 | 3 |
| `event-review-crud.spec.ts` | 5 | 15 | 15 |
| `events.spec.ts` | 3 | 9 | 9 |
| `navigation.spec.ts` | 1 | 3 | 3 |
| `qc-crud.spec.ts` | 6 | 18 | 18 |
| `qc.spec.ts` | 3 | 9 | 9 |
| `responsive.spec.ts` | 2 | 6 | 6 |
| `responsive-visual.spec.ts` | 8 | 24 | 24 |
| `trace-extra.spec.ts` | 6 | 18 | 18 |
| `trace.spec.ts` | 3 | 9 | 9 |
| `ui-states.spec.ts` | 5 | 15 | 15 |
| **Total** | **99** | **297** | **297** |

Per project: desktop 99/99, tablet 99/99, mobile 99/99.

---

## 3. Coverage highlights

- **Auth:** login, wrong password, logout, guest redirect with `?redirect=`, authenticated `/login` → role home, farmer/admin area segregation, register/forgot/reset validation.
- **CRUD:** greenhouses, varieties, certificates, batches, workers, tasks, cultivation events — create → edit → delete with cleanup.
- **Workflow:** QC 5 samples → ĐẠT/CHƯA ĐẠT, QC pass, harvest, activation 3 steps, VietGAP/history/Merkle modals, QR PDF/ZPL export.
- **Event review:** approve, reject with mandatory reason, amend with note, reassign approver, filters.
- **Blockchain:** anchor-status, proof-bundle, outbox processing, public trace + Ed25519 verify.
- **Responsive:** 9 admin routes × 3 viewports, public + farmer routes, drawer open/close, zero horizontal overflow.
- **UI states:** focus/Tab, hover, empty search, trace error + retry, no `undefined`/`[object Object]` text.

---

## 4. Flakiness removed during this delivery

| Symptom | Root cause | Fix |
|---|---|---|
| Mobile tests failed in ~2 ms | `mobile` project uses iPhone 12 → WebKit, which was not installed | `npx playwright install webkit` |
| Sidebar navigation timed out on tablet/mobile | Sidebar is off-canvas below 992 px; clicking during the 200 ms slide landed on the backdrop and closed it | `openMobileNav` / `clickNav` helpers wait for `.ef-sidebar.is-open` + transition |
| `/login` did not redirect a logged-in user | Router resolved the profile only for `requiresAuth` routes | Always `resolveUser(false)`; no request for guests thanks to the session hint |
| Demo failed with `500 POST /auths/refresh-token` | In-flight 401 after logout triggered a refresh with no cookie | Interceptor skips refresh when `hasSessionHint()` is false |
| CRUD modal stayed open on WebKit | First field filled while the modal fade was still running; value lost | `settleModal()` waits for CSS animations before typing |
| Batch log toast assertion failed | Toast auto-hides before the assertion on slow WebKit | Assert the new timeline entry instead of the transient toast |
| Responsive test hit the 90 s timeout on mobile | 9 routes × 3 viewports + drawer on WebKit | `test.setTimeout(180_000)` |
| Reject event failed: "nonce too distant" | Only 1 of 4 Besu validators was running, so anchors stayed pending and the pool dropped transactions | Started `besu-node-2/3/4`; blocks now finalise |

No test is skipped: the two formerly conditional tests (`events.spec` detail selection, activation confirm modal) now seed their own eligible data.

---

## 5. Screenshots

Full-page captures at all three viewports are in `artifacts/screenshots/`. Key examples:

| Screen | Mobile | Desktop |
|---|---|---|
| Dashboard | `artifacts/screenshots/dashboard/mobile-default.png` | `artifacts/screenshots/dashboard/desktop-default.png` |
| Batch list | `artifacts/screenshots/batches/mobile-default.png` | `artifacts/screenshots/batches/desktop-default.png` |
| Batch activation | `artifacts/screenshots/batch-activation/mobile-default.png` | `artifacts/screenshots/batch-activation/desktop-default.png` |
| QC & harvest | `artifacts/screenshots/qc-harvest/mobile-default.png` | `artifacts/screenshots/qc-harvest/desktop-default.png` |
| Public trace | `artifacts/screenshots/trace/mobile-default.png` | `artifacts/screenshots/trace/desktop-default.png` |

UI-state captures: `artifacts/screenshots/ui-states/batches-empty-search.png`, `greenhouses-empty-search.png`, `trace-error.png`.

---

## 6. Production preview smoke

`npm run preview` (Vite preview on `:4173`, `/api` proxied to WildFly) was exercised with Chromium:

- `/login` → login as admin → `/dashboard`
- visited `/dashboard`, `/batches`, `/greenhouses`, `/varieties`, `/certificates`, `/batch-activation`, `/events/review`, `/qc-harvest`, `/trace` — all stayed on the expected URL
- logout → `/login`
- guest `/batches` → `/login?redirect=/batches`
- console errors: **0**, page errors: **0**

---

## 7. Reproduction

```bash
npm ci
npx playwright install webkit
npm run dev                 # :5173
npx playwright test         # 297 tests
npx playwright show-report
```
