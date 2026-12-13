import { expect, type APIRequestContext, type Locator, type Page } from '@playwright/test'

export const BASE_URL = process.env.E2E_BASE_URL ?? 'http://localhost:5173'
// Backend local chạy WildFly ở cổng 8080 (bản deploy cũ dùng 8082).
// Ghi đè khi cần: E2E_BACKEND=http://localhost:8082/... npm run test:e2e
export const BACKEND =
  process.env.E2E_BACKEND ?? 'http://localhost:8080/ecofarm_backend-1.0-SNAPSHOT'

export interface Account {
  email: string
  password: string
}

export const ADMIN: Account = { email: 'systemadmin@gmail.com', password: 'admin123' }
export const ENGINEER: Account = { email: 'engineer@ecofarm.com', password: 'Engineer@123' }
export const FARMER: Account = { email: 'farmer@ecofarm.com', password: 'Farmer@123' }
export const QC: Account = { email: 'qc@ecofarm.com', password: 'Qc@12345' }
export const PACKER: Account = { email: 'packer@ecofarm.com', password: 'Packer@123' }
export const CONSUMER: Account = { email: 'user@ecofarm.com', password: 'Ecofarm@123' }

/** Tra id người dùng theo email, để test không phụ thuộc id cứng trong seed. */
export async function userIdByEmail(client: ApiClient, email: string): Promise<number> {
  const res = await client.request.get(`${BACKEND}/api/v1/batches/workers`, {
    params: { lastIndex: 0 },
  })
  expect(res.status(), `GET /batches/workers (${email})`).toBe(200)
  const body = (await res.json()) as { data?: { content?: Array<{ id: number; email: string }> } }
  const found = body.data?.content?.find((u) => u.email?.toLowerCase() === email.toLowerCase())
  if (!found) throw new Error(`Không tìm thấy người dùng ${email}`)
  return found.id
}

/** Nhận diện cả browser context lẫn APIRequestContext fixture. */
export type ApiClient = { request: APIRequestContext }

/** Đăng nhập qua API để lấy cookie session. */
export async function loginViaApi(client: ApiClient, account: Account = ADMIN) {
  const res = await client.request.post(`${BACKEND}/api/v1/auths/login`, {
    data: account,
    headers: { 'Content-Type': 'application/json' },
  })
  expect(res.status(), `API login ${account.email} phải trả 200`).toBe(200)
  if ('addInitScript' in client) {
    await (client as { addInitScript: (fn: () => void) => Promise<void> }).addInitScript(() => {
      try {
        localStorage.setItem('ecofarm.hasSession', '1')
      } catch {
        // ignore
      }
    })
  }
}

/** Đăng xuất để đổi tài khoản trong cùng context. */
export async function logoutViaApi(client: ApiClient) {
  await client.request.post(`${BACKEND}/api/v1/auths/logout`)
}

/** Sinh mã duy nhất cho dữ liệu test. */
export function uniq(prefix: string) {
  return `${prefix}-${Date.now().toString(36).toUpperCase()}`
}

type ApiEnvelope<T> = { data: T; isSuccess: boolean; code?: number; message?: string }

async function post<T>(context: ApiClient, path: string, data: unknown): Promise<T> {
  const res = await context.request.post(`${BACKEND}${path}`, { data })
  expect(res.status(), `POST ${path} -> ${res.status()}`).toBeLessThan(400)
  const body = (await res.json()) as ApiEnvelope<T>
  return body.data
}

async function del(context: ApiClient, path: string) {
  const res = await context.request.delete(`${BACKEND}${path}`)
  expect(res.status(), `DELETE ${path} -> ${res.status()}`).toBeLessThan(400)
}

export async function apiCreateGreenhouse(context: ApiClient, code = uniq('GH')) {
  return post<{ id: number; code: string }>(context, '/api/v1/greenhouses', {
    code,
    name: `Nhà màng test ${code}`,
    gpsLat: 10.5,
    gpsLng: 106.5,
    areaM2: 1200,
    status: 'ACTIVE',
  })
}

export async function apiDeleteGreenhouse(context: ApiClient, id: number) {
  await del(context, `/api/v1/greenhouses/${id}`)
}

