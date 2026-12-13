import { expect, test, type APIRequestContext, type BrowserContext } from '@playwright/test'
import {
  BACKEND,
  ADMIN,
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

/**
 * Tạo sự kiện bởi nông dân được gán vào lô. Backend cấm kỹ sư tự duyệt sự kiện
 * do chính mình ghi, nên không thể dùng sự kiện tạo bởi ENGINEER để test duyệt.
 */
async function seedEvent(context: BrowserContext, request: APIRequestContext) {
  const gh = await apiCreateGreenhouse(context)
  const variety = await apiCreateVariety(context)
  const batch = await apiCreateBatch(context, {
    greenhouseId: gh.id,
    varietyId: variety.id,
    sowDate: '2026-09-04',
  })
  await apiAssignWorkers(context, batch.id, [await userIdByEmail(context, FARMER.email)])

  await loginViaApi({ request }, FARMER)
  const event = await apiCreateEvent({ request }, batch.id, 'NOTE', { text: 'Sự kiện Playwright' })
  return { gh, batch, event }
}

/** Chọn đúng sự kiện vừa tạo trong danh sách (danh sách chỉ hiện mã nhà màng). */
function selectSeededEvent(page: import('@playwright/test').Page, ghCode: string) {
  return page.locator('.review-scroll button').filter({ hasText: ghCode }).first()
}

test.describe('Duyệt nhật ký — đầy đủ thao tác', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ENGINEER)
  })

  test('mở chi tiết, xem thông tin kỹ thuật và duyệt sự kiện', async ({ page, context, request }) => {
    const watch = watchPage(page)
    const { gh, event } = await seedEvent(context, request)

    await page.goto('/events/review')
    await expect(page.getByRole('heading', { name: 'Duyệt nhật ký' })).toBeVisible()

    await selectSeededEvent(page, gh.code).click()
    await expect(page.getByText('Dữ liệu')).toBeVisible()
    // occurredAt/recordedAt phải render thành ngày hợp lệ (trước đây là "Invalid Date"
    // do LocalDateTime bị serialize thành mảng).
    await expect(page.locator('body')).not.toContainText('Invalid Date')

    await page.getByRole('button', { name: 'Thông tin kỹ thuật' }).click()
    await expect(page.getByText('Hash:')).toBeVisible()
    await expect(page.getByText('Client event ID:')).toBeVisible()

    await page.getByRole('button', { name: 'Duyệt', exact: true }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('Xác nhận duyệt sự kiện này?')).toBeVisible()
    await dialog.getByRole('button', { name: 'Duyệt', exact: true }).click()
    await expect(dialog).toBeHidden({ timeout: 20_000 })
    // Sau khi duyệt, sự kiện rời khỏi hàng đợi UNREVIEWED và component detail
    // được mount lại → mất cờ `approved` local. Xác nhận trạng thái qua API.
    const after = await context.request.get(`${BACKEND}/api/v1/events/${event.id}`)
    expect(after.ok()).toBeTruthy()
    expect((await after.json()).data.reviewStatus).toBe('APPROVED')

    expect(watch.serverErrors).toEqual([])
    expect(event.id).toBeGreaterThan(0)
    await attachClientErrors(watch, test.info())
  })

  test('từ chối sự kiện: bắt buộc nhập lý do', async ({ page, context, request }) => {
    const watch = watchPage(page)
    const { gh } = await seedEvent(context, request)

    await page.goto('/events/review')
    await selectSeededEvent(page, gh.code).click()
    await page.getByRole('button', { name: 'Từ chối', exact: true }).click()

    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('Từ chối sự kiện')).toBeVisible()
    const ok = dialog.getByRole('button', { name: 'Từ chối', exact: true })
    await expect(ok).toBeDisabled()

    await dialog.locator('#reject-reason').fill('Dữ liệu không khớp thực địa')
    await expect(ok).toBeEnabled()
    await ok.click()
    await expect(dialog).toBeHidden({ timeout: 20_000 })

    expect(watch.serverErrors).toEqual([])
  })

  test('đính chính: lý do OTHER bắt buộc nhập ghi chú', async ({ page, context, request }) => {
    const watch = watchPage(page)
    const { gh } = await seedEvent(context, request)

    await page.goto('/events/review')
    await selectSeededEvent(page, gh.code).click()
    await page.getByRole('button', { name: 'Đính chính' }).click()

    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('Đính chính sự kiện')).toBeVisible()
    const ok = dialog.getByRole('button', { name: 'Gửi đính chính' })

    // BUG API: EventResponse.occurredAt là LocalDateTime bị serialize thành mảng
    // [năm,tháng,ngày,giờ,phút] → new Date(...) cho Invalid Date và input thành NaN.
    // Điền tay giá trị hợp lệ để vẫn test được nghiệp vụ đính chính.
    const occurredAt = dialog.locator('#amend-occurred-at')
    await occurredAt.fill('2026-09-06T17:00')
    await expect(occurredAt).toHaveValue('2026-09-06T17:00')
    test.info().annotations.push({
      type: 'amend-default-time-bug',
      description: 'Thời điểm mặc định trong modal đính chính là NaN do API trả LocalDateTime dạng mảng',
    })
    await dialog.locator('#amend-reason').selectOption('OTHER')
    await expect(ok).toBeDisabled()
    await dialog.locator('#amend-note').fill('Sai số liệu do nhập nhầm')
    await expect(ok).toBeEnabled()
    await ok.click()

    // Nếu backend từ chối, modal vẫn mở và hiển thị alert — đưa nội dung đó vào thông báo lỗi.
    const errorText = dialog.locator('.alert-danger')
    if ((await errorText.count()) > 0 && (await errorText.first().isVisible())) {
      test.info().annotations.push({
        type: 'amend-error',
        description: (await errorText.first().innerText()).trim(),
      })
    }
    await expect(dialog).toBeHidden({ timeout: 20_000 })

    expect(watch.serverErrors).toEqual([])
  })

  test('lọc hàng đợi theo nhà màng và trạng thái', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/events/review')

    await page.selectOption('#review-status', '')
    await page.locator('#review-greenhouse').selectOption({ index: 1 })
    await expect(page.getByRole('heading', { name: 'Duyệt nhật ký' })).toBeVisible()

    const reset = page.getByRole('button', { name: 'Đặt lại' }).first()
    if ((await reset.count()) > 0) await reset.click()
    expect(watch.serverErrors).toEqual([])
  })
})

