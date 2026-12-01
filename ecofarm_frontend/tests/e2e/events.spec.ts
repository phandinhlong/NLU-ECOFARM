import { expect, test } from '@playwright/test'
import {
  ENGINEER,
  FARMER,
  userIdByEmail,
  apiAssignWorkers,
  apiCreateBatch,
  apiCreateEvent,
  apiCreateGreenhouse,
  apiCreateVariety,
  attachClientErrors,
  loginViaApi,
  watchPage,
} from './helpers'

test.describe('Duyệt nhật ký', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('tải hàng đợi duyệt và bộ lọc', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/events/review')

    await expect(page.getByRole('heading', { name: 'Duyệt nhật ký' })).toBeVisible()
    await expect(page.locator('#review-status')).toBeVisible()
    await expect(page.locator('#review-greenhouse')).toBeVisible()

    const empty = page.getByText('Không có sự kiện nào cần duyệt.')
    const list = page.locator('.review-scroll button')
    await expect(list.first().or(empty)).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('chọn một sự kiện trong hàng đợi thì hiện chi tiết', async ({ page, request }, testInfo) => {
    const watch = watchPage(page)

    // Tạo sẵn một sự kiện do nông dân được gán ghi, để hàng đợi không rỗng
    // phụ thuộc vào dữ liệu còn lại từ các test khác.
    await loginViaApi({ request }, ENGINEER)
    const gh = await apiCreateGreenhouse({ request })
    const variety = await apiCreateVariety({ request })
    const batch = await apiCreateBatch({ request }, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-09-05',
    })
    await apiAssignWorkers({ request }, batch.id, [await userIdByEmail({ request }, FARMER.email)])
    await loginViaApi({ request }, FARMER)
    await apiCreateEvent({ request }, batch.id, 'NOTE', {
      text: 'Sự kiện chờ duyệt Playwright',
    })

    await page.goto('/events/review')

    const first = page.locator('.review-scroll button').first()
    await expect(first).toBeVisible()

    await first.click()
    await expect(page.getByText('Chọn một sự kiện để xem chi tiết.')).toBeHidden()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('đổi bộ lọc trạng thái sang tất cả', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/events/review')

    await page.selectOption('#review-status', '')
    await expect(page.locator('#review-status')).toHaveValue('')
    await expect(page.getByRole('heading', { name: 'Duyệt nhật ký' })).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })
})