export async function apiCreateVariety(context: ApiClient, code = uniq('VAR')) {
  return post<{ id: number; code: string }>(context, '/api/v1/varieties', {
    code,
    name: `Giống test ${code}`,
    daysPollinationToHarvest: 45,
    minBrix: 13,
    minIsolationDays: 15,
  })
}

export async function apiDeleteVariety(context: ApiClient, id: number) {
  await del(context, `/api/v1/varieties/${id}`)
}

export async function apiCreateBatch(
  context: ApiClient,
  input: { greenhouseId: number; varietyId: number; sowDate?: string },
) {
  return post<{ id: number; batchCode: string; status: string }>(context, '/api/v1/batches', {
    greenhouseId: input.greenhouseId,
    varietyId: input.varietyId,
    sowDate: input.sowDate ?? new Date().toISOString().slice(0, 10),
  })
}

export async function apiDeleteBatch(context: ApiClient, id: number) {
  await del(context, `/api/v1/batches/${id}`)
}

/** Gán công nhân vào lô (kỹ sư mới gọi được). */
export async function apiAssignWorkers(context: ApiClient, batchId: number, userIds: number[]) {
  return post<boolean>(context, `/api/v1/batches/${batchId}/workers`, { userIds })
}

/**
 * Dọn dẹp không làm fail test: lô đã có sự kiện/QC sẽ bị backend từ chối 409.
 * Trả về status để caller có thể ghi annotation nếu muốn.
 */
export async function cleanupBatch(context: ApiClient, id: number): Promise<number> {
  try {
    const res = await context.request.delete(`${BACKEND}/api/v1/batches/${id}`, { timeout: 8000 })
    return res.status()
  } catch {
    return -1
  }
}

export async function cleanupVariety(context: ApiClient, id: number): Promise<number> {
  try {
    const res = await context.request.delete(`${BACKEND}/api/v1/varieties/${id}`, { timeout: 8000 })
    return res.status()
  } catch {
    return -1
  }
}

export interface BatchSummary {
  id: number
  batchCode: string
  status: string
}

/** Lấy lô đầu tiên theo trạng thái từ seed (ACTIVE / SHIPPED). */
export async function apiFindBatchByStatus(
  context: ApiClient,
  status: 'ACTIVE' | 'SHIPPED',
): Promise<BatchSummary> {
  const res = await context.request.get(`${BACKEND}/api/v1/batches?status=${status}`)
  expect(res.status(), `GET /batches?status=${status}`).toBe(200)
  const body = (await res.json()) as {
    data?: { content?: BatchSummary[] }
  }
  const batch = body.data?.content?.[0]
  if (!batch) throw new Error(`Seed phải có ít nhất một lô ${status}`)
  return batch
}

export interface ShipmentSummary {
  id: number
  batchId: number
  batchCode: string
  destination: string
  vehiclePlate: string
  status: string
}

/** Tạo phiếu xuất kho PENDING cho một lô đã ACTIVE/SHIPPED. */
export async function apiCreateShipment(
  context: ApiClient,
  batchId: number,
  destination = uniq('KHO'),
  vehiclePlate = `51B-${Date.now().toString().slice(-5)}`,
): Promise<ShipmentSummary> {
  const res = await context.request.post(`${BACKEND}/api/v1/shipments`, {
    data: { batchId, destination, vehiclePlate },
  })
  expect(res.status(), `POST /shipments -> ${res.status()}`).toBe(201)
  const body = (await res.json()) as { data: ShipmentSummary }
  return body.data
}

export async function cleanupGreenhouse(context: ApiClient, id: number): Promise<number> {
  try {
    const res = await context.request.delete(`${BACKEND}/api/v1/greenhouses/${id}`, { timeout: 8000 })
    return res.status()
  } catch {
    return -1
  }
}

export async function apiCreateEvent(
  context: ApiClient,
  batchId: number,
  eventType: 'NOTE' | 'IRRIGATE' | 'POLLINATION' = 'NOTE',
  data: Record<string, unknown> = { text: 'Sự kiện test Playwright' },
) {
  return post<{ id: number }>(context, `/api/v1/batches/${batchId}/events`, {
    clientEventId: crypto.randomUUID(),
    eventType,
    schemaVersion: 1,
    occurredAt: new Date().toISOString(),
    data,
  })
}

