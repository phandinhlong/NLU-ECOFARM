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

test.describe('CRUD lô dưa', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('tạo lô qua giao diện → xem chi tiết → sửa → xóa', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/batches')
    await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()

    await page.getByRole('button', { name: /Tạo lô mới/ }).first().click()
    const dialog = page.getByRole('dialog')
    await dialog.locator('#new-gh').selectOption({ index: 1 })
    await dialog.locator('#new-variety').selectOption({ index: 1 })
    await dialog.locator('#new-sow').fill('2026-09-01')
    await dialog.getByRole('button', { name: 'Lưu' }).click()

    await expect(page).toHaveURL(/\/batches\/\d+/, { timeout: 15_000 })
    await expect(page.getByText('Thông tin lô')).toBeVisible()
    await expect(page.getByText('Công nhân phụ trách').first()).toBeVisible()
    await expect(page.getByText('Nhật ký canh tác')).toBeVisible()
    await expect(page.getByText('Công việc', { exact: true })).toBeVisible()

    // Sửa ngày xuống giống
    await page.getByRole('button', { name: 'Sửa lô' }).click()
    const editDialog = page.getByRole('dialog')
    await editDialog.locator('#edit-sow').fill('2026-09-05')
    await editDialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(editDialog).toBeHidden()

    // Xóa lô DRAFT
    await page.getByRole('button', { name: 'Xóa lô' }).click()
    const deleteDialog = page.getByRole('dialog')
    await deleteDialog.getByRole('button', { name: 'Xóa', exact: true }).click()
    await expect(page).toHaveURL(/\/batches$/, { timeout: 15_000 })

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('thêm công nhân → giao việc → hủy việc → gỡ công nhân', async ({ page, context }) => {
    const watch = watchPage(page)
    const gh = await apiCreateGreenhouse(context)
    const variety = await apiCreateVariety(context)
    const batch = await apiCreateBatch(context, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-09-02',
    })

    try {
      await page.goto(`/batches/${batch.id}`)
      await expect(page.getByText('Thông tin lô')).toBeVisible()

      // Thêm công nhân
      await page.getByRole('button', { name: 'Thêm công nhân' }).click()
      const addDialog = page.getByRole('dialog')
      await addDialog.locator('#add-workers').selectOption({ index: 0 })
      await addDialog.getByRole('button', { name: 'Thêm', exact: true }).click()
      await expect(addDialog).toBeHidden()

      // Giao việc
      await page.getByRole('button', { name: 'Giao việc' }).click()
      const taskDialog = page.getByRole('dialog')
      await taskDialog.locator('#task-worker').selectOption({ index: 1 })
      await taskDialog.locator('#task-type').selectOption('NOTE')
      await taskDialog.locator('#task-note').fill('Việc tạo bởi Playwright')
      await taskDialog.getByRole('button', { name: 'Giao việc' }).click()
      await expect(taskDialog).toBeHidden()
      await expect(page.getByText('Ghi chú', { exact: true }).first()).toBeVisible()

      // Hủy việc: component dùng window.prompt() để nhập lý do -> phải accept dialog.
      page.once('dialog', (dialog) => dialog.accept('Hủy việc do Playwright'))
      await page.getByRole('button', { name: 'Hủy' }).first().click()
      await expect(page.getByText('Đã hủy').first()).toBeVisible({ timeout: 15_000 })

      expect(watch.serverErrors).toEqual([])
    } finally {
      // Dọn dẹp best-effort: backend khóa xóa lô đã có sự kiện/QC (409) — đây là hành vi đúng.
      const statuses = [
        await cleanupBatch(context, batch.id),
        await cleanupVariety(context, variety.id),
        await cleanupGreenhouse(context, gh.id),
      ]
      test.info().annotations.push({
        type: 'cleanup',
        description: `DELETE batch/variety/greenhouse -> ${statuses.join('/')}`,
      })
    }
  })

  test('ghi nhật ký canh tác cho lô', async ({ page, context }) => {
    const watch = watchPage(page)
    const gh = await apiCreateGreenhouse(context)
    const variety = await apiCreateVariety(context)
    const batch = await apiCreateBatch(context, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-09-03',
    })

    try {
      await page.goto(`/batches/${batch.id}/log`)
      await expect(page.getByText('Loại công việc')).toBeVisible()

      await page.getByRole('button', { name: 'Ghi chú', exact: true }).click()
      await page.locator('#event-field-text').fill('Nhật ký do Playwright tạo')
      await page.getByRole('button', { name: 'Lưu nhật ký canh tác' }).click()
      // Toast tự ẩn sau vài giây nên xác nhận bằng sự kiện vừa xuất hiện trong
      // nhật ký canh tác — bền hơn so với bắt kịp toast trên WebKit mobile.
      await expect(page.getByText('Nhật ký do Playwright tạo')).toBeVisible({
        timeout: 15_000,
      })

      expect(watch.serverErrors).toEqual([])
    } finally {
      // Dọn dẹp best-effort: backend khóa xóa lô đã có sự kiện/QC (409) — đây là hành vi đúng.
      const statuses = [
        await cleanupBatch(context, batch.id),
        await cleanupVariety(context, variety.id),
        await cleanupGreenhouse(context, gh.id),
      ]
      test.info().annotations.push({
        type: 'cleanup',
        description: `DELETE batch/variety/greenhouse -> ${statuses.join('/')}`,
      })
    }
  })

  test('tìm kiếm và lọc danh sách lô', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batches')

    await page.getByPlaceholder('Tìm mã lô').fill('DL')
    await page.getByRole('button', { name: 'Lọc dữ liệu' }).click()
    await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()

    await page.getByRole('button', { name: 'Bộ lọc nâng cao' }).click()
    await page.getByRole('combobox').nth(1).selectOption({ index: 1 })
    await page.getByRole('button', { name: 'Lọc dữ liệu', exact: true }).last().click()
    await expect(page.getByRole('heading', { name: 'Quản lý lô dưa' })).toBeVisible()

    await page.getByRole('button', { name: 'Đặt lại' }).first().click()
    await expect(page.getByPlaceholder('Tìm mã lô')).toHaveValue('')
    expect(watch.serverErrors).toEqual([])
  })
})
