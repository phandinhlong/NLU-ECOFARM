import { expect, test } from '@playwright/test'
import { BACKEND, watchPage } from './helpers'

/** Mã QR hợp lệ có sẵn trong dữ liệu seed của backend. */
const VALID_CODE = 'UZp9keyd9cTLEKudwMNbNrgH'

test.describe('Truy xuất nguồn gốc (public)', () => {
  test('tra cứu mã hợp lệ hiển thị thông tin lô', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/trace')

    await page.getByPlaceholder('Nhập mã lô hoặc mã tem (VD: DL-NM01-141126)...').fill(VALID_CODE)
    await page.getByRole('button', { name: 'Tra cứu' }).click()

    await expect(page.getByText('Mã lô:')).toBeVisible({ timeout: 15_000 })
    expect(watch.serverErrors).toEqual([])
  })

  test('tra cứu mã không tồn tại hiển thị thông báo lỗi', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/trace')

    await page.getByPlaceholder('Nhập mã lô hoặc mã tem (VD: DL-NM01-141126)...').fill('MA-KHONG-TON-TAI')
    await page.getByRole('button', { name: 'Tra cứu' }).click()

    await expect(page.locator('.error-banner')).toBeVisible({ timeout: 15_000 })
    expect(watch.serverErrors).toEqual([])
  })

  test('API public trace trả đúng dữ liệu cho mã hợp lệ', async ({ request }) => {
    const res = await request.get(`${BACKEND}/api/v1/block-chain/public/trace/${VALID_CODE}`)
    expect(res.status()).toBe(200)
    const body = await res.json()
    expect(JSON.stringify(body)).toContain('batchCode')
  })
})
