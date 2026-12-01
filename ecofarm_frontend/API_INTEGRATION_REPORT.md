# API INTEGRATION REPORT

**Project:** NLU-ECOFARM – Melon Trace frontend
**Backend base URL:** `VITE_BACKEND` in `.env` → `http://localhost:8082/ecofarm_backend-1.0-SNAPSHOT`
**Frontend client:** Axios instance in `src/api/clients/axios.ts` (interceptors + refresh flow)
**Verified against:** WildFly 40 running the real `ecofarm_backend-1.0-SNAPSHOT.war`, PostgreSQL 16, Besu private chain on `:8545`

No mock API is used for the delivery run. `mock_backend/` is a leftover local scaffold and is **not** started by any npm script or test; every Playwright test talks to the real backend.

---

## 1. Response envelope and error handling

All endpoints return:

```json
{
  "isSuccess": true,
  "data": {},
  "message": null,
  "errors": [],
  "details": {}
}
```

The client interceptor (`src/api/clients/axios.ts`):

| Case | Behaviour |
|---|---|
| `isSuccess === false` with HTTP 200 | Rejects with the extracted `message` / `errors[]` / `details{}` text (never `[object Object]`). |
| HTTP 401 on a non-auth URL and a session hint exists | Calls `POST /auths/refresh-token` once (single-flight `refreshPromise`), then retries the original request once. |
| HTTP 401 after logout (no session hint) | Skips the refresh call, clears the hint and redirects to `/login?redirect=...`. This prevents the backend `500` that occurs when `refresh-token` is called without the refresh cookie. |
| HTTP 400 / 404 / 409 | Error message is surfaced inline (banner / modal alert); no stack trace is shown. |
| HTTP 5xx | Surfaced as a readable error; Playwright fails the test if a 5xx occurs during a flow (`watchPage`). |
| Network error / timeout | Rejected with the Axios message; pages render a retry action. |

**Business error example:** `POST /batches/{id}/activate` returns **409** when the batch is not eligible (missing QC pass, no Merkle snapshot, missing QR key, …). The UI keeps the confirmation modal open and prints the backend `message` plus every item in `errors[]`.

---

## 2. Endpoints used by the frontend

### Authentication (`src/api/services/auth.service.ts`)

| Method | Path | Request | Response |
|---|---|---|---|
| POST | `/api/v1/auths/login` | `{ email, password }` | `{ isSuccess, data }` + HttpOnly session cookies |
| GET | `/api/v1/auths/profile` | – | `{ isSuccess, data: User }` (`role: string[]`) |
| POST | `/api/v1/auths/refresh-token` | – (cookie) | `{ isSuccess }`, rotates cookies |
| POST | `/api/v1/auths/logout` | – | `{ isSuccess }`, clears cookies |
| POST | `/api/v1/auths/sign-up` | `{ email, password, fullName, … }` | `{ isSuccess }` |
| POST | `/api/v1/auths/forgot-password` | `{ email }` | `{ isSuccess }` |
| POST | `/api/v1/auths/change-password` | `{ password, confirmPassword }` | `{ isSuccess, data: boolean }` — the reset link sets the `access_token` cookie, then the screen calls this endpoint |

### Catalog (`src/api/services/catalog.service.ts`)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/v1/greenhouses` | `keyword, status, lastIndex, limit` | `{ data: { content, lastIndex, hasMore } }` |
| GET | `/api/v1/greenhouses/statistics` | filters | `{ data: number }` |
| POST | `/api/v1/greenhouses` | `{ code, name, gpsLat, gpsLng, areaM2, status }` | `{ data: Greenhouse }` |
| PUT | `/api/v1/greenhouses/{id}` | same + `version`, `active` | `{ data: Greenhouse }` |
| DELETE | `/api/v1/greenhouses/{id}` | – | `{ data: boolean }` |
| GET | `/api/v1/varieties` | `keyword, lastIndex, limit` | cursor page of `Variety` |
| GET | `/api/v1/varieties/statistics` | filters | `{ data: number }` |
| POST/PUT/DELETE | `/api/v1/varieties[/{id}]` | `{ code, name, daysPollinationToHarvest, minBrix, minIsolationDays }` | `{ data: Variety }` |
| GET | `/api/v1/certificates` | `keyword, expiringInDays, lastIndex, limit` | cursor page of `Certificate` |
| GET | `/api/v1/certificates/statistics` | filters | `{ data: number }` |
| POST/PUT | `/api/v1/certificates[/{id}]` | `{ certNo, certType, issuedDate, expiresDate, greenhouseId }` | `{ data: Certificate }` |

