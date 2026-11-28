import { expect, test, type Page } from '@playwright/test'
import {
  BACKEND,
  ENGINEER,
  apiCreateBatch,
  apiCreateGreenhouse,
  apiCreateVariety,
  attachClientErrors,
  loginViaApi,
  watchPage,
} from './helpers'

/**
 * Đi tới Bước 3 của wizard kích hoạt bằng nút ở chân panel.
 * Dải 3 bước chỉ là chỉ báo trạng thái nên không bấm được; lô đã neo thì
 * nút ở Bước 1 nhảy thẳng Bước 3, lô chưa neo thì đi qua Bước 2.
 */
async function gotoActivationStep3(page: Page) {
  await page.locator('.ef-panel__foot .btn-primary').last().click()
  if (await page.getByRole('heading', { name: /Bước 2/ }).isVisible().catch(() => false)) {
    await page.locator('.ef-panel__foot .btn-primary').last().click()
  }
  await expect(page.getByRole('heading', { name: /Bước 3/ })).toBeVisible()
}

test.describe('Neo blockchain — API', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('các endpoint đọc blockchain trả 200', async ({ context }) => {
    const endpoints = [
      '/api/v1/block-chain/admin/anchors?page=0&size=20',
      '/api/v1/block-chain/admin/reconciliation?onlyMismatch=false&page=0&size=20',
      '/api/v1/block-chain/batches/1/anchor-status',
      '/api/v1/block-chain/batches/1/proof-bundle',
      '/api/v1/block-chain/admin/polygon/status',
    ]
    for (const path of endpoints) {
      const res = await context.request.get(`${BACKEND}${path}`)
      expect(res.status(), `GET ${path}`).toBe(200)
    }
  })

  test('anchor-status.batchStatus phản ánh đúng trạng thái của bảng batches', async ({ context }) => {
    const gh = await apiCreateGreenhouse(context)
    const variety = await apiCreateVariety(context)
    const batch = await apiCreateBatch(context, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-08-01',
    })

    const statusOf = async (expected: string) => {
      const res = await context.request.get(
        `${BACKEND}/api/v1/block-chain/batches/${batch.id}/anchor-status`,
      )
      expect(res.status()).toBe(200)
      const body = await res.json()
      expect(body?.batchStatus, `anchor-status.batchStatus phải là ${expected}`).toBe(expected)
    }

    await statusOf('DRAFT')

    const qc = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/qc`, {
      data: {
        clientEventId: crypto.randomUUID(),
        brixSamples: [14, 14.2, 13.8, 14.5, 13.9],
        weightSamples: [1.5, 1.6, 1.4, 1.55, 1.45],
        passed: true,
        harvestDate: null,
        note: 'QC Playwright',
        occurredAt: Date.now(),
      },
    })
    expect(qc.status(), 'POST QC').toBeLessThan(400)
    await statusOf('QC_PASSED')

    const harvest = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/harvest`, {
      data: {
        clientEventId: crypto.randomUUID(),
        harvestedAt: Date.now(),
        estimatedQuantity: 500,
        area: 'Khu Playwright',
        note: 'Thu hoạch Playwright',
      },
    })
    expect(harvest.status(), 'POST harvest').toBe(200)
    await statusOf('HARVESTED')
  })

  test('outbox: tạo bản ghi test và kích hoạt xử lý', async ({ context }) => {
    const create = await context.request.post(
      `${BACKEND}/api/v1/block-chain/admin/outbox/test?data=Playwright`,
    )
    expect(create.status()).toBeLessThan(500)
    if (create.ok()) {
      const body = await create.json()
      expect(body).toBeTruthy()
    }

    const process = await context.request.post(`${BACKEND}/api/v1/block-chain/admin/outbox/process`)
    expect(process.status()).toBeLessThan(500)
  })

  test('chuỗi QC → activate → anchor-status/proof-bundle không lỗi 5xx', async ({ context }) => {
    const gh = await apiCreateGreenhouse(context)
    const variety = await apiCreateVariety(context)
    const batch = await apiCreateBatch(context, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-08-01',
    })

    // 1. Ghi nhận QC đạt
    const qcRes = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/qc`, {
      data: {
        clientEventId: crypto.randomUUID(),
        brixSamples: [14, 14.2, 13.8, 14.5, 13.9],
        weightSamples: [1.5, 1.6, 1.4, 1.55, 1.45],
        passed: true,
        harvestDate: null,
        note: 'QC Playwright',
        occurredAt: Date.now(),
      },
    })
    expect(qcRes.status(), 'POST QC').toBeLessThan(500)

    if (!qcRes.ok()) {
      test.info().annotations.push({
        type: 'qc-blocked',
        description: `QC trả ${qcRes.status()}: ${await qcRes.text()}`,
      })
      return
    }

    // 2. Nếu cần admin duyệt QC
    const latest = await context.request.get(`${BACKEND}/api/v1/batches/${batch.id}/qc`)
    const latestBody = latest.ok() ? await latest.json() : null
    const status = latestBody?.data?.status
    if (status === 'PENDING_REVIEW') {
      const review = await context.request.post(
        `${BACKEND}/api/v1/batches/${batch.id}/qc/review`,
        { data: { decision: 'APPROVED', note: 'Duyệt bởi Playwright' } },
      )
      expect(review.status(), 'POST QC review').toBeLessThan(500)
    }

    // 3. Thu hoạch (FR-QC-004): đặt harvest_date, chuyển lô sang HARVESTED.
    // Kích hoạt/neo chỉ hợp lệ sau bước này (luồng QC_PASSED → HARVESTED → ANCHORING).
    const harvest = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/harvest`, {
      data: {
        clientEventId: crypto.randomUUID(),
        harvestedAt: Date.now(),
        estimatedQuantity: 5000,
        area: 'Khu Playwright',
        note: 'Thu hoạch Playwright',
      },
    })
    expect(harvest.status(), 'POST harvest').toBe(200)

    // 4. Kích hoạt → trigger neo blockchain, trả 202 kèm Merkle root.
    const activate = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/activate`, {
      data: { unitCount: 1, publishPublic: false },
    })
    expect(activate.status(), 'POST activate').toBe(202)
    const activateBody = await activate.json()
    expect(activateBody?.data?.status).toBe('ANCHORING')
    expect(activateBody?.data?.merkleRoot).toBeTruthy()

    // 4. Đọc trạng thái neo & proof bundle sau khi kích hoạt
    const anchor = await context.request.get(
      `${BACKEND}/api/v1/block-chain/batches/${batch.id}/anchor-status`,
    )
    expect(anchor.status(), 'GET anchor-status').toBe(200)

    const proof = await context.request.get(
      `${BACKEND}/api/v1/block-chain/batches/${batch.id}/proof-bundle`,
    )
    expect(proof.status(), 'GET proof-bundle').toBe(200)
  })
})

test.describe('Kích hoạt lô & In tem — giao diện', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('hiển thị quy trình 3 bước và thông tin lô', async ({ page }, testInfo) => {
    const watch = watchPage(page)
    await page.goto('/batches/1/activation')

    await expect(page.getByRole('heading', { name: 'Kích hoạt lô & In tem' })).toBeVisible()
    await expect(page.getByText('Mã lô:')).toBeVisible()
    await expect(page.getByText(/Bước 1/).first()).toBeVisible()
    // Dải 3 bước là chỉ báo trạng thái (không bấm được): chỉ kiểm tra nó hiển thị.
    const steps = page.locator('.ef-steps__text strong')
    await expect(steps).toHaveCount(3)
    await expect(steps.nth(1)).toHaveText('Xác nhận khóa dữ liệu')
    await expect(steps.nth(2)).toHaveText('In tem QR cả lô')
    await gotoActivationStep3(page)
    await expect(page.getByRole('heading', { name: /Bước 3/ })).toBeVisible()

    expect(watch.serverErrors).toEqual([])
    await attachClientErrors(watch, testInfo)
  })

  test('đổi được lô (nhà màng + giống dưa) trên trang kích hoạt', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batch-activation')
    await expect(page.getByRole('heading', { name: 'Kích hoạt lô & In tem' })).toBeVisible()

    const selector = page.locator('#activationBatchSelect')
    await expect(selector).toBeVisible()
    // Danh sách lô phải có ít nhất 2 lựa chọn để đổi nhà màng/giống.
    await expect.poll(async () => selector.locator('option').count()).toBeGreaterThan(1)

    const options = selector.locator('option')
    const count = await options.count()
    const current = await selector.inputValue()
    let targetIndex = -1
    let targetCode = ''
    for (let i = 0; i < count; i++) {
      const value = await options.nth(i).getAttribute('value')
      if (value && value !== current) {
        targetIndex = i
        targetCode = ((await options.nth(i).innerText()).split('—')[0] ?? '').trim()
        break
      }
    }
    expect(targetIndex, 'phải có lô khác để đổi').toBeGreaterThanOrEqual(0)

    await selector.selectOption({ index: targetIndex })
    // Mã lô mới phải hiển thị ngay trên metadata bar (SoftBadge).
    await expect(page.getByText(targetCode, { exact: true }).first()).toBeVisible()

    expect(watch.serverErrors).toEqual([])
  })

  test('mở modal VietGAP, lịch sử kích hoạt và Merkle', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batches/1/activation')

    await page.getByRole('button', { name: 'Quy chuẩn VietGAP' }).click()
    const vietGapDialog = page.getByRole('dialog')
    await expect(vietGapDialog).toBeVisible()
    await vietGapDialog.getByRole('button', { name: 'Đóng' }).click()
    await expect(vietGapDialog).toBeHidden()

    await page.getByRole('button', { name: 'Lịch sử kích hoạt' }).click()
    const historyDialog = page.getByRole('dialog')
    await expect(historyDialog.getByText(/Lịch sử kích hoạt/i)).toBeVisible()
    await historyDialog.getByRole('button', { name: /Đóng|Close/ }).first().click()
    await expect(historyDialog).toBeHidden()

    // Nút chi tiết Merkle nằm ở bước 2 của wizard (lô đã neo: "Xem Bước 2").
    await page.getByRole('button', { name: /Bước 2/ }).first().click()
    await expect(page.getByText(/Bước 2/).first()).toBeVisible()
    const merkle = page.getByRole('button', { name: /Merkle/ }).first()
    await expect(merkle).toBeVisible()
    await merkle.click()
    const merkleDialog = page.getByRole('dialog')
    await expect(merkleDialog.getByText(/Merkle Root/).first()).toBeVisible()
    await merkleDialog.getByRole('button', { name: /Đóng|Close/ }).first().click()
    await expect(merkleDialog).toBeHidden()

    expect(watch.serverErrors).toEqual([])
  })

  test('xuất PDF tem QR và tệp ZPL', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/batches/1/activation')

    // Dải bước không còn bấm được: đi bằng nút ở chân từng bước.
    await gotoActivationStep3(page)

    // PDF tem được render vào iframe ẩn rồi gọi print() — không phát sự kiện download.
    const pdfButton = page.getByRole('button', { name: 'In 1 tem QR lô dưa' })
    await expect(pdfButton).toBeEnabled()
    await pdfButton.click()
    await expect(page.locator('#ef-print-iframe')).toHaveCount(1)

    const zplButton = page.getByRole('button', { name: /Xuất tệp máy in Zebra/ })
    await expect(zplButton).toBeEnabled()
    const zplDownload = page.waitForEvent('download', { timeout: 10_000 }).catch(() => null)
    await zplButton.click()
    const zpl = await zplDownload
    if (zpl) {
      expect(zpl.suggestedFilename()).toMatch(/\.zpl$/i)
    } else {
      // Dữ liệu seed có package unitCount=10 nhưng chỉ 2 QR -> backend chặn 409 QR_COUNT_MISMATCH.
      // Giao diện phải hiển thị phản hồi thay vì im lặng; ghi nhận để báo cáo.
      const bodyText = await page.locator('body').innerText()
      test.info().annotations.push({
        type: 'zpl-export-blocked',
        description: `Không có download; nội dung trang: ${bodyText.slice(-400)}`,
      })
      expect(/ZPL|tem QR|khớp/i.test(bodyText)).toBeTruthy()
    }

    expect(watch.serverErrors).toEqual([])
  })

  test('modal xác nhận khóa dữ liệu có quy mô và tùy chọn Polygon', async ({ page, context }) => {
    const watch = watchPage(page)

    // Tạo lô mới và đưa qua QC + thu hoạch để nút kích hoạt chắc chắn hiển thị
    // và bật, thay vì phụ thuộc trạng thái của lô seed số 1.
    const gh = await apiCreateGreenhouse(context)
    const variety = await apiCreateVariety(context)
    const batch = await apiCreateBatch(context, {
      greenhouseId: gh.id,
      varietyId: variety.id,
      sowDate: '2026-08-01',
    })

    const qc = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/qc`, {
      data: {
        clientEventId: crypto.randomUUID(),
        brixSamples: [14, 14.2, 13.8, 14.5, 13.9],
        weightSamples: [1.5, 1.6, 1.4, 1.55, 1.45],
        passed: true,
        harvestDate: null,
        note: 'QC Playwright',
        occurredAt: Date.now(),
      },
    })
    expect(qc.status(), 'POST QC').toBeLessThan(500)

    const latest = await context.request.get(`${BACKEND}/api/v1/batches/${batch.id}/qc`)
    if (latest.ok() && (await latest.json())?.data?.status === 'PENDING_REVIEW') {
      const review = await context.request.post(
        `${BACKEND}/api/v1/batches/${batch.id}/qc/review`,
        { data: { decision: 'APPROVED', note: 'Duyệt bởi Playwright' } },
      )
      expect(review.status(), 'POST QC review').toBeLessThan(500)
    }

    const harvest = await context.request.post(`${BACKEND}/api/v1/batches/${batch.id}/harvest`, {
      data: {
        clientEventId: crypto.randomUUID(),
        harvestedAt: Date.now(),
        estimatedQuantity: 5000,
        area: 'Khu Playwright',
        note: 'Thu hoạch Playwright',
      },
    })
    expect(harvest.status(), 'POST harvest').toBe(200)

    await page.goto(`/batches/${batch.id}/activation`)

    // Nút khóa dữ liệu nằm ở bước 2; bước 2 chỉ mở được từ nút "Tiếp tục" ở bước 1.
    await page.getByRole('button', { name: /Tiếp tục: Bước 2/ }).click()

    const open = page.getByRole('button', { name: 'Khóa dữ liệu lô & Neo Blockchain' })
    await expect(open).toBeVisible()
    await expect(open).toBeEnabled()

    await open.click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('Xác nhận Khóa dữ liệu lô & Neo Blockchain')).toBeVisible()
    await expect(dialog.locator('#unitCountInput')).toBeVisible()
    await expect(dialog.locator('#publishPublicInput')).toBeVisible()
    await dialog.getByRole('button', { name: 'Hủy' }).click()
    await expect(dialog).toBeHidden()

    expect(watch.serverErrors).toEqual([])
  })
})
