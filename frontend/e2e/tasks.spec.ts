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
  await page.route('**/api/v1/users/me/settings', (route) =>
    route.fulfill({
      json: {
        workStartTime: '08:30',
        workEndTime: '17:30',
        workDays: [1, 2, 3, 4, 5],
        defaultReminderMinutes: 30,
        quietHoursStart: null,
        quietHoursEnd: null,
      },
    }),
  )
  await page.route(`**/api/v1/tasks/${task.id}/reminders`, (route) =>
    route.fulfill({
      json: [
        {
          id: '0193a1d5-0000-7000-8000-000000000001',
          taskId: task.id,
          type: 'BEFORE_DUE',
          offsetMinutes: 30,
          remindAt: '2020-01-01T01:30:00Z',
          scheduledAt: null,
          status: 'FAILED',
          attemptCount: 0,
          sentAt: null,
          failureReason: 'NO_CHANNEL',
          createdAt: '2019-12-31T00:00:00Z',
        },
      ],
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

    // Lời nhắc của task: chưa gửi được vì chưa kết nối kênh nhận
    const reminder = page.getByTestId('reminder-list').locator('li')
    await expect(reminder).toContainText('Trước hạn 30 phút')
    await expect(reminder).toContainText('Chưa gửi được')
    await expect(reminder).toContainText('Chưa kết nối kênh nhận thông báo')
    await expect(page.getByRole('dialog').getByLabel('Thêm lời nhắc')).toBeVisible()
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
    await page.getByRole('dialog').getByRole('button', { name: 'Xóa', exact: true }).click()
    await page.getByRole('alertdialog').getByRole('button', { name: 'Xóa' }).click()
    await expect(page.getByText('Đã xóa công việc')).toBeVisible()
    await expect(page.getByTestId('tasks-empty')).toBeVisible()
  })
})

/** Ngày "yyyy-MM-dd" sau hôm nay `days` ngày, theo giờ Việt Nam. */
function vnDate(days: number) {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(
    Date.now() + days * 86_400_000,
  )
}

test.describe('nhắc việc với backend thật', { tag: '@fullstack' }, () => {
  test.use({ timezoneId: 'Asia/Ho_Chi_Minh' })

  test('giờ yên lặng → tạo việc kèm nhắc → thêm, xóa nhắc → hoàn thành thì hủy nhắc', async ({
    page,
  }) => {
    await page.goto('/register')
    await page.getByLabel('Họ tên').fill('Người Dùng Nhắc Việc')
    await page.getByLabel('Email').fill(`reminders-${Date.now()}@example.com`)
    await page.getByLabel('Mật khẩu').fill('Secret123')
    await page.getByRole('button', { name: 'Tạo tài khoản' }).click()
    await expect(page).toHaveURL((url) => url.pathname === '/dashboard')

    // Cài giờ yên lặng 22:00 → 07:00
    await page.goto('/settings')
    const preferences = page.locator('#preferences-form')
    await expect(preferences.getByLabel('Nhắc mặc định cho công việc có hạn')).toHaveValue('30')
    await preferences.locator('#pref-quiet-start').fill('22:00')
    await preferences.locator('#pref-quiet-end').fill('07:00')
    await preferences.getByRole('button', { name: 'Lưu' }).click()
    await expect(preferences.getByRole('status')).toHaveText('Đã lưu cài đặt.')

    // Thêm việc hạn ngày mai 09:00, nhắc trước 1 giờ
    await page.goto('/tasks')
    await page.getByRole('button', { name: 'Thêm công việc' }).first().click()
    const dialog = page.getByRole('dialog')
    await dialog.getByLabel('Tiêu đề', { exact: true }).fill('Gọi khách hàng')
    await expect(dialog.getByLabel('Nhắc việc')).toHaveValue('default')
    await page.getByRole('button', { name: 'Ngày mai 09:00' }).click()
    await dialog.getByLabel('Nhắc việc').selectOption('60')
    await dialog.getByRole('button', { name: 'Thêm', exact: true }).click()
    await expect(page.getByText('Đã thêm công việc')).toBeVisible()

    // Mở việc: thấy lời nhắc đang chờ lúc 08:00 ngày mai
    await page.getByTestId('task-list').getByText('Gọi khách hàng').click()
    const reminders = page.getByTestId('reminder-list').locator('li')
    await expect(reminders).toHaveCount(1)
    await expect(reminders.first()).toContainText('Trước hạn 1 giờ · Ngày mai 08:00')
    await expect(reminders.first()).toContainText('Đang chờ')

    // Thêm nhắc lúc 23:00 tối mai → rơi vào giờ yên lặng nên gửi lúc 07:00 hôm sau
    await dialog.getByLabel('Thêm lời nhắc').selectOption('at')
    await dialog.getByLabel('Ngày giờ nhắc').fill(`${vnDate(1)}T23:00`)
    await dialog.getByRole('button', { name: 'Thêm', exact: true }).click()
    await expect(page.getByText('Đã thêm lời nhắc')).toBeVisible()
    await expect(reminders).toHaveCount(2)
    await expect(reminders.nth(1)).toContainText('Nhắc lúc Ngày mai 23:00')
    await expect(reminders.nth(1)).toContainText('Hoãn tới')
    await expect(reminders.nth(1)).toContainText('07:00')

    // Xóa lời nhắc trước hạn
    await reminders
      .first()
      .getByRole('button', { name: /^Xóa lời nhắc/ })
      .click()
    await expect(page.getByText('Đã xóa lời nhắc')).toBeVisible()
    await expect(reminders).toHaveCount(1)

    // Hoàn thành công việc → lời nhắc còn lại bị hủy
    await dialog.getByLabel('Trạng thái').selectOption('DONE')
    await dialog.getByRole('button', { name: 'Lưu' }).click()
    await expect(page.getByText('Đã lưu thay đổi')).toBeVisible()
    await page.getByLabel('Hiển thị').selectOption('done')
    await page.getByTestId('task-list').getByText('Gọi khách hàng').click()
    await expect(reminders.first()).toContainText('Đã hủy')
    await expect(dialog).toContainText('Công việc đã xong hoặc đã hủy nên không thể thêm lời nhắc.')
  })
})
