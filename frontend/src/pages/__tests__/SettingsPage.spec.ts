import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp } from '@/__tests__/utils'
import { problemError, testTokens, testUser } from '@/__tests__/fixtures'
import { profileApi } from '@/features/profile/api'
import { authApi } from '@/features/auth/api'
import { useSessionStore } from '@/stores/session'
import { i18n, setLocale } from '@/i18n'

vi.mock('@/features/profile/api', () => ({
  profileApi: {
    getMe: vi.fn<typeof profileApi.getMe>(),
    updateMe: vi.fn<typeof profileApi.updateMe>(),
    changePassword: vi.fn<typeof profileApi.changePassword>(),
  },
}))
vi.mock('@/features/auth/api', () => ({
  authApi: {
    login: vi.fn<typeof authApi.login>(),
    register: vi.fn<typeof authApi.register>(),
    logout: vi.fn<typeof authApi.logout>(),
  },
}))

async function mountSettings() {
  const result = await mountWithApp(App, '/settings')
  useSessionStore().setSession(testTokens())
  await flushPromises()
  return result
}

describe('SettingsPage', () => {
  beforeEach(() => {
    vi.mocked(profileApi.getMe).mockResolvedValue(testUser())
    vi.mocked(profileApi.updateMe).mockReset()
    vi.mocked(profileApi.changePassword).mockReset()
    vi.mocked(authApi.logout).mockReset()
  })
  afterEach(() => {
    setLocale('vi')
    document.body.innerHTML = ''
  })

  describe('hồ sơ', () => {
    it('điền sẵn thông tin hiện tại', async () => {
      const { wrapper } = await mountSettings()

      await vi.waitFor(() =>
        expect(wrapper.get<HTMLInputElement>('#profile-fullName').element.value).toBe(
          'Nguyễn Văn A',
        ),
      )
      expect(wrapper.text()).toContain('a@example.com')
    })

    it('lưu thay đổi, cập nhật phiên và đổi ngôn ngữ giao diện', async () => {
      const updated = testUser({ fullName: 'Trần B', locale: 'en' })
      vi.mocked(profileApi.updateMe).mockResolvedValue(updated)
      const { wrapper } = await mountSettings()
      await vi.waitFor(() =>
        expect(wrapper.get<HTMLInputElement>('#profile-fullName').element.value).not.toBe(''),
      )

      await wrapper.get('#profile-fullName').setValue('Trần B')
      await wrapper.get('#profile-locale').setValue('en')
      await wrapper.findAll('form')[0]!.trigger('submit')

      await vi.waitFor(() => expect(wrapper.text()).toContain('Changes saved.'))
      expect(profileApi.updateMe).toHaveBeenCalledWith({
        fullName: 'Trần B',
        timezone: 'Asia/Ho_Chi_Minh',
        locale: 'en',
      })
      expect(useSessionStore().user?.fullName).toBe('Trần B')
      expect(i18n.global.locale.value).toBe('en')
    })

    it('hiển thị lỗi khi lưu thất bại', async () => {
      vi.mocked(profileApi.updateMe).mockRejectedValue(new Error('Network Error'))
      const { wrapper } = await mountSettings()
      await vi.waitFor(() =>
        expect(wrapper.get<HTMLInputElement>('#profile-fullName').element.value).not.toBe(''),
      )

      await wrapper.findAll('form')[0]!.trigger('submit')

      await vi.waitFor(() =>
        expect(wrapper.get('[role="alert"]').text()).toBe('Đã có lỗi xảy ra, vui lòng thử lại.'),
      )
    })
  })

  describe('đổi mật khẩu', () => {
    async function fillPasswords(
      wrapper: Awaited<ReturnType<typeof mountWithApp>>['wrapper'],
      confirm = 'NewSecret456',
    ) {
      await wrapper.get('#currentPassword').setValue('Secret123')
      await wrapper.get('#newPassword').setValue('NewSecret456')
      await wrapper.get('#confirmPassword').setValue(confirm)
      await wrapper.findAll('form')[1]!.trigger('submit')
    }

    it('báo lỗi khi mật khẩu nhập lại không khớp', async () => {
      const { wrapper } = await mountSettings()

      await fillPasswords(wrapper, 'Different789')

      await vi.waitFor(() =>
        expect(wrapper.find('#confirmPassword-error').text()).toBe('Mật khẩu nhập lại không khớp'),
      )
      expect(profileApi.changePassword).not.toHaveBeenCalled()
    })

    it('đổi thành công thì xóa form và báo thành công', async () => {
      vi.mocked(profileApi.changePassword).mockResolvedValue()
      const { wrapper } = await mountSettings()

      await fillPasswords(wrapper)

      await vi.waitFor(() => expect(wrapper.text()).toContain('Đã đổi mật khẩu.'))
      expect(profileApi.changePassword).toHaveBeenCalledWith({
        currentPassword: 'Secret123',
        newPassword: 'NewSecret456',
      })
      expect(wrapper.get<HTMLInputElement>('#currentPassword').element.value).toBe('')
    })

    it('mật khẩu hiện tại sai thì báo dưới ô đó', async () => {
      vi.mocked(profileApi.changePassword).mockRejectedValue(
        problemError({
          status: 400,
          code: 'INCORRECT_PASSWORD',
          title: 'Mật khẩu hiện tại không đúng',
        }),
      )
      const { wrapper } = await mountSettings()

      await fillPasswords(wrapper)

      await vi.waitFor(() =>
        expect(wrapper.find('#currentPassword-error').text()).toBe('Mật khẩu hiện tại không đúng'),
      )
    })

    it('lỗi khác hiển thị thông báo chung', async () => {
      vi.mocked(profileApi.changePassword).mockRejectedValue(
        problemError({ status: 500, code: 'INTERNAL_ERROR', title: 'Lỗi máy chủ' }),
      )
      const { wrapper } = await mountSettings()

      await fillPasswords(wrapper)

      await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toBe('Lỗi máy chủ'))
    })
  })

  it('đăng xuất: xóa phiên và về trang đăng nhập, kể cả khi API lỗi', async () => {
    vi.mocked(authApi.logout).mockRejectedValue(new Error('Network Error'))
    const { wrapper, router } = await mountSettings()

    expect(wrapper.get('[data-testid="current-user"]').text()).toBe('Nguyễn Văn A')
    await wrapper.get('[data-testid="logout"]').trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('login'))
    expect(useSessionStore().isAuthenticated).toBe(false)
  })
})
