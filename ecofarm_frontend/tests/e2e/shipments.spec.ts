import { expect, test, type Page } from '@playwright/test'
import {
  ENGINEER,
  apiCreateShipment,
  apiFindBatchByStatus,
  attachClientErrors,
  loginViaApi,
  settleModal,
  uniq,
  watchPage,
} from './helpers'

/** Bảng trên desktop/tablet, card trên mobile — cùng một dòng dữ liệu. */
const shipmentRow = (page: Page, text: string) =>
  page.locator('tr:visible, .ef-mcard:visible').filter({ hasText: text }).first()

test.describe('Phiếu xuất kho', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('huỷ phiếu phải qua modal xác nhận', async ({ page, context }, testInfo) => {
    const watch = watchPage(page)
    const batch = await apiFindBatchByStatus(context, 'ACTIVE')
    const shipment = await apiCreateShipment(context, batch.id, uniq('HUY'))

    await page.goto('/shipments')
    await expect(page.getByRole('heading', { name: 'Quản lý phiếu xuất kho' })).toBeVisible()

    const row = shipmentRow(page, `#${shipment.id}`)
    await expect(row).toBeVisible()

    // Mở modal rồi bỏ qua: phiếu phải giữ nguyên PENDING.
    await row.getByRole('button', { name: 'Huỷ', exact: true }).click()
    const dialog = page.getByRole('dialog')
    await settleModal(dialog)
    await expect(dialog.getByText(`#${shipment.id}`)).toBeVisible()
    await expect(dialog).toContainText(shipment.destination)
    await dialog.getByRole('button', { name: 'Không huỷ' }).click()
    await expect(dialog).toBeHidden()
    await expect(row.getByText('Chờ xuất kho')).toBeVisible()

    // Mở lại và xác nhận huỷ.
    await row.getByRole('button', { name: 'Huỷ', exact: true }).click()
    await settleModal(dialog)
    await dialog.getByRole('button', { name: 'Huỷ phiếu' }).click()
    await expect(dialog).toBeHidden()
    await expect(row.getByText('Đã huỷ')).toBeVisible({ timeout: 15_000 })

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('tạo phiếu qua UI → xuất kho → xác nhận nhận hàng', async ({ page, context }, testInfo) => {
    const watch = watchPage(page)
    const batch = await apiFindBatchByStatus(context, 'SHIPPED')
    const destination = uniq('KHO')
    const plate = `51B-${Date.now().toString().slice(-5)}`

    await page.goto('/shipments')
    await expect(page.getByRole('heading', { name: 'Quản lý phiếu xuất kho' })).toBeVisible()

    await page.getByRole('button', { name: /Tạo phiếu xuất kho/ }).first().click()
    const dialog = page.getByRole('dialog')
    await settleModal(dialog)
    await dialog.locator('#shipment-batch').selectOption(String(batch.id))
    await dialog.locator('#shipment-destination').fill(destination)
    await dialog.locator('#shipment-plate').fill(plate)
    await dialog.getByRole('button', { name: 'Lưu phiếu' }).click()
    await expect(dialog).toBeHidden()

    const row = shipmentRow(page, destination)
    await expect(row).toBeVisible({ timeout: 15_000 })
    await expect(row.getByText('Chờ xuất kho')).toBeVisible()

    await row.getByRole('button', { name: 'Xuất kho', exact: true }).click()
    await expect(row.getByText('Đã xuất kho')).toBeVisible({ timeout: 15_000 })

    await row.getByRole('button', { name: 'Xác nhận nhận hàng' }).click()
    await expect(row.getByText('Đã nhận hàng')).toBeVisible({ timeout: 15_000 })

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })
})
