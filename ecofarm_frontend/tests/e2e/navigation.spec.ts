import { expect, test } from '@playwright/test'
import { attachClientErrors, clickNav, loginViaApi, watchPage } from './helpers'

const PAGES: Array<{ label: string; url: RegExp; heading: RegExp }> = [
  { label: 'Tổng quan', url: /\/dashboard$/, heading: /Tổng quan hệ thống EcoFarm/ },
  { label: 'Quản lý lô dưa', url: /\/batches$/, heading: /Quản lý lô dưa/ },
  { label: 'Nhà màng', url: /\/greenhouses$/, heading: /Quản lý nhà màng/ },
  { label: 'Giống dưa', url: /\/varieties$/, heading: /Quản lý giống dưa/ },
  { label: 'Chứng nhận VietGAP', url: /\/certificates$/, heading: /Quản lý chứng nhận/ },
  { label: 'Kích hoạt lô & In tem', url: /\/batch-activation$/, heading: /Kích hoạt lô & In tem/ },
  { label: 'Duyệt nhật ký', url: /\/events\/review$/, heading: /Duyệt nhật ký/ },
  { label: 'Kiểm định & Thu hoạch', url: /\/qc-harvest$/, heading: /Kiểm định chất lượng & Thu hoạch/ },
]

test.describe('Điều hướng sidebar', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('mọi mục menu mở đúng trang và không có lỗi 5xx', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/dashboard')

    for (const item of PAGES) {
      await clickNav(page, item.label)
      await expect(page).toHaveURL(item.url)
      await expect(page.getByRole('heading', { name: item.heading }).first()).toBeVisible()
    }

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })
})
