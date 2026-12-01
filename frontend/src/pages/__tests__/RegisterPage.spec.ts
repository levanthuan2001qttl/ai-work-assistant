import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp } from '@/__tests__/utils'
import { problemError, testTokens } from '@/__tests__/fixtures'
import { detectTimezone } from '@/lib/timezones'
import { authApi } from '@/features/auth/api'
import { useSessionStore } from '@/stores/session'

vi.mock('@/features/auth/api', () => ({
  authApi: {
    login: vi.fn<typeof authApi.login>(),
    register: vi.fn<typeof authApi.register>(),
    logout: vi.fn<typeof authApi.logout>(),
  },
}))

async function fill(
  wrapper: Awaited<ReturnType<typeof mountWithApp>>['wrapper'],
  password = 'Secret123',
) {
  await wrapper.get('#fullName').setValue('Nguyễn Văn A')
  await wrapper.get('#email').setValue('a@example.com')
  await wrapper.get('#password').setValue(password)
}

describe('RegisterPage', () => {
  beforeEach(() => {
    vi.mocked(authApi.register).mockReset()
  })
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('tự chọn múi giờ của trình duyệt', async () => {
    const { wrapper } = await mountWithApp(App, '/register')
    await flushPromises()

    const select = wrapper.get<HTMLSelectElement>('#timezone').element
    expect(select.value).toBe(detectTimezone())
    expect(select.value).not.toBe('')
  })

  it('kiểm tra quy tắc mật khẩu trước khi gửi', async () => {
    const { wrapper } = await mountWithApp(App, '/register')
    await flushPromises()

    await fill(wrapper, 'onlyletters')
    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() =>
      expect(wrapper.text()).toContain('Mật khẩu phải dài 8–64 ký tự, có cả chữ và số'),
    )
    expect(authApi.register).not.toHaveBeenCalled()
  })

  it('đăng ký thành công thì vào Dashboard, gửi kèm ngôn ngữ đang dùng', async () => {
    vi.mocked(authApi.register).mockResolvedValue(testTokens())
    const { wrapper, router } = await mountWithApp(App, '/register')
    await flushPromises()

    await fill(wrapper)
    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('dashboard'))
    expect(authApi.register).toHaveBeenCalledWith(
      expect.objectContaining({ email: 'a@example.com', fullName: 'Nguyễn Văn A', locale: 'vi' }),
    )
    expect(useSessionStore().isAuthenticated).toBe(true)
  })

  it('email đã tồn tại thì báo ngay dưới ô email', async () => {
    vi.mocked(authApi.register).mockRejectedValue(
      problemError({ status: 409, code: 'EMAIL_ALREADY_EXISTS', title: 'Email đã được sử dụng' }),
    )
    const { wrapper } = await mountWithApp(App, '/register')
    await flushPromises()

    await fill(wrapper)
    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() =>
      expect(wrapper.find('#email-error').text()).toBe('Email đã được sử dụng'),
    )
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('gán lỗi validation của server vào đúng ô', async () => {
    vi.mocked(authApi.register).mockRejectedValue(
      problemError({
        status: 400,
        code: 'VALIDATION_ERROR',
        title: 'Dữ liệu không hợp lệ',
        errors: [{ field: 'timezone', message: 'Múi giờ không hợp lệ' }],
      }),
    )
    const { wrapper } = await mountWithApp(App, '/register')
    await flushPromises()

    await fill(wrapper)
    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() =>
      expect(wrapper.find('#timezone-error').text()).toBe('Múi giờ không hợp lệ'),
    )
  })

  it('lỗi server không gắn với ô nào thì hiển thị thông báo chung', async () => {
    vi.mocked(authApi.register).mockRejectedValue(
      problemError({
        status: 429,
        code: 'RATE_LIMITED',
        title: 'Bạn thao tác quá nhanh, vui lòng thử lại sau',
      }),
    )
    const { wrapper } = await mountWithApp(App, '/register')
    await flushPromises()

    await fill(wrapper)
    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() =>
      expect(wrapper.get('[role="alert"]').text()).toBe(
        'Bạn thao tác quá nhanh, vui lòng thử lại sau',
      ),
    )
  })
})
