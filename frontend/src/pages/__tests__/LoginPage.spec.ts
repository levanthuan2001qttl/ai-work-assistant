import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp } from '@/__tests__/utils'
import { problemError, testTokens, testUser } from '@/__tests__/fixtures'
import { authApi } from '@/features/auth/api'
import { useSessionStore } from '@/stores/session'
import { i18n, setLocale } from '@/i18n'

vi.mock('@/features/auth/api', () => ({
  authApi: {
    login: vi.fn<typeof authApi.login>(),
    register: vi.fn<typeof authApi.register>(),
    logout: vi.fn<typeof authApi.logout>(),
  },
}))

async function fillAndSubmit(wrapper: Awaited<ReturnType<typeof mountWithApp>>['wrapper']) {
  await wrapper.get('#email').setValue('a@example.com')
  await wrapper.get('#password').setValue('Secret123')
  await wrapper.get('form').trigger('submit')
}

describe('LoginPage', () => {
  beforeEach(() => {
    vi.mocked(authApi.login).mockReset()
  })
  afterEach(() => {
    setLocale('vi')
    document.body.innerHTML = ''
  })

  it('báo lỗi khi bỏ trống, không gọi API', async () => {
    const { wrapper } = await mountWithApp(App, '/login')
    await flushPromises()

    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() => expect(wrapper.text()).toContain('Không được để trống'))
    expect(authApi.login).not.toHaveBeenCalled()
  })

  it('đăng nhập thành công: lưu phiên, áp dụng ngôn ngữ người dùng và về trang redirect', async () => {
    vi.mocked(authApi.login).mockResolvedValue(testTokens({ user: testUser({ locale: 'en' }) }))
    const { wrapper, router } = await mountWithApp(App, '/login?redirect=/tasks')
    await flushPromises()

    await fillAndSubmit(wrapper)

    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('tasks'))
    expect(authApi.login).toHaveBeenCalledWith({ email: 'a@example.com', password: 'Secret123' })
    expect(useSessionStore().accessToken).toBe('access-token')
    expect(i18n.global.locale.value).toBe('en')
  })

  it('bỏ qua redirect ra ngoài trang (chống open redirect)', async () => {
    vi.mocked(authApi.login).mockResolvedValue(testTokens())
    const { wrapper, router } = await mountWithApp(App, '/login?redirect=//evil.example.com')
    await flushPromises()

    await fillAndSubmit(wrapper)

    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('dashboard'))
  })

  it('hiển thị thông báo lỗi do server trả về', async () => {
    vi.mocked(authApi.login).mockRejectedValue(
      problemError({
        status: 401,
        code: 'INVALID_CREDENTIALS',
        title: 'Email hoặc mật khẩu không đúng',
      }),
    )
    const { wrapper, router } = await mountWithApp(App, '/login')
    await flushPromises()

    await fillAndSubmit(wrapper)

    await vi.waitFor(() =>
      expect(wrapper.get('[role="alert"]').text()).toBe('Email hoặc mật khẩu không đúng'),
    )
    expect(router.currentRoute.value.name).toBe('login')
  })

  it('lỗi không rõ (mất mạng) hiển thị thông báo chung', async () => {
    vi.mocked(authApi.login).mockRejectedValue(new Error('Network Error'))
    const { wrapper } = await mountWithApp(App, '/login')
    await flushPromises()

    await fillAndSubmit(wrapper)

    await vi.waitFor(() =>
      expect(wrapper.get('[role="alert"]').text()).toBe('Đã có lỗi xảy ra, vui lòng thử lại.'),
    )
  })
})
