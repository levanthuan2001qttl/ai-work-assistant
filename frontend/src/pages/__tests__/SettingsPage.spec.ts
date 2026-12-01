import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp, NAV_WAIT } from '@/__tests__/utils'
import { problemError, testSettings, testTokens, testUser } from '@/__tests__/fixtures'
import { profileApi } from '@/features/profile/api'
import { settingsApi } from '@/features/settings/api'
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
vi.mock('@/features/settings/api', () => ({
  settingsApi: {
    get: vi.fn<typeof settingsApi.get>(),
    update: vi.fn<typeof settingsApi.update>(),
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
    vi.mocked(settingsApi.get).mockReset().mockResolvedValue(testSettings())
    vi.mocked(settingsApi.update).mockReset()
  })
  afterEach(() => {
    setLocale('vi')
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
      await wrapper.get('form#profile-form').trigger('submit')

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

      await wrapper.get('form#profile-form').trigger('submit')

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
      await wrapper.get('form#password-form').trigger('submit')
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

  describe('nhắc việc và giờ làm việc', () => {
    async function mountPreferences(settings = testSettings()) {
      vi.mocked(settingsApi.get).mockResolvedValue(settings)
      const result = await mountSettings()
      await vi.waitFor(() =>
        expect(result.wrapper.get<HTMLInputElement>('#pref-work-start').element.value).toBe(
          settings.workStartTime,
        ),
      )
      return result
    }

    const pressed = (wrapper: Awaited<ReturnType<typeof mountWithApp>>['wrapper']) =>
      wrapper
        .findAll('#preferences-form [data-day]')
        .filter((b) => b.attributes('aria-pressed') === 'true')
        .map((b) => Number(b.attributes('data-day')))

    it('điền sẵn cài đặt hiện tại, kể cả giá trị nhắc ngoài danh sách có sẵn', async () => {
      const { wrapper } = await mountPreferences(
        testSettings({
          defaultReminderMinutes: 45,
          quietHoursStart: '22:00',
          quietHoursEnd: '07:00',
          workDays: [1, 3, 5],
        }),
      )

      expect(wrapper.get<HTMLSelectElement>('#pref-default-reminder').element.value).toBe('45')
      expect(wrapper.get('#pref-default-reminder option[value="45"]').text()).toBe(
        'Trước hạn 45 phút',
      )
      expect(wrapper.get<HTMLInputElement>('#pref-quiet-start').element.value).toBe('22:00')
      expect(pressed(wrapper)).toEqual([1, 3, 5])
      expect(wrapper.text()).toContain('Giờ tính theo múi giờ Asia/Ho_Chi_Minh.')
    })

    it('lưu: đổi ngày làm việc, giờ yên lặng qua đêm, tắt nhắc mặc định', async () => {
      vi.mocked(settingsApi.update).mockImplementation(async (body) =>
        testSettings({ ...body, defaultReminderMinutes: body.defaultReminderMinutes ?? null }),
      )
      const { wrapper } = await mountPreferences()

      await wrapper.get('#pref-default-reminder').setValue('')
      await wrapper.get('#pref-quiet-start').setValue('22:00')
      await wrapper.get('#pref-quiet-end').setValue('07:00')
      await wrapper.get('[data-day="5"]').trigger('click') // bỏ Thứ Sáu
      await wrapper.get('[data-day="6"]').trigger('click') // thêm Thứ Bảy
      await wrapper.get('form#preferences-form').trigger('submit')

      await vi.waitFor(() => expect(wrapper.text()).toContain('Đã lưu cài đặt.'))
      expect(settingsApi.update).toHaveBeenCalledWith({
        workStartTime: '08:30',
        workEndTime: '17:30',
        workDays: [1, 2, 3, 4, 6],
        defaultReminderMinutes: undefined,
        quietHoursStart: '22:00',
        quietHoursEnd: '07:00',
      })
    })

    it('kiểm tra: giờ yên lặng đủ hai đầu, giờ làm việc hợp lệ, ít nhất một ngày', async () => {
      const { wrapper } = await mountPreferences()

      await wrapper.get('#pref-quiet-start').setValue('22:00')
      await wrapper.get('#pref-work-end').setValue('08:00')
      for (const day of [1, 2, 3, 4, 5]) {
        await wrapper.get(`[data-day="${day}"]`).trigger('click')
      }
      await wrapper.get('form#preferences-form').trigger('submit')

      await vi.waitFor(() =>
        expect(wrapper.get('#pref-quiet-error').text()).toBe(
          'Nhập cả giờ bắt đầu và kết thúc, hoặc bỏ trống cả hai',
        ),
      )
      expect(wrapper.text()).toContain('Giờ kết thúc phải sau giờ bắt đầu')
      expect(wrapper.text()).toContain('Chọn ít nhất một ngày')
      expect(settingsApi.update).not.toHaveBeenCalled()

      // Nút tắt giờ yên lặng xóa cả hai ô
      await wrapper
        .findAll('#preferences-form button')
        .find((b) => b.text() === 'Tắt giờ yên lặng')!
        .trigger('click')
      expect(wrapper.get<HTMLInputElement>('#pref-quiet-start').element.value).toBe('')
    })

    it('lỗi kiểm tra chéo từ server hiện ở ô tương ứng; lỗi khác hiện thông báo chung', async () => {
      vi.mocked(settingsApi.update)
        .mockRejectedValueOnce(
          problemError({
            status: 400,
            code: 'VALIDATION_ERROR',
            errors: [
              { field: 'quietHoursValid', message: 'Cần nhập cả giờ bắt đầu và giờ kết thúc' },
            ],
          }),
        )
        .mockRejectedValueOnce(new Error('Network Error'))
      const { wrapper } = await mountPreferences()

      await wrapper.get('form#preferences-form').trigger('submit')
      await vi.waitFor(() =>
        expect(wrapper.get('#pref-quiet-error').text()).toBe(
          'Cần nhập cả giờ bắt đầu và giờ kết thúc',
        ),
      )

      await wrapper.get('form#preferences-form').trigger('submit')
      await vi.waitFor(() =>
        expect(wrapper.get('#preferences-form [role="alert"]').text()).toBe(
          'Đã có lỗi xảy ra, vui lòng thử lại.',
        ),
      )
    })

    it('lỗi tải cài đặt thì báo và không cho lưu', async () => {
      vi.mocked(settingsApi.get).mockRejectedValue(new Error('Network Error'))
      const { wrapper } = await mountSettings()

      await vi.waitFor(() => expect(wrapper.text()).toContain('Không tải được cài đặt.'))
      const save = wrapper.get('#preferences-form button[type="submit"]')
      expect(save.attributes('disabled')).toBeDefined()
    })
  })

  it('đăng xuất: xóa phiên và về trang đăng nhập, kể cả khi API lỗi', async () => {
    vi.mocked(authApi.logout).mockRejectedValue(new Error('Network Error'))
    const { wrapper, router } = await mountSettings()

    expect(wrapper.get('[data-testid="current-user"]').text()).toBe('Nguyễn Văn A')
    await wrapper.get('[data-testid="logout"]').trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('login'), NAV_WAIT)
    expect(useSessionStore().isAuthenticated).toBe(false)
  })
})
