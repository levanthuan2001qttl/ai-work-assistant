import { test, expect } from '@playwright/test'

test('chưa đăng nhập thì bị chuyển tới trang đăng nhập', async ({ page }) => {
  await page.goto('/dashboard')

  await expect(page).toHaveURL(/\/login\?redirect=/)
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Đăng nhập')
})

test('đổi ngôn ngữ sang tiếng Anh', async ({ page }) => {
  await page.goto('/login')

  await page.getByRole('button', { name: 'EN' }).click()

  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Sign in')
})
