import { expect, test } from '@playwright/test'
import { watchPage } from './helpers'

const VALID_CODE = 'UZp9keyd9cTLEKudwMNbNrgH'

test.describe('Truy xuất công khai — đầy đủ chức năng', () => {
  test('nút tra cứu bị vô hiệu khi chưa nhập mã', async ({ page }) => {
    await page.goto('/trace')
    await expect(page.getByRole('button', { name: 'Tra cứu' })).toBeDisabled()
    await page.getByPlaceholder('Nhập mã lô hoặc mã tem (VD: DL-NM01-141126)...').fill('X')
    await expect(page.getByRole('button', { name: 'Tra cứu' })).toBeEnabled()
  })

  test('tra cứu mã hợp lệ: hiển thị lô, hành trình, blockchain', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/trace')
    await page.getByPlaceholder('Nhập mã lô hoặc mã tem (VD: DL-NM01-141126)...').fill(VALID_CODE)
    await page.getByRole('button', { name: 'Tra cứu' }).click()

    await expect(page.getByText('Mã lô:')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByRole('heading', { name: 'Hành Trình Sinh Trưởng' })).toBeVisible()
    await expect(page.getByText('Xác thực dữ liệu Blockchain')).toBeVisible()
    await expect(page.getByText(/Khớp 100%|UNAVAILABLE|Đang cập nhật|EXPIRED/).first()).toBeVisible()

    expect(watch.serverErrors).toEqual([])
  })

  test('mở và đóng modal giấy chứng nhận', async ({ page }) => {
    await page.goto(`/t/${VALID_CODE}`)
    await expect(page.getByText('Mã lô:')).toBeVisible({ timeout: 15_000 })

    await page.locator('.vietgap-cert-row').click()
    await expect(page.getByRole('heading', { name: 'Giấy chứng nhận VietGAP' })).toBeVisible()
    await page.getByRole('button', { name: '✕' }).click()
    await expect(page.getByRole('heading', { name: 'Giấy chứng nhận VietGAP' })).toBeHidden()
  })

  test('thu gọn / mở rộng khối blockchain', async ({ page }) => {
    await page.goto(`/t/${VALID_CODE}`)
    await expect(page.getByText('Mã lô:')).toBeVisible({ timeout: 15_000 })

    const header = page.getByText('Xác thực dữ liệu Blockchain')
    const body = page.getByText('Đã xác thực nguồn gốc').or(page.getByText('Nguồn gốc chuẩn EcoFarm'))
    await expect(body.first()).toBeVisible()
    await header.click()
    await page.waitForTimeout(500)
    await header.click()
    await expect(body.first()).toBeVisible()
  })

  test('mã không tồn tại: hiện lỗi và nút thử lại', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/trace')
    await page.getByPlaceholder('Nhập mã lô hoặc mã tem (VD: DL-NM01-141126)...').fill('MA-KHONG-TON-TAI')
    await page.getByRole('button', { name: 'Tra cứu' }).click()

    await expect(page.locator('.error-banner')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByRole('button', { name: 'Thử lại' })).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('route rút gọn /t/:code tự động tra cứu', async ({ page }) => {
    await page.goto(`/t/${VALID_CODE}`)
    await expect(page.getByText('Mã lô:')).toBeVisible({ timeout: 15_000 })
  })
})
