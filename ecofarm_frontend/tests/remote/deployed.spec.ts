import { expect, test } from '@playwright/test'

/**
 * Smoke test bằng browser thật trên môi trường đã deploy.
 * Chỉ đọc dữ liệu, không tạo/xoá gì trên DB.
 *
 * Dùng tài khoản ENGINEER vì form login hiện áp policy mật khẩu của form đăng ký
 * (bug đã ghi nhận ở tests/e2e/auth.spec.ts), nên `admin123` bị chặn ở client.
 */
const ACCOUNT = {
  email: process.env.E2E_EMAIL ?? 'engineer@ecofarm.com',
  password: process.env.E2E_PASSWORD ?? 'Engineer@123',
}
const TRACE_CODE = process.env.E2E_TRACE_CODE ?? ''
const TRACE_BATCH = process.env.E2E_TRACE_BATCH ?? ''

/**
 * Bỏ qua "Failed to load resource" — browser tự log mọi response 4xx, kể cả
 * `GET /auths/profile` trả 400 khi chưa đăng nhập (đó là hành vi đúng của backend).
 * Chỉ giữ lỗi JS thật và lỗi console khác.
 */
function collectErrors(page: import('@playwright/test').Page) {
  const errors: string[] = []
  page.on('pageerror', (e) => errors.push(`pageerror: ${e.message}`))
  page.on('console', (m) => {
    if (m.type() !== 'error') return
    const text = m.text()
    if (text.includes('Failed to load resource')) return
    errors.push(`console: ${text}`)
  })
  return errors
}

async function loginThroughUi(page: import('@playwright/test').Page) {
  await page.goto('/login')
  await page.fill('#email', ACCOUNT.email)
  await page.fill('#password', ACCOUNT.password)
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()
  await expect(page).toHaveURL(/\/dashboard/, { timeout: 30_000 })
}

test.describe('Smoke trên bản deploy', () => {
  test('khách chưa đăng nhập bị đẩy về /login', async ({ page }) => {
    await page.goto('/batches')
    await expect(page).toHaveURL(/\/login/)
    await expect(page.locator('#email')).toBeVisible()
  })

  test('đăng nhập bằng form và vào dashboard', async ({ page }) => {
    const errors = collectErrors(page)

    await loginThroughUi(page)
    await expect(page.getByRole('heading', { name: 'Tổng quan hệ thống EcoFarm' })).toBeVisible()

    expect(errors, `lỗi console/page trên dashboard: ${errors.join(' | ')}`).toEqual([])
  })

  test('danh sách lô tải được dữ liệu seed', async ({ page }) => {
    const errors = collectErrors(page)

    await loginThroughUi(page)
    await page.goto('/batches')
    await expect(page.getByText('BCH-DEMO-PUB-001').first()).toBeVisible({ timeout: 30_000 })

    expect(errors, `lỗi console/page trên /batches: ${errors.join(' | ')}`).toEqual([])
  })

  test('trang tra cứu công khai hiển thị đúng lô của mã QR', async ({ page }) => {
    test.skip(!TRACE_CODE || !TRACE_BATCH, 'cần E2E_TRACE_CODE và E2E_TRACE_BATCH')
    const errors = collectErrors(page)

    await page.goto(`/t/${TRACE_CODE}`)
    await expect(page.getByText(TRACE_BATCH).first()).toBeVisible({ timeout: 30_000 })

    expect(errors, `lỗi console/page trên /t/${TRACE_CODE}: ${errors.join(' | ')}`).toEqual([])
  })
})
