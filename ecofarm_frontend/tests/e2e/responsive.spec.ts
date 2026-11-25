import { expect, test } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'
import { BACKEND, FARMER, loginViaApi, logoutViaApi, watchPage } from './helpers'

const VIEWPORTS = [
  { name: 'mobile', width: 390, height: 844 },
  { name: 'tablet', width: 768, height: 1024 },
  { name: 'desktop', width: 1440, height: 900 },
] as const

const SCREENSHOT_ROOT = path.resolve(process.cwd(), 'artifacts/screenshots')

function savePath(routeKey: string, viewportName: string) {
  const dir = path.join(SCREENSHOT_ROOT, routeKey)
  fs.mkdirSync(dir, { recursive: true })
  return path.join(dir, `${viewportName}-default.png`)
}

test.describe('Responsive 3 viewports (Mobile, Tablet, Desktop)', () => {
  test('các màn hình chính hiển thị đúng và không overflow trên 3 kích thước', async ({
    page,
    context,
  }) => {
    // 9 route × 3 viewport + thao tác drawer trên WebKit mobile vượt quá 90s mặc định.
    test.setTimeout(180_000)
    // Lấy 1 batchId thật từ backend
    await loginViaApi(context)
    const listRes = await context.request.get(`${BACKEND}/api/v1/batches`)
    expect(listRes.status()).toBe(200)
    const listJson = (await listRes.json()) as { data?: { content?: Array<{ id: number }> } }
    const realBatchId = listJson.data?.content?.[0]?.id

    const adminRoutes: Array<{ key: string; url: string; heading: RegExp }> = [
      { key: 'dashboard', url: '/dashboard', heading: /Tổng quan hệ thống EcoFarm/ },
      { key: 'batches', url: '/batches', heading: /Quản lý lô dưa/ },
      { key: 'greenhouses', url: '/greenhouses', heading: /Quản lý nhà màng/ },
      { key: 'varieties', url: '/varieties', heading: /Quản lý giống dưa/ },
      { key: 'certificates', url: '/certificates', heading: /Quản lý chứng nhận/ },
      { key: 'batch-activation', url: '/batch-activation', heading: /Kích hoạt lô & In tem/ },
      { key: 'events-review', url: '/events/review', heading: /Duyệt nhật ký/ },
      { key: 'qc-harvest', url: '/qc-harvest', heading: /Kiểm định chất lượng & Thu hoạch/ },
    ]
    if (realBatchId) {
      adminRoutes.push({
        key: 'batch-detail',
        url: `/batches/${realBatchId}`,
        heading: /.+/,
      })
    }

    for (const vp of VIEWPORTS) {
      await page.setViewportSize({ width: vp.width, height: vp.height })

      for (const route of adminRoutes) {
        const watch = watchPage(page)
        await page.goto(route.url)
        await expect(page.getByRole('heading', { name: route.heading }).first()).toBeVisible({
          timeout: 15_000,
        })
        await page.waitForLoadState('networkidle').catch(() => {})

        // Kiểm tra không tràn ngang toàn trang
        const overflow = await page.evaluate(() => ({
          scrollWidth: document.documentElement.scrollWidth,
          innerWidth: window.innerWidth,
        }))
        expect(
          overflow.scrollWidth,
          `${route.key} (${vp.name}): scrollWidth=${overflow.scrollWidth} > innerWidth=${overflow.innerWidth}`,
        ).toBeLessThanOrEqual(overflow.innerWidth + 1)

        // Kiểm tra drawer trên mobile & tablet
        if (vp.width < 992 && route.key === 'dashboard') {
          const menuBtn = page.getByRole('button', { name: 'Mở menu điều hướng' })
          await expect(menuBtn).toBeVisible()
          await menuBtn.click()
          const closeBtn = page.getByRole('button', { name: 'Đóng menu' })
          await expect(closeBtn).toBeVisible()
          await closeBtn.click()
          // Chờ hiệu ứng trượt đóng (200ms) xong trước khi chụp ảnh.
          await page.locator('.ef-sidebar.is-open').waitFor({ state: 'hidden' })
          await page.waitForTimeout(300)
        }

        await page.screenshot({ path: savePath(route.key, vp.name), fullPage: false })
        expect(watch.serverErrors).toEqual([])
      }
    }
  })

  test('trang public (/login, /trace) và farmer (/farmer) không overflow trên 3 kích thước', async ({
    page,
    context,
  }) => {
    test.setTimeout(180_000)
    for (const vp of VIEWPORTS) {
      await page.setViewportSize({ width: vp.width, height: vp.height })

      // /login
      await page.goto('/login')
      await expect(page.getByRole('heading', { name: 'Đăng nhập' })).toBeVisible()
      let overflow = await page.evaluate(() => ({
        scrollWidth: document.documentElement.scrollWidth,
        innerWidth: window.innerWidth,
      }))
      expect(overflow.scrollWidth).toBeLessThanOrEqual(overflow.innerWidth + 1)
      await page.screenshot({ path: savePath('login', vp.name), fullPage: false })

      // /trace
      await page.goto('/trace')
      await expect(page.locator('#trace-code-input, input[type="text"]').first()).toBeVisible()
      overflow = await page.evaluate(() => ({
        scrollWidth: document.documentElement.scrollWidth,
        innerWidth: window.innerWidth,
      }))
      expect(overflow.scrollWidth).toBeLessThanOrEqual(overflow.innerWidth + 1)
      await page.screenshot({ path: savePath('trace', vp.name), fullPage: false })
    }

    // /farmer
    await loginViaApi(context, FARMER)
    for (const vp of VIEWPORTS) {
      await page.setViewportSize({ width: vp.width, height: vp.height })
      await page.goto('/farmer')
      await expect(page.getByRole('heading', { name: 'Lô của tôi' })).toBeVisible()
      const overflow = await page.evaluate(() => ({
        scrollWidth: document.documentElement.scrollWidth,
        innerWidth: window.innerWidth,
      }))
      expect(overflow.scrollWidth).toBeLessThanOrEqual(overflow.innerWidth + 1)
      await page.screenshot({ path: savePath('farmer', vp.name), fullPage: false })
    }
    await logoutViaApi(context)
  })
})
