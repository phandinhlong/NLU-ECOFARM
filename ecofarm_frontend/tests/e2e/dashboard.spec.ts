import { expect, test } from '@playwright/test'
import { loginViaApi, watchPage } from './helpers'

test.describe('Tổng quan', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('hiển thị 4 thẻ số liệu và bảng chứng nhận sắp hết hạn', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/dashboard')

    await expect(page.getByRole('heading', { name: 'Tổng quan hệ thống EcoFarm' })).toBeVisible()

    for (const label of ['Nhà màng', 'Giống dưa', 'Chứng nhận', 'Sắp hết hạn']) {
      await expect(page.getByText(label, { exact: true }).first()).toBeVisible()
    }

    await expect(page.getByText('Chứng nhận sắp hết hạn')).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('đổi bộ lọc khoảng thời gian không gây lỗi', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/dashboard')

    await page.selectOption('#dash-window', '60')
    await page.getByRole('button', { name: 'Lọc dữ liệu' }).click()
    await expect(page.getByText('60 ngày tới').first()).toBeVisible()

    expect(watch.serverErrors).toEqual([])
  })
})
