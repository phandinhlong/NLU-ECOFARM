import { expect, test } from '@playwright/test'
import { ADMIN, loginViaApi, watchPage } from './helpers'

test.describe('Xác thực', () => {
  test('chưa đăng nhập thì bị chuyển về /login', async ({ page }) => {
    await page.goto('/batches')
    await expect(page).toHaveURL(/\/login/)
    await expect(page.locator('#email')).toBeVisible()
  })

  test('đăng nhập bằng form với tài khoản admin', async ({ page }) => {
    const watch = watchPage(page)
    await page.goto('/login')
    await page.fill('#email', ADMIN.email)
    await page.fill('#password', ADMIN.password)

    await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()

    await expect(page).toHaveURL(/\/dashboard/, { timeout: 15_000 })
    await expect(page.getByRole('heading', { name: 'Tổng quan hệ thống EcoFarm' })).toBeVisible()
    expect(watch.serverErrors).toEqual([])
  })

  test('sai mật khẩu thì báo lỗi và ở lại trang đăng nhập', async ({ page }) => {
    await page.goto('/login')
    await page.fill('#email', ADMIN.email)
    await page.fill('#password', 'WrongPass123')
    await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()

    await expect(page).toHaveURL(/\/login/)
    await expect(page.locator('p.text-danger').first()).toBeVisible()
  })

  test('đăng xuất quay về trang đăng nhập', async ({ page, context }) => {
    await loginViaApi(context)
    await page.goto('/dashboard')
    await expect(page.getByRole('heading', { name: 'Tổng quan hệ thống EcoFarm' })).toBeVisible()

    await page.getByRole('button', { name: 'Đăng xuất' }).click()
    await expect(page).toHaveURL(/\/login/)
  })
})
