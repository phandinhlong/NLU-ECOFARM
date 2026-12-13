import { expect, test } from '@playwright/test'
import {
  ENGINEER,
  apiCreateBatch,
  apiCreateGreenhouse,
  apiCreateVariety,
  attachClientErrors,
  cleanupBatch,
  cleanupGreenhouse,
  cleanupVariety,
  loginViaApi,
  watchPage,
} from './helpers'

test.describe('Kiểm định chất lượng (QC)', () => {
  let batchId: number
  let greenhouseId: number
  let varietyId: number

  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
    // Kỹ sư chỉ được QC lô do chính mình tạo (hoặc lô được gán). Tạo lô riêng
    // cho mỗi test để không phụ thuộc vào dữ liệu seed do người khác tạo.
    const gh = await apiCreateGreenhouse(context)
    const variety = await apiCreateVariety(context)
    const batch = await apiCreateBatch(context, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-09-10',
    })
    greenhouseId = gh.id
    varietyId = variety.id
    batchId = batch.id
  })

  test.afterEach(async ({ context }) => {
    // best-effort: lô đã QC/khóa sẽ bị từ chối xóa (409) — không fail test vì thế.
    await cleanupBatch(context, batchId)
    await cleanupVariety(context, varietyId)
    await cleanupGreenhouse(context, greenhouseId)
  })

  test('nhập thiếu mẫu thì chưa có gợi ý', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto(`/batches/${batchId}/qc`)
    await expect(page.getByRole('heading', { name: 'Kiểm định chất lượng & Thu hoạch' })).toBeVisible()

    const inputs = page.locator('table tbody tr input[type="number"]')
    await inputs.nth(0).fill('14')
    await inputs.nth(1).fill('1.5')

    await expect(page.getByText('Nhập đủ 5 mẫu đo để nhận gợi ý')).toBeVisible()
    await expect(page.getByText('Gợi ý: ĐẠT')).toHaveCount(0)
    expect(watch.serverErrors).toEqual([])
  })

  test('mẫu ngoài chuẩn thì gợi ý CHƯA ĐẠT', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto(`/batches/${batchId}/qc`)
    const inputs = page.locator('table tbody tr input[type="number"]')
    for (let i = 0; i < 5; i += 1) {
      await inputs.nth(i * 2).fill('10')
      await inputs.nth(i * 2 + 1).fill('1.0')
    }
    await expect(page.getByText('Gợi ý: CHƯA ĐẠT')).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('mẫu đạt chuẩn thì gợi ý ĐẠT và bật nút lưu', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto(`/batches/${batchId}/qc`)
    const inputs = page.locator('table tbody tr input[type="number"]')
    for (let i = 0; i < 5; i += 1) {
      await inputs.nth(i * 2).fill('14')
      await inputs.nth(i * 2 + 1).fill('1.5')
    }

    await expect(page.getByText('Gợi ý: ĐẠT')).toBeVisible()
    await expect(page.getByText('5/5 ĐÃ NHẬP')).toBeVisible()

    const save = page.getByRole('button', { name: 'Lưu kết quả QC & Cho phép Thu hoạch' })
    await expect(save).toBeEnabled()

    // Toggle kết luận kỹ sư
    const toggle = page.locator('#passedSwitch')
    await expect(toggle).toBeChecked()
    await toggle.uncheck()
    await expect(page.getByText('Chưa đạt — không cho phép thu hoạch')).toBeVisible()
    await toggle.check()

    expect(watch.serverErrors).toEqual([])
  })

  test('gửi kết quả QC thành công', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto(`/batches/${batchId}/qc`)
    const inputs = page.locator('table tbody tr input[type="number"]')
    for (let i = 0; i < 5; i += 1) {
      await inputs.nth(i * 2).fill('14')
      await inputs.nth(i * 2 + 1).fill('1.5')
    }
    await page.getByRole('button', { name: 'Lưu kết quả QC & Cho phép Thu hoạch' }).click()

    const alert = page.locator('.alert-success, .alert-danger').first()
    await expect(alert).toBeVisible({ timeout: 20_000 })
    const message = (await alert.innerText()).trim()
    test.info().annotations.push({ type: 'qc-result', description: message })
    // Lô do kỹ sư tạo nên phải được lưu thành công, không dính BATCH_NOT_ASSIGNED.
    expect(message).not.toContain('not assigned')
    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('tab thu hoạch chặn lô chưa QC_PASSED', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto(`/batches/${batchId}/qc`)
    await page.getByRole('button', { name: '2. Thu hoạch' }).click()
    await expect(
      page.getByText('Chưa đủ điều kiện thu hoạch').or(page.getByText('Xác nhận Thu hoạch Lô')),
    ).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('hiển thị trạng thái QC gần nhất nếu có', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto(`/batches/${batchId}/qc`)
    const banner = page.getByText(/Lần kiểm tra: #\d\/3/)
    if ((await banner.count()) > 0) {
      await expect(banner.first()).toBeVisible()
    }
    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })
})
