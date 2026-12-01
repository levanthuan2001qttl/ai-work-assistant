import { test, expect } from '@playwright/test'

/**
 * Trang Tổng quan với backend thật (tag @fullstack, xem playwright.config.ts):
 * E2E_FULLSTACK=1 pnpm test:e2e --grep @fullstack
 */
test.describe('trang Tổng quan với backend thật', { tag: '@fullstack' }, () => {
  test('số liệu cập nhật khi thêm và hoàn thành việc', async ({ page }) => {
    await page.goto('/register')
    await page.getByLabel('Họ tên').fill('Người Dùng Tổng Quan')
    await page.getByLabel('Email').fill(`dash-${Date.now()}@example.com`)
    await page.getByLabel('Mật khẩu').fill('Secret123')
    await page.getByRole('button', { name: 'Tạo tài khoản' }).click()
    await expect(page).toHaveURL((url) => url.pathname === '/dashboard')

    const tile = (label: string) =>
      page.getByTestId('stat-tile').filter({ hasText: label }).getByTestId('stat-value')
    await expect(tile('Cần làm')).toHaveText('0')
    await expect(page.getByTestId('today-empty')).toBeVisible()

    // Thêm một việc hạn hôm nay 23:59 (giờ của người dùng) và một việc đã quá hạn, qua API
    const token = await page.evaluate(async () => {
      const response = await fetch('/api/v1/auth/refresh', { method: 'POST' })
      return ((await response.json()) as { accessToken: string }).accessToken
    })
    const headers = { Authorization: `Bearer ${token}` }
    // 23:59 hôm nay theo giờ của trình duyệt (cũng là múi giờ đã đăng ký), dạng ISO có độ lệch múi giờ
    const lateToday = await page.evaluate(() => {
      const now = new Date()
      const offset = -now.getTimezoneOffset()
      const pad = (n: number) => String(Math.trunc(Math.abs(n))).padStart(2, '0')
      const sign = offset >= 0 ? '+' : '-'
      const day = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
      return `${day}T23:59:00${sign}${pad(offset / 60)}:${pad(offset % 60)}`
    })
    await page.request.post('/api/v1/tasks', {
      headers,
      data: { title: 'Nộp báo cáo cuối ngày', dueAt: lateToday },
    })
    await page.request.post('/api/v1/tasks', {
      headers,
      data: { title: 'Việc đã trễ', priority: 'URGENT', dueAt: '2020-01-01T02:00:00Z' },
    })

    await page.reload()
    await expect(tile('Cần làm')).toHaveText('2')
    await expect(tile('Quá hạn')).toHaveText('1')
    const today = page.getByTestId('today-list')
    await expect(today.locator('li').first()).toContainText('Việc đã trễ')
    await expect(today).toContainText('Nộp báo cáo cuối ngày')

    // Tick hoàn thành trên trang Tổng quan → số liệu và biểu đồ cập nhật
    await today.locator('li', { hasText: 'Việc đã trễ' }).getByRole('checkbox').click()
    await expect(page.getByText('Đã hoàn thành "Việc đã trễ"')).toBeVisible()
    await expect(tile('Quá hạn')).toHaveText('0')
    await expect(tile('Cần làm')).toHaveText('1')
    await expect(page.getByText('Tổng cộng 1 việc hoàn thành.')).toBeVisible()

    // Thẻ "Quá hạn" dẫn tới danh sách đã lọc
    await page.getByTestId('stat-tile').filter({ hasText: 'Quá hạn' }).click()
    await expect(page).toHaveURL(/\/tasks\?overdue=true/)
  })
})
