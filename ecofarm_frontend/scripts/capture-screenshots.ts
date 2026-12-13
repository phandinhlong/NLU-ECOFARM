/**
 * Capture full-page screenshots for every main route at the three audited
 * viewports (mobile 390x844, tablet 768x1024, desktop 1440x900).
 *
 * Usage:
 *   npm run capture-screenshots
 *
 * Requires the Vite dev server (http://localhost:5173) and the backend
 * (VITE_BACKEND in .env) to be running.
 */
import { chromium, type BrowserContext, type Page } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'

const APP_URL = process.env.CAPTURE_BASE_URL ?? 'http://localhost:5173'

function readBackend(): string {
  const envFile = path.resolve(process.cwd(), '.env')
  if (fs.existsSync(envFile)) {
    const line = fs
      .readFileSync(envFile, 'utf8')
      .split('\n')
      .find((l) => l.trim().startsWith('VITE_BACKEND='))
    if (line) return line.slice('VITE_BACKEND='.length).trim()
  }
  return 'http://localhost:8082/ecofarm_backend-1.0-SNAPSHOT'
}

const BACKEND = readBackend()
const SHOT_ROOT = path.resolve(process.cwd(), 'artifacts/screenshots')

const VIEWPORTS = [
  { name: 'mobile', width: 390, height: 844 },
  { name: 'tablet', width: 768, height: 1024 },
  { name: 'desktop', width: 1440, height: 900 },
] as const

const ADMIN_ACCOUNT = { email: 'systemadmin@gmail.com', password: 'admin123' }
const FARMER_ACCOUNT = { email: 'farmer@ecofarm.com', password: 'Farmer@123' }

const ADMIN_ROUTES = [
  { key: 'dashboard', url: '/dashboard' },
  { key: 'batches', url: '/batches' },
  { key: 'greenhouses', url: '/greenhouses' },
  { key: 'varieties', url: '/varieties' },
  { key: 'certificates', url: '/certificates' },
  { key: 'batch-activation', url: '/batch-activation' },
  { key: 'events-review', url: '/events/review' },
  { key: 'qc-harvest', url: '/qc-harvest' },
]

const PUBLIC_ROUTES = [
  { key: 'login', url: '/login' },
  { key: 'trace', url: '/trace' },
]

async function login(context: BrowserContext, account: { email: string; password: string }) {
  const res = await context.request.post(`${BACKEND}/api/v1/auths/login`, {
    data: account,
    headers: { 'Content-Type': 'application/json' },
  })
  if (!res.ok()) throw new Error(`Login ${account.email} failed: HTTP ${res.status()}`)
  await context.addInitScript(() => {
    try {
      localStorage.setItem('ecofarm.hasSession', '1')
    } catch {
      /* ignore */
    }
  })
}

async function shot(page: Page, key: string, viewportName: string) {
  const dir = path.join(SHOT_ROOT, key)
  fs.mkdirSync(dir, { recursive: true })
  const file = path.join(dir, `${viewportName}-default.png`)
  await page.waitForLoadState('networkidle').catch(() => {})
  await page.screenshot({ path: file, fullPage: true })
  const overflow = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    innerWidth: window.innerWidth,
  }))
  const ok = overflow.scrollWidth <= overflow.innerWidth + 1
  console.log(`${ok ? 'OK  ' : 'FAIL'} ${key} (${viewportName}) -> ${path.relative(process.cwd(), file)}`)
  return ok
}

async function main() {
  const browser = await chromium.launch()
  const failures: string[] = []

  // --- Public routes (no session) ---
  for (const vp of VIEWPORTS) {
    const context = await browser.newContext({ viewport: { width: vp.width, height: vp.height } })
    const page = await context.newPage()
    for (const route of PUBLIC_ROUTES) {
      await page.goto(`${APP_URL}${route.url}`)
      if (!(await shot(page, route.key, vp.name))) failures.push(`${route.key}/${vp.name}`)
    }
    await context.close()
  }

  // --- Admin routes ---
  const adminContext = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  await login(adminContext, ADMIN_ACCOUNT)
  const adminPage = await adminContext.newPage()

  const routes = [...ADMIN_ROUTES]
  const listRes = await adminContext.request.get(`${BACKEND}/api/v1/batches`)
  if (listRes.ok()) {
    const body = (await listRes.json()) as { data?: { content?: Array<{ id: number }> } }
    const id = body.data?.content?.[0]?.id
    if (id) routes.push({ key: 'batch-detail', url: `/batches/${id}` })
  }

  for (const vp of VIEWPORTS) {
    await adminPage.setViewportSize({ width: vp.width, height: vp.height })
    for (const route of routes) {
      await adminPage.goto(`${APP_URL}${route.url}`)
      if (!(await shot(adminPage, route.key, vp.name))) failures.push(`${route.key}/${vp.name}`)
    }
  }
  await adminContext.close()

  // --- Farmer area ---
  for (const vp of VIEWPORTS) {
    const context = await browser.newContext({ viewport: { width: vp.width, height: vp.height } })
    await login(context, FARMER_ACCOUNT)
    const page = await context.newPage()
    await page.goto(`${APP_URL}/farmer`)
    if (!(await shot(page, 'farmer', vp.name))) failures.push(`farmer/${vp.name}`)
    await context.close()
  }

  await browser.close()

  if (failures.length) {
    console.error(`\nHorizontal overflow detected on: ${failures.join(', ')}`)
    process.exitCode = 1
  } else {
    console.log('\nAll screenshots captured with no horizontal overflow.')
  }
}

main().catch((err) => {
  console.error(err)
  process.exit(1)
})
