# EcoFarm Frontend Conventions

Reference sheet for contributing to the frontend. Keep it short; prefer existing patterns over new ones.

## Tech Stack

- Vue 3 + TypeScript (`<script setup>`, Composition API)
- Vue Router
- Pinia (client state) + @tanstack/vue-query (server state)
- Axios
- Bootstrap 5 + bootstrap-vue-next
- Vite
- `vue-tsc` for type-checking

## Project Structure

```
src/
├── api/           # Backend integration
│   ├── clients/   # Axios instances + interceptors
│   ├── services/  # API call functions
│   ├── types/     # Request/response types
│   └── constants.ts
├── assets/        # Static assets
├── components/    # Reusable components
├── composables/   # Shared logic, vue-query hooks
├── layouts/       # DefaultLayout, FarmerLayout, LogLayout, PublicLayout
├── plugins/       # vue-query config, etc.
├── router/        # Route definitions + navigation guard
├── stores/        # Pinia stores (client state)
├── styles/        # index.css (reset + Bootstrap bridge), tokens.css, one <domain>.css per view domain
├── utils/         # Framework-free helpers (authError, qrcode, session)
└── views/         # Page components (route targets)

One store per file, one concern per store. One plural-noun directory per domain under `views/` (no `batch/` + `batches/`). Component directories use lowercase only (no case-only siblings such as `layout/` and `Layout/`).
```

## State Management

| State | Tool | Examples |
|---|---|---|
| Client / UI | Pinia | current user, theme, sidebar, preferences, filters, selections, drafts, wizard steps |
| Server / API | Vue Query | fetched data, caching, loading, errors, mutations |

**Stores first.** Any state shared by two or more components, surviving navigation, or read by a sibling view belongs in a Pinia store — not in `ref()` props, `provide/inject`, or event buses.

- One store per file, one concern per store (`stores/batch.ts`, `stores/user.ts`).
- Setup-style stores only; expose state as `ref`/`computed` and actions as functions.
- Views stay thin: read and write state through stores, not local copies.
- Vue Query owns the server cache. A store may hold server data only when it must outlive a view or be edited across routes (drafts, multi-step forms); otherwise fetch through composables.
- Never cache UI state in Vue Query.

## API Layer

Flow: **constants → types → services → composables → components**

1. `api/constants.ts` — base paths (`API_V1 = '/api/v1'`).
2. `api/types/` — request/response interfaces (`ApiResponse<T>`, `LoginRequest`).
3. `api/services/` — thin functions using the shared axios client; build paths as `${API_V1}/<resource>`. Every `api/services/{module}.service.ts` has a matching `api/types/{module}.ts` and vice versa, unless the module is type-only (`admin`, `common`, `qr` — no service).
4. `composables/` — `useQuery` / `useMutation` wrappers; side effects (store updates, navigation) go in callbacks.
5. Components — call composables, render loading/error/data.

```ts
export const authService = {
  login: (data: LoginRequest) =>
    axios.post<ApiResponse<void>>(`${API_V1}/auth/login`, data),
}
```

Responses follow the backend contract: `{ isSuccess, message, data, timestamp }`. Base URL `/api/v1`, proxied by Vite in dev.

## Auth Flow

- **Cookies only.** Auth is `withCredentials: true`; no tokens in `localStorage` or app memory.
- **Enforcement lives in the axios interceptor**, not in routing. On `401` (except the login request) it redirects to `/login?redirect=<currentPath>`.
- **Router guard enforces access.** A global `router.beforeEach` reads `meta.requiresAuth`, `meta.guestOnly`, `meta.roles`, `meta.adminArea` and `meta.farmerArea`, resolving the user from the store or `/auths/profile` (via `session.ts`). New routes declare these flags in `meta`; do not hand-roll per-component checks.
- The axios interceptor still redirects on `401` to `/login?redirect=<currentPath>` (except auth URLs) as the session-expiry fallback.
- `router.afterEach` sets `document.title` from `meta.title`.
- Login flow: `authService.login` → `getProfile` → store user in Pinia → redirect to `?redirect` or `/dashboard`.
- Logout: call service, clear user store, clear query cache, go to `/login`.

