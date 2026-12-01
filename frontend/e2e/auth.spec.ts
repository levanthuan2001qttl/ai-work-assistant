import { test, expect, type Page } from '@playwright/test'

/** API giả lập để E2E chạy được cả khi không có backend (CI). */
async function mockApi(page: Page) {
  await page.route('**/api/v1/auth/refresh', (route) =>
    route.fulfill({
      status: 401,
      contentType: 'application/problem+json',
      body: JSON.stringify({ status: 401, code: 'UNAUTHORIZED', title: 'Chưa đăng nhập' }),
    }),
  )
  await page.route('**/api/v1/auth/login', async (route) => {
    const body = route.request().postDataJSON() as { password: string }
    if (body.password !== 'Secret123') {
      return route.fulfill({
        status: 401,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          status: 401,
          code: 'INVALID_CREDENTIALS',
          title: 'Email hoặc mật khẩu không đúng',
        }),
      })
    }
    return route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        accessToken: 'e2e-token',
        tokenType: 'Bearer',
        expiresIn: 900,
        user: {
          id: '0193a1b2-0000-7000-8000-000000000001',
          email: 'a@example.com',
          fullName: 'Nguyễn Văn A',
          timezone: 'Asia/Ho_Chi_Minh',
          locale: 'vi',
          role: 'USER',
          createdAt: '2026-12-01T00:00:00Z',
        },
      }),
    })
  })
}

test.describe('đăng nhập (API giả lập)', () => {
  test.beforeEach(async ({ page }) => {
    await mockApi(page)
  })

  test('sai mật khẩu thì hiện thông báo của server', async ({ page }) => {
    await page.goto('/login')
    await page.getByLabel('Email').fill('a@example.com')
    await page.getByLabel('Mật khẩu').fill('Wrong1234')
    await page.getByRole('button', { name: 'Đăng nhập' }).click()

    await expect(page.getByRole('alert')).toHaveText('Email hoặc mật khẩu không đúng')
    await expect(page).toHaveURL(/\/login/)
  })

  test('đăng nhập thành công thì về trang đã yêu cầu trước đó', async ({ page }) => {
    await page.goto('/tasks')
    await expect(page).toHaveURL(/\/login\?redirect=\/tasks/)

    await page.getByLabel('Email').fill('a@example.com')
    await page.getByLabel('Mật khẩu').fill('Secret123')
    await page.getByRole('button', { name: 'Đăng nhập' }).click()

    await expect(page).toHaveURL(/\/tasks$/)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Công việc')
  })

  test('form đăng ký kiểm tra dữ liệu trước khi gửi', async ({ page }) => {
    await page.goto('/register')
    await page.getByRole('button', { name: 'Tạo tài khoản' }).click()

    await expect(page.getByText('Không được để trống').first()).toBeVisible()
    await expect(page.getByText('Email không hợp lệ')).toBeVisible()
  })
})

/**
 * Luồng thật với backend, gắn tag @fullstack nên mặc định không chạy (xem playwright.config.ts).
 * Chạy khi backend đang chạy: E2E_FULLSTACK=1 pnpm test:e2e --project=chromium
 */
test.describe('luồng đầy đủ với backend thật', { tag: '@fullstack' }, () => {
  test('đăng ký → giữ phiên khi tải lại → sửa hồ sơ → đăng xuất → đăng nhập lại', async ({
    page,
  }) => {
    const email = `e2e-${Date.now()}@example.com`
    // So khớp đúng pathname: /login?redirect=/dashboard cũng kết thúc bằng "/dashboard"
    const atDashboard = async () => {
      await expect(page).toHaveURL((url) => url.pathname === '/dashboard')
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Tổng quan')
    }

    await page.goto('/register')
    await page.getByLabel('Họ tên').fill('Người Dùng E2E')
    await page.getByLabel('Email').fill(email)
    await page.getByLabel('Mật khẩu').fill('Secret123')
    await page.getByRole('button', { name: 'Tạo tài khoản' }).click()
    await atDashboard()

    // Refresh token trong cookie HttpOnly giữ phiên sau khi tải lại trang
    await page.reload()
    await atDashboard()

    // Tải lại liên tiếp khi request refresh còn đang chạy vẫn không bị đăng xuất
    await page.reload({ waitUntil: 'commit' })
    await page.reload()
    await atDashboard()

    await page.goto('/settings')
    await expect(page.locator('#profile-fullName')).toHaveValue('Người Dùng E2E')
    await page.locator('#profile-fullName').fill('Người Dùng Đã Sửa')
    await page.locator('#profile-form').getByRole('button', { name: 'Lưu' }).click()
    await expect(page.getByRole('status')).toHaveText('Đã lưu thay đổi.')

    // Desktop: nút trong sidebar; mobile: nút icon trên header (cùng tên truy cập "Đăng xuất")
    await page.getByRole('button', { name: 'Đăng xuất' }).click()
    await expect(page).toHaveURL((url) => url.pathname === '/login')

    // Sau khi đăng xuất, tải lại không khôi phục được phiên
    await page.goto('/dashboard')
    await expect(page).toHaveURL((url) => url.pathname === '/login')

    await page.getByLabel('Email').fill(email)
    await page.getByLabel('Mật khẩu').fill('Secret123')
    await page.getByRole('button', { name: 'Đăng nhập' }).click()
    await atDashboard()
    await page.goto('/settings')
    await expect(page.locator('#profile-fullName')).toHaveValue('Người Dùng Đã Sửa')
  })
})
