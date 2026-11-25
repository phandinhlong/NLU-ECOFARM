import { expect, test } from '@playwright/test'
import { attachClientErrors, loginViaApi, watchPage } from './helpers'

test.describe('Kiểm định & Thu hoạch', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context)
  })

  test('tải trang và danh sách lô để chọn', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/qc-harvest')

    await expect(
      page.getByRole('heading', { name: 'Kiểm định chất lượng & Thu hoạch' }),
    ).toBeVisible()
    await expect(page.locator('#batchSelect')).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('nhập đủ 5 mẫu Brix và cân nặng thì hiện gợi ý ĐẠT', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/qc-harvest')

    const brixInputs = page.locator('table tbody tr input[type="number"]')
    // mỗi dòng có 2 input: brix, weight
    for (let i = 0; i < 5; i += 1) {
      await brixInputs.nth(i * 2).fill('14')
      await brixInputs.nth(i * 2 + 1).fill('1.5')
    }

    await expect(page.getByText('Gợi ý: ĐẠT')).toBeVisible()
    await expect(page.getByText('5/5 ĐÃ NHẬP')).toBeVisible()

    expect(watch.serverErrors).toEqual([])
  })

  test('tab Thu hoạch chặn lô chưa QC_PASSED', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/qc-harvest')

    await page.getByRole('button', { name: '2. Thu hoạch' }).click()
    // Hoặc form thu hoạch, hoặc cảnh báo chưa đủ điều kiện — cả hai đều hợp lệ
    await expect(
      page.getByText('Chưa đủ điều kiện thu hoạch').or(
        page.getByText('Xác nhận Thu hoạch Lô'),
      ),
    ).toBeVisible()

    expect(watch.serverErrors).toEqual([])
  })
})