## Styling

- **Bootstrap first**: utilities (`d-flex`, `p-4`, `gap-3`) and bootstrap-vue-next components (`BContainer`, `BCard`, `BButton`) before hand-written CSS.
- **Flat file layout** — all stylesheets live directly under `src/styles/`, no subfolders:
  - `index.css` — reset, base element styles, Bootstrap bridge, and small global primitives.
  - `tokens.css` — design tokens only (`:root` custom properties).
  - `<domain>.css` — one stylesheet per view domain, named after its `views/<domain>/` folder: `batches.css`, `trace.css`, `qc.css`, `auth.css`, `dashboard.css`, `events.css`, `admin.css`, `catalog.css`, `shipments.css`, `farmer.css`.
- **Domain ownership**: a domain stylesheet styles only that domain's views and is imported by those views (`import '@/styles/batches.css'`), so it loads with the domain's route chunk. Never import domain styles globally in `main.ts`.
- **Design tokens**: CSS vars only, `--ef-*` (app) and `--bs-*` (Bootstrap). No hard-coded colors/spacing.
- **Component CSS**: `<style scoped>` for one-off component internals; move anything shared across a domain's views into that domain's file.
- **Dark mode**: automatic via `prefers-color-scheme`; use tokens, never fixed palette values.

## Naming Conventions

| Kind | Convention | Example |
|---|---|---|
| Components / views (files) | PascalCase | `LoginView.vue`, `BrandHeader.vue` |
| Utilities / services (files) | kebab-case | `auth.service.ts` |
| Components | PascalCase | `LoginForm` |
| Functions / composables | camelCase, `use*` prefix | `useLoginMutation`, `setUser` |
| Composable files | `useCamelCase.ts` | `useBatchActivation.ts`, `useCertificates.ts` |
| Types / interfaces | PascalCase | `LoginRequest`, `ApiResponse` |
| Constants | UPPER_SNAKE_CASE | `API_V1`, `MAX_PAGE_SIZE` |
| CSS variables | kebab-case | `--ef-primary`, `--bs-primary-rgb` |

## Code Style

- Always `<script setup lang="ts">`.
- Composition API only.
- Pinia: setup-style stores; one store per file, one concern per store.
- TypeScript strict; no `any` — use generics (`ApiResponse<T>`) or precise types.
- `import type` for type-only imports.
- Import alias `@/` → `src/`.
- Named exports for composables/utilities; no default exports.
- Destructure composables in `<script setup>`.
- Keep code self-documenting; minimal comments.
- Bootstrap-first: utilities and components before custom CSS.

## Router

- Four layouts in `src/layouts/`: `PublicLayout` (guest pages, centered card), `DefaultLayout` (authenticated, sidebar + content), `FarmerLayout` (`/farmer` area), `LogLayout` (`/batches/:id/log` full-page log entry).
- Views are route targets in `src/views/`, lazy-loaded: `component: () => import('@/views/X.vue')`.
- Access is enforced by the global guard described in Auth Flow.

## Vue Query Defaults

Configured in `src/plugins/vue-query.ts`:
- `staleTime`: 5 min
- `gcTime`: 10 min
- `retry`: 1 (queries), 0 (mutations)
- `refetchOnWindowFocus`: false

## Scripts

```bash
npm run dev        # Dev server
npm run build      # Type-check + build
npm run type-check # vue-tsc
npm run preview    # Preview build
```

## Key Principles

1. Concise: no speculative abstractions.
2. Typed: TypeScript everywhere.
3. Layered: types → services → composables → components.
4. Separated: server state (Vue Query) vs client state (Pinia); shared UI state lives in stores.
5. Bootstrap-first: utilities and components before custom CSS.
