import { expect, test } from '@playwright/test'
import { ADMIN, loginViaApi, watchPage } from './helpers'

test.describe('Form đăng nhập', () => {
  test('bỏ trống cả email và mật khẩu thì báo 2 lỗi', async ({ page }) => {
    await page.goto('/login')
    await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()
    await expect(page.getByText('Vui lòng nhập email')).toBeVisible()
    await expect(page.getByText('Vui lòng nhập mật khẩu')).toBeVisible()
    await expect(page).toHaveURL(/\/login/)
  })

  test('email sai định dạng bị chặn', async ({ page }) => {
    await page.goto('/login')
    await page.fill('#email', 'khong-phai-email')
    await page.fill('#password', 'abc')
    await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()
    await expect(page.getByText('Email không hợp lệ')).toBeVisible()
  })

  test('nút hiện/ẩn mật khẩu đổi type input', async ({ page }) => {
    await page.goto('/login')
    const pwd = page.locator('#password')
    await expect(pwd).toHaveAttribute('type', 'password')
    await page.getByRole('button', { name: 'Hiện hoặc ẩn mật khẩu' }).click()
    await expect(pwd).toHaveAttribute('type', 'text')
    await page.getByRole('button', { name: 'Hiện hoặc ẩn mật khẩu' }).click()
    await expect(pwd).toHaveAttribute('type', 'password')
  })

  test('chuyển sang form đăng ký và quay lại', async ({ page }) => {
    await page.goto('/login')
    await page.getByRole('link', { name: 'Đăng ký' }).click()
    await expect(page.getByRole('heading', { name: 'Đăng ký tài khoản' })).toBeVisible()
    await page.getByRole('link', { name: 'Đăng nhập', exact: true }).click()
    await expect(page.getByRole('heading', { name: 'Đăng nhập' })).toBeVisible()
  })

  test('link quên mật khẩu điều hướng đúng', async ({ page }) => {
    await page.goto('/login')
    await page.getByRole('link', { name: 'Quên mật khẩu?' }).click()
    await expect(page).toHaveURL(/\/forgot-password/)
    await expect(page.getByRole('heading', { name: 'Quên mật khẩu' })).toBeVisible()
  })

  test('sai mật khẩu hiển thị lỗi, không lộ thông tin tài khoản', async ({ page }) => {
    await page.goto('/login')
    await page.fill('#email', ADMIN.email)
    await page.fill('#password', 'SaiMatKhau123')
    await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()
    await expect(page.locator('p.text-danger').first()).toBeVisible()
    await expect(page).toHaveURL(/\/login/)
  })
})

test.describe('Form đăng ký', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/login')
    await page.getByRole('link', { name: 'Đăng ký' }).click()
  })

  test('bỏ trống tất cả trường thì báo lỗi từng trường', async ({ page }) => {
    await page.getByRole('button', { name: 'Gửi yêu cầu' }).click()
    await expect(page.getByText('Vui lòng nhập họ và tên')).toBeVisible()
    await expect(page.getByText('Vui lòng nhập email')).toBeVisible()
    await expect(page.getByText('Vui lòng nhập mật khẩu')).toBeVisible()
    await expect(page.getByText('Vui lòng xác nhận mật khẩu')).toBeVisible()
  })

  test('email sai định dạng và mật khẩu yếu bị chặn', async ({ page }) => {
    await page.fill('#fullName', 'Nguyễn Văn Test')
    await page.fill('#registerEmail', 'abc')
    await page.fill('#registerPassword', '123')
    await page.fill('#confirmPassword', '123')
    await page.getByRole('button', { name: 'Gửi yêu cầu' }).click()
    await expect(page.getByText('Email không hợp lệ')).toBeVisible()
    await expect(
      page.getByText('Mật khẩu phải có ít nhất 8 ký tự, 1 chữ hoa, 1 chữ thường và 1 số'),
    ).toBeVisible()
  })

  test('xác nhận mật khẩu không khớp bị chặn', async ({ page }) => {
    await page.fill('#fullName', 'Nguyễn Văn Test')
    await page.fill('#registerEmail', 'test.playwright@ecofarm.vn')
    await page.fill('#registerPassword', 'Abcdef123')
    await page.fill('#confirmPassword', 'Abcdef124')
    await page.getByRole('button', { name: 'Gửi yêu cầu' }).click()
    await expect(page.getByText('Mật khẩu xác nhận không khớp')).toBeVisible()
  })
})

