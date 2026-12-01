import { expect, test } from '@playwright/test'
import { attachClientErrors, firstBatchLink, loginViaApi, watchPage } from './helpers'

test.describe('Lô dưa', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('danh sách lô tải được', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/batches')

    await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()
    await expect(page.getByText('Danh sách lô dưa')).toBeVisible()

    // Có dữ liệu (bảng trên desktop, card trên mobile) hoặc trạng thái rỗng hợp lệ
    const list = page.locator('table:visible, .d-md-none > div:visible').first()
    const empty = page.getByText('Chưa có lô nào')
    await expect(list.or(empty)).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('mở modal tạo lô mới', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batches')

    await page.getByRole('button', { name: /Tạo lô mới/ }).first().click()
    await expect(page.getByText('Tạo lô dưa mới')).toBeVisible()
    await expect(page.locator('#new-gh')).toBeVisible()
    await expect(page.locator('#new-variety')).toBeVisible()
    await expect(page.locator('#new-sow')).toBeVisible()

    await page.getByRole('button', { name: 'Hủy' }).click()
    await expect(page.locator('#new-gh')).toBeHidden()
    expect(watch.serverErrors).toEqual([])
  })

  test('mở chi tiết lô đầu tiên', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/batches')

    const list = page.locator('table:visible, .d-md-none > div:visible').first()
    const empty = page.getByText('Chưa có lô nào')
    await expect(list.or(empty)).toBeVisible()

    test.skip(await empty.isVisible(), 'DB chưa có lô nào để mở chi tiết')

    await firstBatchLink(page).click()
    await expect(page).toHaveURL(/\/batches\/\d+/)
    await expect(page.getByText('Thông tin lô')).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('lọc theo trạng thái', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batches')

    await page.getByRole('button', { name: 'Bộ lọc nâng cao' }).click()

    const statusSelect = page.getByRole('combobox').nth(1)
    await expect(statusSelect).toBeVisible()
    await statusSelect.selectOption({ index: 1 })

    await page
      .getByRole('button', { name: 'Lọc dữ liệu', exact: true })
      .last()
      .click()

    await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })
})
