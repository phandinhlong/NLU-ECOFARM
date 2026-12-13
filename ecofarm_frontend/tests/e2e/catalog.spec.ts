import { expect, test } from '@playwright/test'
import { attachClientErrors, loginViaApi, watchPage } from './helpers'

test.describe('Danh mục', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('nhà màng: tải danh sách và mở modal thêm mới', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/greenhouses')

    await expect(page.getByRole('heading', { name: 'Quản lý nhà màng' })).toBeVisible()
    await expect(page.getByRole('table')).toBeVisible()

    await page.getByRole('button', { name: '+ Thêm nhà màng' }).click()
    await expect(page.locator('#gh-code')).toBeVisible()
    await expect(page.locator('#gh-name')).toBeVisible()
    await page.getByRole('button', { name: 'Hủy' }).click()
    await expect(page.locator('#gh-code')).toBeHidden()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('nhà màng: tìm kiếm theo mã', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/greenhouses')
    await page.fill('#gh-search', 'NM')
    await page.getByRole('button', { name: 'Lọc dữ liệu' }).click()
    await expect(page.getByRole('table')).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('giống dưa: tải danh sách', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/varieties')

    await expect(page.getByRole('heading', { name: /Giống dưa/i })).toBeVisible()
    await expect(page.getByRole('table')).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('chứng nhận: tải danh sách', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/certificates')

    await expect(page.getByRole('heading', { name: /Chứng nhận/i })).toBeVisible()
    await expect(page.getByRole('table')).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })
})