test.describe('Quên / đặt lại mật khẩu', () => {
  test('quên mật khẩu: validate rỗng và sai định dạng', async ({ page }) => {
    await page.goto('/forgot-password')
    await page.getByRole('button', { name: 'Gửi liên kết' }).click()
    await expect(page.getByText('Vui lòng nhập email')).toBeVisible()

    await page.fill('#email', 'sai-email')
    await page.getByRole('button', { name: 'Gửi liên kết' }).click()
    await expect(page.getByText('Email không hợp lệ')).toBeVisible()
  })

  test('quên mật khẩu: gửi email hợp lệ hiển thị xác nhận', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/forgot-password')
    await page.fill('#email', 'engineer@ecofarm.com')
    await page.getByRole('button', { name: 'Gửi liên kết' }).click()
    await expect(page.getByRole('heading', { name: 'Đã gửi email' })).toBeVisible({ timeout: 15_000 })
    expect(watch.serverErrors).toEqual([])
  })

  test('reset password: thiếu token hiển thị thất bại', async ({ page }) => {
    await page.goto('/reset-password')
    await expect(page.getByRole('heading', { name: 'Đặt lại mật khẩu thất bại' })).toBeVisible()
    await expect(page.getByText('Liên kết không hợp lệ hoặc đã hết hạn')).toBeVisible()
  })

  test('reset password: có token thì validate mật khẩu mới', async ({ page }) => {
    await page.goto('/reset-password?status=reset-password')
    await expect(page.getByRole('heading', { name: 'Đặt mật khẩu mới' })).toBeVisible()
    await page.getByRole('button', { name: 'Đặt lại mật khẩu' }).click()
    await expect(page.getByText('Vui lòng nhập mật khẩu')).toBeVisible()

    await page.fill('#newPassword', '123')
    await page.fill('#newConfirmPassword', '456')
    await page.getByRole('button', { name: 'Đặt lại mật khẩu' }).click()
    await expect(
      page.getByText('Mật khẩu phải có ít nhất 8 ký tự, 1 chữ hoa, 1 chữ thường và 1 số'),
    ).toBeVisible()
  })
})

test.describe('Trang tĩnh & điều hướng quyền', () => {
  test('trang kích hoạt thành công', async ({ page }) => {
    await page.goto('/activation/success')
    await expect(page.getByRole('heading', { name: 'Kích hoạt thành công' })).toBeVisible()
    // BButton `to` render thành link nhưng role/name có thể khác nhau giữa BootstrapVueNext versions.
    await expect(page.getByText('Đăng nhập ngay')).toBeVisible()
  })

  test('trang kích hoạt thất bại', async ({ page }) => {
    await page.goto('/activation/failure')
    await expect(page.getByRole('heading', { name: 'Kích hoạt thất bại' })).toBeVisible()
    await expect(page.getByText('Token không hợp lệ hoặc đã hết hạn')).toBeVisible()
  })

  test('trang 404 cho đường dẫn không tồn tại', async ({ page }) => {
    await page.goto('/duong-dan-khong-ton-tai')
    await expect(page.getByText('404 - Not Found')).toBeVisible()
    await expect(page.getByText('Không tìm thấy trang bạn yêu cầu.')).toBeVisible()
  })

  test('đã đăng nhập thì /login tự chuyển về dashboard', async ({ page, context }) => {
    await loginViaApi(context)
    await page.goto('/login')
    await expect(page).toHaveURL(/\/dashboard/)
  })

  test('admin vào khu vực farmer bị chuyển về dashboard', async ({ page, context }) => {
    await loginViaApi(context)
    await page.goto('/farmer')
    await expect(page).toHaveURL(/\/dashboard/)
  })

  test('trang placeholder Trang trại hiển thị đang xây dựng', async ({ page, context }) => {
    await loginViaApi(context)
    await page.goto('/farms')
    await expect(page.getByRole('heading', { name: 'Trang trại' })).toBeVisible()
    await expect(page.getByText(/Đang xây dựng/)).toBeVisible()
  })
})
