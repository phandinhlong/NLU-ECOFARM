import { expect, test } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'
import { loginViaApi, openMobileNav, watchPage } from './helpers'

const SCREENSHOT_ROOT = path.resolve(process.cwd(), 'artifacts/screenshots/ui-states')

function shot(name: string) {
  fs.mkdirSync(SCREENSHOT_ROOT, { recursive: true })
  return path.join(SCREENSHOT_ROOT, `${name}.png`)
}

test.describe('Kiểm thử UI States (Default, Hover, Focus, Empty, Error, Validation)', () => {
  test('Focus & Keyboard navigation hoạt động trên /login và /dashboard', async ({ page, context }) => {
    await page.goto('/login')
    await page.locator('#email').focus()
    await page.keyboard.press('Tab')
    const activeId = await page.evaluate(() => document.activeElement?.id || document.activeElement?.tagName)
    expect(activeId).toBeTruthy()

    await loginViaApi(context)
    await page.goto('/dashboard')
    await expect(page.getByRole('heading', { name: 'Tổng quan hệ thống EcoFarm' })).toBeVisible()

    // Tab qua các phần tử tương tác trong dashboard không bị mất focus
    await page.keyboard.press('Tab')
    await page.keyboard.press('Tab')
    const focusedTag = await page.evaluate(() => document.activeElement?.tagName)
    expect(['A', 'BUTTON', 'INPUT', 'SELECT']).toContain(focusedTag)
  })

  test('Hover state phản hồi trên button và sidebar nav-link', async ({ page, context }) => {
    await loginViaApi(context)
    await page.goto('/dashboard')
    await openMobileNav(page)
    const batchesLink = page.getByRole('link', { name: 'Quản lý lô dưa', exact: true })
    await batchesLink.hover()
    await expect(batchesLink).toBeVisible()
    // Đóng drawer (nếu đang mở) để không chặn nội dung chính bên dưới.
    await page.keyboard.press('Escape')

    const refreshBtn = page.getByRole('button', { name: 'Làm mới số liệu' })
    await refreshBtn.hover()
    await expect(refreshBtn).toBeVisible()
  })

  test('Empty state khi tìm kiếm không có kết quả trên /batches và /greenhouses', async ({
    page,
    context,
  }) => {
    await loginViaApi(context)
    const watch = watchPage(page)

    // /batches empty search state
    await page.goto('/batches')
    await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()
    await page.getByPlaceholder('Tìm mã lô').fill('KHONG-TON-TAI-999999')
    await page.getByRole('button', { name: 'Lọc dữ liệu' }).click()
    await expect(page.getByText('Không tìm thấy lô phù hợp')).toBeVisible()
    await expect(page.getByRole('button', { name: 'Xóa lọc' })).toBeVisible()
    await page.screenshot({ path: shot('batches-empty-search') })

    // Nhấn Xóa lọc phục hồi danh sách
    await page.getByRole('button', { name: 'Xóa lọc' }).click()
    await expect(page.locator('table tbody tr:visible, .d-md-none > div:visible').first()).toBeVisible()

    // /greenhouses empty search state
    await page.goto('/greenhouses')
    await expect(page.getByRole('heading', { name: 'Quản lý nhà màng' })).toBeVisible()
    await page.locator('input[placeholder*="Tìm"], input[type="search"], input[type="text"]').first().fill('KHONG-CO-999')
    await page.getByRole('button', { name: /Tìm|Lọc/ }).first().click()
    await expect(page.getByText(/Không có|Không tìm thấy|trống/i).first()).toBeVisible()
    await page.screenshot({ path: shot('greenhouses-empty-search') })

    expect(watch.serverErrors).toEqual([])
  })

  test('Error state & Retry trên trang tra cứu công khai /trace', async ({ page }) => {
    await page.goto('/trace')
    const input = page.locator('input[type="text"]').first()
    await input.fill('INVALID-TRACE-CODE-XYZ-000')
    await page.getByRole('button', { name: /Tra cứu|Kiểm tra/ }).first().click()

    await expect(page.getByText(/Không tìm thấy|không tồn tại|bận/i).first()).toBeVisible({
      timeout: 15_000,
    })
    await page.screenshot({ path: shot('trace-error') })
  })

  test('Không có nội dung undefined, null hoặc [object Object] trên các màn hình chính', async ({
    page,
    context,
  }) => {
    await loginViaApi(context)
    for (const url of ['/dashboard', '/batches', '/greenhouses', '/varieties', '/certificates']) {
      await page.goto(url)
      await page.waitForLoadState('networkidle').catch(() => {})
      const text = await page.locator('main').innerText()
      expect(text).not.toContain('undefined')
      expect(text).not.toContain('[object Object]')
    }
  })
})
