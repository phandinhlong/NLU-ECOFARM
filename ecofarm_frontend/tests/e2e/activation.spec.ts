import { expect, test } from '@playwright/test'
import { attachClientErrors, loginViaApi, watchPage } from './helpers'

test.describe('Kích hoạt lô & In tem', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('tải trang kích hoạt với lô mặc định', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/batch-activation')

    await expect(page.getByRole('heading', { name: 'Kích hoạt lô & In tem' })).toBeVisible()
    await expect(page.getByText('Mã lô:')).toBeVisible()
    await expect(page.getByRole('button', { name: 'Quy chuẩn VietGAP' })).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('mở modal lịch sử kích hoạt', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batch-activation')

    await page.getByRole('button', { name: 'Lịch sử kích hoạt' }).click()
    await expect(page.getByRole('dialog')).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('mở modal quy chuẩn VietGAP', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batch-activation')

    await page.getByRole('button', { name: 'Quy chuẩn VietGAP' }).click()
    await expect(page.getByRole('dialog')).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })
})