### Batches, packaging and blockchain (`src/api/services/batch.service.ts`)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/v1/batches` | `keyword, status, greenhouseId, varietyId, page, size` | `{ data: { content, totalElements, totalPages } }` |
| GET | `/api/v1/batches/{id}` | – | `{ data: BatchDetail }` |
| POST | `/api/v1/batches` | `{ greenhouseId, varietyId, sowDate }` | `{ data: BatchDetail }` |
| PATCH | `/api/v1/batches/{id}` | partial batch fields | `{ data: BatchDetail }` |
| DELETE | `/api/v1/batches/{id}` | – | `{ data: boolean }` (409 when events/QC exist) |
| POST/DELETE | `/api/v1/batches/{id}/workers` | `{ userIds: number[] }` | `{ data: boolean }` |
| GET | `/api/v1/batches/workers`, `/api/v1/batches/{id}/workers` | `lastIndex` | cursor page of `WorkerSummary` |
| POST | `/api/v1/batches/{id}/activate` | `{ scale, polygonAnchor? }` | `{ data: ActivateResponse }` — **409** when not eligible |
| GET | `/api/v1/batches/{id}/qr` | `format=pdf\|zpl`, `serials` | binary blob (`responseType: 'blob'`) |
| GET | `/api/v1/batches/{id}/qr/label` | `serial` | `{ data: QrLabelPreview }` |
| GET | `/api/v1/batches/{id}/qr/codes` | – | `{ data: QrLabelPreview[] }` (all labels; generated + signed on demand) |
| POST | `/api/v1/batches/{id}/qr/extra` | `{ extraCount, reason }` | `{ data: ExtraQrResponse }` |
| GET | `/api/v1/batches/{id}/qr/export-history` | – | `{ data: QrExportHistory[] }` (QR_GENERATED / QR_REPRINT audit rows) |
| GET | `/api/v1/batches/exported` | `batchCode, lastIndex` | cursor page of `ExportedBatch` (QR counts, reprints, anchor status) |
| GET | `/api/v1/block-chain/batches/{id}/anchor-status` | – | `AnchorStatus` |
| GET | `/api/v1/block-chain/batches/{id}/proof-bundle` | – | `ProofBundle` (Merkle proof) |
| GET | `/api/v1/block-chain/public/trace/{code}` | – (public) | `PublicTrace` |
| POST | `/api/v1/block-chain/public/trace/{code}/verify` | – (public) | `VerifyResult` (Ed25519 signature) |

### Cultivation events (`src/api/services/event.service.ts`)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/v1/batches/{id}/events` | `lastIndex, limit` | cursor page of `CultivationEvent` |
| POST | `/api/v1/batches/{id}/events` | `{ clientEventId, eventType, schemaVersion, occurredAt, data }` | `{ data: CultivationEvent }` |
| GET | `/api/v1/events` | `status, greenhouseId, lastIndex, limit` | review queue |
| GET | `/api/v1/events/review-count` | filters | `{ data: number }` |
| GET | `/api/v1/events/{id}` | – | `{ data: CultivationEvent }` |
| POST | `/api/v1/events/{id}/approve` | – | `{ data: CultivationEvent }` |
| POST | `/api/v1/events/{id}/reject` | `{ reason }` | `{ data: CultivationEvent }` |
| POST | `/api/v1/events/{id}/reassign-approver` | `{ approverId }` | `{ data: CultivationEvent }` |
| POST | `/api/v1/events/{id}/amend` | `{ reason, occurredAt, data }` | `{ data: CultivationEvent }` |