export interface PageWatch {
  consoleErrors: string[]
  serverErrors: string[]
  clientErrors: string[]
}

/**
 * Theo dõi lỗi console và response lỗi của backend trong suốt một test.
 * Chỉ tính các request đi tới backend EcoFarm.
 */
export function watchPage(page: Page): PageWatch {
  const watch: PageWatch = { consoleErrors: [], serverErrors: [], clientErrors: [] }

  page.on('console', (msg) => {
    if (msg.type() !== 'error') return
    const text = msg.text()
    // Bỏ qua log của Vue Devtools / extension trình duyệt
    if (text.includes('Vue Devtools') || text.includes('Download the Vue Devtools')) return
    watch.consoleErrors.push(text)
  })

  page.on('pageerror', (err) => {
    watch.consoleErrors.push(`pageerror: ${err.message}`)
  })

  page.on('response', (res) => {
    if (!res.url().includes('/ecofarm_backend-1.0-SNAPSHOT')) return
    const status = res.status()
    if (status < 400) return
    const path = new URL(res.url()).pathname
    const line = `${status} ${res.request().method()} ${path}`
    if (status >= 500) watch.serverErrors.push(line)
    else watch.clientErrors.push(line)
  })

  return watch
}

/** Assert không có lỗi 5xx và không có lỗi console. */
export function expectCleanPage(watch: PageWatch) {
  expect(
    watch.serverErrors,
    `Backend trả lỗi 5xx:\n${watch.serverErrors.join('\n')}`,
  ).toEqual([])
  expect(
    watch.consoleErrors,
    `Console có lỗi:\n${watch.consoleErrors.join('\n')}`,
  ).toEqual([])
}

/** Gắn danh sách lỗi 4xx vào báo cáo để phân tích thủ công. */
export async function attachClientErrors(watch: PageWatch, testInfo: { attach: Function }) {
  if (watch.clientErrors.length === 0) return
  await testInfo.attach('4xx-responses', {
    body: watch.clientErrors.join('\n'),
    contentType: 'text/plain',
  })
}

/**
 * Mở drawer điều hướng khi đang ở viewport < lg (sidebar bị ẩn ngoài màn hình).
 * Chờ hết hiệu ứng trượt 200ms trước khi trả về, nếu không cú click kế tiếp có
 * thể rơi vào backdrop và đóng drawer ngay lập tức.
 */
export async function openMobileNav(page: Page) {
  const viewport = page.viewportSize()
  if (!viewport || viewport.width >= 992) return

  await page.getByRole('button', { name: 'Mở menu điều hướng' }).click()
  await page.locator('.ef-sidebar.is-open').waitFor({ state: 'visible' })
  await page.waitForTimeout(300)
}

/** Bấm một mục trong sidebar, tự mở drawer trên mobile/tablet. */
export async function clickNav(page: Page, name: string) {
  await openMobileNav(page)
  await page.getByRole('link', { name, exact: true }).click()
}

/**
 * Link mở chi tiết lô đầu tiên. Trên mobile bảng bị thay bằng danh sách card
 * nên phải chọn theo href thay vì phạm vi bảng.
 */
export function firstBatchLink(page: Page) {
  // Loại trừ các route con dạng /batches/exported, /batches/:id/activation, /batches/:id/qc
  // để chỉ trỏ tới link chi tiết lô /batches/{số}.
  return page.locator('a[href^="/batches/"]:visible:not([href$="/exported"]):not([href$="/activation"]):not([href$="/qc"])').first()
}

/**
 * Chờ modal mở xong hoàn toàn (hết transition fade) trước khi nhập liệu.
 * Trên WebKit, fill ngay khi modal còn đang chuyển động có thể bị mất giá trị
 * của ô đầu tiên do nội dung được render lại sau transition.
 */
export async function settleModal(dialog: Locator) {
  await expect(dialog).toBeVisible()
  await dialog.evaluate((el) =>
    Promise.all(
      el.getAnimations({ subtree: true }).map((animation) => animation.finished.catch(() => {})),
    ),
  )
}