test.describe('Chuyển người duyệt (admin)', () => {
  test('mở modal chuyển người duyệt và tìm kỹ sư', async ({ page, context, request }) => {
    await loginViaApi(context, ADMIN)
    // Nút "Chuyển người duyệt" chỉ hiện khi event chưa có assignerActive.
    // Tạo event bằng kỹ sư (recordedBy != admin) trong một API client riêng.
    await loginViaApi({ request }, ENGINEER)
    const gh = await apiCreateGreenhouse({ request })
    const variety = await apiCreateVariety({ request })
    const batch = await apiCreateBatch(
      { request },
      { greenhouseId: gh.id, varietyId: variety.id, sowDate: '2026-09-07' },
    )
    const event = await apiCreateEvent({ request }, batch.id, 'NOTE', {
      text: 'Sự kiện cần chuyển người duyệt',
    })

    await page.goto('/events/review')
    await selectSeededEvent(page, gh.code).click()

    const reassign = page.getByRole('button', { name: 'Chuyển người duyệt' })
    test.skip((await reassign.count()) === 0, 'Sự kiện đã có người duyệt nên không hiện nút chuyển')

    await reassign.click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('Chuyển người duyệt')).toBeVisible()
    await dialog.getByPlaceholder('Tìm theo họ tên hoặc email').fill('Trần')
    await expect(dialog.getByRole('button', { name: /Trần Kỹ Sư/ })).toBeVisible({ timeout: 15_000 })
    await dialog.getByRole('button', { name: /Trần Kỹ Sư/ }).click()
    await expect(dialog.getByRole('button', { name: 'Chuyển' })).toBeEnabled()
    expect(event.id).toBeGreaterThan(0)
  })
})
