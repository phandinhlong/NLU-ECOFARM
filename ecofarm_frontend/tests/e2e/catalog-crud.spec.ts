import { expect, test } from '@playwright/test'
import { ENGINEER, attachClientErrors, loginViaApi, settleModal, uniq, watchPage } from './helpers'

test.describe('CRUD nhà màng', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('tạo → sửa → xóa nhà màng', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    const code = uniq('GH')
    await page.goto('/greenhouses')
    await expect(page.getByRole('heading', { name: 'Quản lý nhà màng' })).toBeVisible()

    // Tạo
    await page.getByRole('button', { name: '+ Thêm nhà màng' }).click()
    const dialog = page.getByRole('dialog')
    await settleModal(dialog)
    await dialog.locator('#gh-code').fill(code)
    await dialog.locator('#gh-name').fill(`Nhà màng ${code}`)
    await dialog.locator('#gh-area').fill('1500')
    await dialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(dialog).toBeHidden()
    await expect(page.getByRole('cell', { name: code, exact: true })).toBeVisible()

    // Sửa
    const row = page.getByRole('row', { name: new RegExp(code) })
    await row.getByRole('button', { name: 'Sửa' }).click()
    const editDialog = page.getByRole('dialog')
    await settleModal(editDialog)
    await editDialog.locator('#gh-name').fill(`Nhà màng đã sửa ${code}`)
    await editDialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(editDialog).toBeHidden()
    await expect(page.getByText(`Nhà màng đã sửa ${code}`)).toBeVisible()

    // Xóa
    await row.getByRole('button', { name: 'Xóa' }).click()
    const deleteDialog = page.getByRole('dialog')
    await expect(deleteDialog.getByText(code)).toBeVisible()
    await deleteDialog.getByRole('button', { name: 'Xóa', exact: true }).click()
    await expect(deleteDialog).toBeHidden()
    await expect(page.getByRole('cell', { name: code, exact: true })).toHaveCount(0)

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('bỏ trống mã và tên thì hiện lỗi đọc được (không phải [object Object])', async ({ page }) => {
    await page.goto('/greenhouses')
    await page.getByRole('button', { name: '+ Thêm nhà màng' }).click()
    const dialog = page.getByRole('dialog')
    await settleModal(dialog)
    await dialog.getByRole('button', { name: 'Lưu' }).click()
    const alert = dialog.locator('.alert-danger')
    await expect(alert).toBeVisible({ timeout: 15_000 })
    // Backend trả { details: {...} } — UI phải hiển thị nội dung validate, không phải "[object Object]".
    await expect(alert).toContainText('code')
    await expect(alert).not.toContainText('[object Object]')
  })

  test('tìm kiếm và đặt lại bộ lọc', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/greenhouses')
    await page.fill('#gh-search', 'NM')
    await page.getByRole('button', { name: 'Lọc dữ liệu' }).click()
    await expect(page.getByRole('table')).toBeVisible()
    await page.getByRole('button', { name: 'Đặt lại' }).click()
    await expect(page.locator('#gh-search')).toHaveValue('')
    expect(watch.serverErrors).toEqual([])
  })
})

test.describe('CRUD giống dưa', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('tạo → sửa → xóa giống dưa', async ({ page }) => {
    const watch = watchPage(page)
    const code = uniq('VAR')
    await page.goto('/varieties')
    await expect(page.getByRole('heading', { name: 'Quản lý giống dưa' })).toBeVisible()

    await page.getByRole('button', { name: '+ Thêm giống' }).click()
    const dialog = page.getByRole('dialog')
    await settleModal(dialog)
    await dialog.locator('#v-code').fill(code)
    await dialog.locator('#v-name').fill(`Giống ${code}`)
    await dialog.locator('#v-days').fill('45')
    await dialog.locator('#v-isolation').fill('15')
    await dialog.locator('#v-brix').fill('13.5')
    await dialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(dialog).toBeHidden()
    await expect(page.getByRole('cell', { name: code, exact: true })).toBeVisible()

    const row = page.getByRole('row', { name: new RegExp(code) })
    await row.getByRole('button', { name: 'Sửa' }).click()
    const editDialog = page.getByRole('dialog')
    await settleModal(editDialog)
    await editDialog.locator('#v-name').fill(`Giống đã sửa ${code}`)
    await editDialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(editDialog).toBeHidden()
    await expect(page.getByText(`Giống đã sửa ${code}`)).toBeVisible()

    await row.getByRole('button', { name: 'Xóa' }).click()
    const deleteDialog = page.getByRole('dialog')
    await deleteDialog.getByRole('button', { name: 'Xóa', exact: true }).click()
    await expect(deleteDialog).toBeHidden()
    await expect(page.getByRole('cell', { name: code, exact: true })).toHaveCount(0)

    expect(watch.serverErrors).toEqual([])
  })

  test('tìm kiếm giống theo mã', async ({ page }) => {
    await page.goto('/varieties')
    await page.fill('#v-search', 'Honey')
    await page.getByRole('button', { name: 'Lọc dữ liệu' }).click()
    await expect(page.getByRole('table')).toBeVisible()
    await page.getByRole('button', { name: 'Đặt lại' }).click()
    await expect(page.locator('#v-search')).toHaveValue('')
  })
})

test.describe('CRUD chứng nhận', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('tạo và sửa chứng nhận', async ({ page }) => {
    const watch = watchPage(page)
    const certNo = uniq('CERT')
    await page.goto('/certificates')
    await expect(page.getByRole('heading', { name: 'Quản lý chứng nhận' })).toBeVisible()

    await page.getByRole('button', { name: '+ Thêm chứng nhận' }).click()
    const dialog = page.getByRole('dialog')
    await settleModal(dialog)
    await dialog.locator('#cert-greenhouse').selectOption({ index: 1 })
    await dialog.locator('#cert-type').selectOption('VIETGAP')
    await dialog.locator('#cert-no').fill(certNo)
    await dialog.locator('#cert-from').fill('2026-01-01')
    await dialog.locator('#cert-to').fill('2027-01-01')
    await dialog.locator('#cert-file').fill('certs/playwright.pdf')
    await dialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(dialog).toBeHidden()
    await expect(page.getByRole('cell', { name: certNo, exact: true })).toBeVisible()

    const row = page.getByRole('row', { name: new RegExp(certNo) })
    await row.getByRole('button', { name: 'Sửa' }).click()
    const editDialog = page.getByRole('dialog')
    await settleModal(editDialog)
    await editDialog.locator('#cert-file').fill('certs/playwright-updated.pdf')
    await editDialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(editDialog).toBeHidden()
    // Dòng chứng nhận có thể hiển thị tệp ở cả ô chính và tooltip → scope theo dòng vừa sửa.
    await expect(
      page.getByRole('row', { name: new RegExp(certNo) }).getByText('certs/playwright-updated.pdf').first(),
    ).toBeVisible()

    expect(watch.serverErrors).toEqual([])
  })

  test('lọc theo thời hạn sắp hết hạn', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/certificates')
    await page.selectOption('#c-expiring', '30')
    await expect(page.getByRole('table')).toBeVisible()
    await page.getByRole('button', { name: 'Đặt lại' }).click()
    expect(watch.serverErrors).toEqual([])
  })
})
