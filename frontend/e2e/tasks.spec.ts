import { test, expect, type Page } from '@playwright/test'

const user = {
  id: '0193a1b2-0000-7000-8000-000000000001',
  email: 'a@example.com',
  fullName: 'Nguyễn Văn A',
  timezone: 'Asia/Ho_Chi_Minh',
  locale: 'vi',
  role: 'USER',
  createdAt: '2026-12-01T00:00:00Z',
}

const task = {
  id: '0193a1c4-0000-7000-8000-000000000001',
  title: 'Báo cáo quý',
  status: 'TODO',
  priority: 'URGENT',
  dueAt: '2020-01-01T02:00:00Z',
  estimatedMinutes: 60,
  completedAt: null,
  overdue: true,
  version: 0,
  createdAt: '2026-12-01T00:00:00Z',
  updatedAt: '2026-12-01T00:00:00Z',
}

/** Giả lập đã đăng nhập (refresh thành công) và có một task quá hạn. */
async function mockLoggedIn(page: Page) {
  await page.route('**/api/v1/auth/refresh', (route) =>
    route.fulfill({
      json: { accessToken: 'e2e-token', tokenType: 'Bearer', expiresIn: 900, user },
    }),
  )
  await page.route('**/api/v1/tasks?*', (route) =>
    route.fulfill({ json: { items: [task], page: 0, size: 20, totalItems: 1, totalPages: 1 } }),
  )
  await page.route(`**/api/v1/tasks/${task.id}`, (route) =>
    route.fulfill({
      json: {
        ...task,
        description: 'Gửi cho sếp',
        startAt: null,
        startedAt: null,
        source: 'WEB',
      },
    }),
  )
}

test.describe('trang Công việc (API giả lập)', () => {
  test.beforeEach(async ({ page }) => {
    await mockLoggedIn(page)
  })

  test('hiển thị việc quá hạn và mở bảng sửa khi bấm vào', async ({ page }) => {
    await page.goto('/tasks')

    const row = page.locator(`[data-task-id="${task.id}"]`)
    await expect(row).toContainText('Báo cáo quý')
    await expect(row.getByTestId('task-due')).toContainText('Quá hạn')
    await expect(row).toContainText('Khẩn cấp')

    await row.getByText('Báo cáo quý').click()
    await expect(page).toHaveURL((url) => url.pathname === `/tasks/${task.id}`)
    await expect(page.getByRole('dialog').getByLabel('Tiêu đề', { exact: true })).toHaveValue(
      'Báo cáo quý',
    )
    await expect(page.getByRole('dialog').getByLabel('Mô tả')).toHaveValue('Gửi cho sếp')
  })

  test('mở thẳng một task bằng đường dẫn (link từ Telegram)', async ({ page }) => {
    await page.goto(`/tasks/${task.id}`)

    await expect(page.getByRole('dialog')).toBeVisible()
    await expect(page.getByRole('dialog').getByLabel('Tiêu đề', { exact: true })).toHaveValue(
      'Báo cáo quý',
    )
  })
})

/**
 * Luồng thật với backend (tag @fullstack, xem playwright.config.ts):
 * E2E_FULLSTACK=1 pnpm test:e2e --grep @fullstack
 */
test.describe('quản lý công việc với backend thật', { tag: '@fullstack' }, () => {
  test('thêm → hoàn thành → xem việc đã xong → sửa → xóa', async ({ page }) => {
    await page.goto('/register')
    await page.getByLabel('Họ tên').fill('Người Dùng Task')
    await page.getByLabel('Email').fill(`tasks-${Date.now()}@example.com`)
    await page.getByLabel('Mật khẩu').fill('Secret123')
    await page.getByRole('button', { name: 'Tạo tài khoản' }).click()
    await expect(page).toHaveURL((url) => url.pathname === '/dashboard')

    await page.goto('/tasks')
    await expect(page.getByTestId('tasks-empty')).toContainText('Chưa có công việc nào')

    // Thêm công việc có hạn ngày mai 09:00
    await page.getByRole('button', { name: 'Thêm công việc' }).first().click()
    await page.getByRole('dialog').getByLabel('Tiêu đề', { exact: true }).fill('Viết báo cáo tuần')
    await page.getByRole('button', { name: 'Ngày mai 09:00' }).click()
    await page.getByRole('dialog').getByLabel('Mức ưu tiên').selectOption('HIGH')
    await page.getByRole('button', { name: 'Thêm', exact: true }).click()
    await expect(page.getByText('Đã thêm công việc')).toBeVisible()

    const row = page.getByTestId('task-list').locator('li', { hasText: 'Viết báo cáo tuần' })
    await expect(row.getByTestId('task-due')).toContainText('Ngày mai 09:00')
    await expect(row).toContainText('Cao')

    // Tick hoàn thành → biến khỏi danh sách "Chưa xong"
    await row.getByRole('checkbox').click()
    await expect(page.getByText('Đã hoàn thành "Viết báo cáo tuần"')).toBeVisible()
    await expect(page.getByTestId('tasks-empty')).toBeVisible()

    // Xem việc đã xong
    await page.getByLabel('Hiển thị').selectOption('done')
    await expect(page).toHaveURL(/view=done/)
    const doneRow = page.getByTestId('task-list').locator('li', { hasText: 'Viết báo cáo tuần' })
    await expect(doneRow.getByRole('checkbox')).toHaveAttribute('aria-checked', 'true')

    // Sửa tiêu đề
    await doneRow.getByText('Viết báo cáo tuần').click()
    await page
      .getByRole('dialog')
      .getByLabel('Tiêu đề', { exact: true })
      .fill('Viết báo cáo tuần (bản cuối)')
    await page.getByRole('button', { name: 'Lưu' }).click()
    await expect(page.getByText('Đã lưu thay đổi')).toBeVisible()
    await expect(page.getByTestId('task-list')).toContainText('Viết báo cáo tuần (bản cuối)')

    // Xóa
    await page.getByTestId('task-list').getByText('Viết báo cáo tuần (bản cuối)').click()
    await page.getByRole('dialog').getByRole('button', { name: 'Xóa' }).click()
    await page.getByRole('alertdialog').getByRole('button', { name: 'Xóa' }).click()
    await expect(page.getByText('Đã xóa công việc')).toBeVisible()
    await expect(page.getByTestId('tasks-empty')).toBeVisible()
  })
})