### QC and harvest (`src/api/services/qc.service.ts`)

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/v1/batches/{id}/qc` | – | `{ data: QcResponse }` |
| POST | `/api/v1/batches/{id}/qc` | `{ samples[], decision, notes }` | `{ data: QcResponse }` |
| POST | `/api/v1/batches/{id}/qc/review` | `{ decision, notes }` | `{ data: QcResponse }` |
| POST | `/api/v1/batches/{id}/harvest` | `{ harvestDate, quantityKg, … }` | `{ data: HarvestResponse }` |

### Shipments (`src/api/services/shipment.service.ts`)

Lifecycle: `PENDING → SHIPPED → DELIVERED`, with `PENDING|SHIPPED → CANCELLED`. A shipment can only be created for a batch in `ACTIVE` or `SHIPPED`.

| Method | Path | Request | Response |
|---|---|---|---|
| GET | `/api/v1/shipments` | `batchId, status, lastIndex` | `{ data: { content, lastIndex, hasMore } }` |
| GET | `/api/v1/shipments/{id}` | – | `{ data: Shipment }` |
| GET | `/api/v1/shipments/batch/{batchId}` | – | `{ data: Shipment[] }` |
| POST | `/api/v1/shipments` | `{ batchId, destination, vehiclePlate, note? }` | **201** `{ data: Shipment }` |
| PATCH | `/api/v1/shipments/{id}` | `{ destination, vehiclePlate, note?, version }` | `{ data: Shipment }` (PENDING only) |
| POST | `/api/v1/shipments/{id}/dispatch` | – | `{ data: Shipment }` (PENDING → SHIPPED) |
| POST | `/api/v1/shipments/{id}/receive` | – | `{ data: Shipment }` (SHIPPED → DELIVERED) |
| POST | `/api/v1/shipments/{id}/cancel` | – | `{ data: Shipment }` (ADMIN/ENGINEER only) |

UI: `/shipments` (list, filters, create/edit modal, transition actions) and the "Phiếu xuất kho" panel inside the batch detail page.

### Tasks, attachments, users

| Method | Path | Request |
|---|---|---|
| GET/POST | `/api/v1/batches/{id}/tasks` | cursor list / `{ title, assigneeId, dueDate }` |
| POST | `/api/v1/tasks/{id}/complete` | `{ note }` |
| POST | `/api/v1/tasks/{id}/cancel` | `{ reason }` |
| POST | `/api/v1/event-attachments` | `multipart/form-data` (`file`, `eventId`) |
| GET | `/api/v1/users` | `lastIndex, limit` (worker picker) |

---

## 3. Error cases exercised by the automated suite

- **401** — guest hitting `/batches` is redirected to `/login?redirect=/batches`; expired session triggers one refresh then redirect.
- **409** — batch activation before QC / Merkle snapshot keeps the modal open and shows the backend guidance.
- **400** — empty catalog code/name returns field-level messages rendered under the inputs.
- **404** — unknown public trace code renders the "not found / retry" state.
- **5xx guard** — `watchPage()` fails a test if any backend call returns 5xx. The suite ends with zero 5xx responses.

---

## 4. Notes / limitations

- The backend contract was **not modified**. No endpoint, payload or status code was changed during this delivery.
- `mock_backend/server.js` exists only as a two-endpoint stub for offline smoke checks; it cannot satisfy the CRUD/QC/blockchain tests and was not used for the reported run.
- Reset-password now submits to `POST /auths/change-password`; the verify-token redirect already stores the reset token in the `access_token` cookie, so no token is passed in the URL or body.
- The shipment module and the exported-batch / QR-code / QR-export-history endpoints were added after the initial delivery and are now wired in `shipment.service.ts` and `batch.service.ts`.
