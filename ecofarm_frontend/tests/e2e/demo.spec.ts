import { expect, test } from '@playwright/test'
import { ADMIN, clickNav, firstBatchLink, loginViaApi, watchPage } from './helpers'

/**
 * Kịch bản demo liên tục cho video báo cáo.
 * Chạy DUY NHẤT test này để cửa sổ không đóng/mở giữa các cảnh:
 *
 *   PW_VIDEO=1 PW_FULLSCREEN=1 PW_SLOWMO=1000 npx playwright test tests/e2e/demo.spec.ts --headed
 *
 * Video được lưu tại test-results/<ten-test>/video.webm sau khi test kết thúc.
 */
test('DEMO toàn bộ giao diện EcoFarm', async ({ page, context }) => {
  test.setTimeout(600_000)
  const watch = watchPage(page)
  const pause = (ms = 2500) => page.waitForTimeout(ms)

  // 1. Đăng nhập qua API rồi vào Tổng quan
  await loginViaApi(context)
  await page.goto('/dashboard')
  await expect(page.getByRole('heading', { name: 'Tổng quan hệ thống EcoFarm' })).toBeVisible()
  await pause(3500)

  // 2. Nhà màng: danh sách + mở modal thêm mới
  await clickNav(page, 'Nhà màng')
  await expect(page.getByRole('heading', { name: 'Quản lý nhà màng' })).toBeVisible()
  await pause(2500)
  await page.getByRole('button', { name: '+ Thêm nhà màng' }).click()
  await expect(page.locator('#gh-code')).toBeVisible()
  await pause(3000)
  await page.getByRole('button', { name: 'Hủy' }).click()
  await pause(1500)

  // 3. Giống dưa
  await clickNav(page, 'Giống dưa')
  await expect(page.getByRole('heading', { name: 'Quản lý giống dưa' })).toBeVisible()
  await pause(2500)

  // 4. Chứng nhận
  await clickNav(page, 'Chứng nhận VietGAP')
  await expect(page.getByRole('heading', { name: 'Quản lý chứng nhận' })).toBeVisible()
  await pause(2500)

  // 5. Danh sách lô + lọc theo trạng thái
  await clickNav(page, 'Quản lý lô dưa')
  await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()
  await pause(2500)
  await page.getByRole('button', { name: 'Bộ lọc nâng cao' }).click()
  await page.getByRole('combobox').nth(1).selectOption({ index: 1 })
  await page.getByRole('button', { name: 'Lọc dữ liệu', exact: true }).last().click()
  await pause(2500)
  await page.getByRole('button', { name: 'Đặt lại' }).first().click()
  await pause(1500)

  // 6. Chi tiết lô — ghi lại lỗi 403 hiện trên giao diện
  const batchLink = firstBatchLink(page)
  await expect(batchLink).toBeVisible()
  await batchLink.click()
  await expect(page).toHaveURL(/\/batches\/\d+/)
  await pause(6000) // giữ màn hình lỗi để quay

  // 7. Duyệt nhật ký
  await clickNav(page, 'Duyệt nhật ký')
  await expect(page.getByRole('heading', { name: 'Duyệt nhật ký' })).toBeVisible()
  await pause(3000)

  // 8. Kiểm định & Thu hoạch: nhập 5 mẫu để hiện gợi ý ĐẠT
  await clickNav(page, 'Kiểm định & Thu hoạch')
  await expect(page.getByRole('heading', { name: 'Kiểm định chất lượng & Thu hoạch' })).toBeVisible()
  await pause(2000)

  const sampleInputs = page.locator('table tbody tr input[type="number"]')
  for (let i = 0; i < 5; i += 1) {
    await sampleInputs.nth(i * 2).fill('14')
    await sampleInputs.nth(i * 2 + 1).fill('1.5')
    await pause(400)
  }
  await expect(page.getByText('Gợi ý: ĐẠT')).toBeVisible()
  await pause(3500)

  // 9. Kích hoạt lô & In tem + modal VietGAP
  await clickNav(page, 'Kích hoạt lô & In tem')
  await expect(page.getByRole('heading', { name: 'Kích hoạt lô & In tem' })).toBeVisible()
  await pause(2500)
  await page.getByRole('button', { name: 'Quy chuẩn VietGAP' }).click()
  await expect(page.getByRole('dialog')).toBeVisible()
  await pause(3000)
  await page.keyboard.press('Escape')
  await pause(1200)

  // 10. Tra cứu công khai
  await page.goto('/trace')
  await pause(1500)
  await page
    .getByPlaceholder('Nhập mã lô hoặc mã tem (VD: DL-NM01-141126)...')
    .fill('UZp9keyd9cTLEKudwMNbNrgH')
  await page.getByRole('button', { name: 'Tra cứu' }).click()
  await expect(page.getByText('Mã lô:')).toBeVisible()
  await pause(5000)

  // 11. Ghi lại lỗi đăng nhập bằng tài khoản admin
  await page.goto('/dashboard')
  await page.getByRole('button', { name: 'Đăng xuất' }).click()
  await expect(page).toHaveURL(/\/login/)
  await pause(1500)
  await page.fill('#email', ADMIN.email)
  await page.fill('#password', ADMIN.password)
  await pause(1200)
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()
  await pause(6000) // giữ màn hình lỗi để quay

  expect(watch.serverErrors).toEqual([])
})
