import { describe, it, expect, vi, beforeEach } from 'vitest'
import { DOMWrapper, flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp, NAV_WAIT } from '@/__tests__/utils'
import {
  problemError,
  testReminder,
  testSettings,
  testTask,
  testTaskPage,
  testTaskSummary,
  testTokens,
} from '@/__tests__/fixtures'
import { taskApi } from '@/features/tasks/api'
import { reminderApi } from '@/features/reminders/api'
import { settingsApi } from '@/features/settings/api'
import { useSessionStore } from '@/stores/session'

vi.mock('@/features/tasks/api', () => ({
  taskApi: {
    list: vi.fn<typeof taskApi.list>(),
    get: vi.fn<typeof taskApi.get>(),
    create: vi.fn<typeof taskApi.create>(),
    update: vi.fn<typeof taskApi.update>(),
    changeStatus: vi.fn<typeof taskApi.changeStatus>(),
    remove: vi.fn<typeof taskApi.remove>(),
  },
}))
vi.mock('@/features/reminders/api', () => ({
  reminderApi: {
    list: vi.fn<typeof reminderApi.list>(),
    add: vi.fn<typeof reminderApi.add>(),
    remove: vi.fn<typeof reminderApi.remove>(),
  },
}))
vi.mock('@/features/settings/api', () => ({
  settingsApi: {
    get: vi.fn<typeof settingsApi.get>(),
    update: vi.fn<typeof settingsApi.update>(),
  },
}))

/** Bảng sửa và hộp thoại được dựng ngoài component (teleport) nên tìm trên toàn trang. */
const body = () => new DOMWrapper(document.body)

async function mountTasks(path = '/tasks') {
  const result = await mountWithApp(App, path)
  useSessionStore().setSession(testTokens())
  await flushPromises()
  return result
}

const overdue = testTaskSummary({
  id: 'task-overdue',
  title: 'Báo cáo quý',
  priority: 'URGENT',
  dueAt: '2020-01-01T02:00:00Z',
  overdue: true,
})
const noDue = testTaskSummary({ id: 'task-nodue', title: 'Đọc sách', priority: 'LOW', dueAt: null })

describe('TasksPage', () => {
  beforeEach(() => {
    vi.mocked(taskApi.list)
      .mockReset()
      .mockResolvedValue(testTaskPage([overdue, noDue]))
    vi.mocked(taskApi.get).mockReset()
    vi.mocked(taskApi.create).mockReset()
    vi.mocked(taskApi.update).mockReset()
    vi.mocked(taskApi.changeStatus).mockReset()
    vi.mocked(taskApi.remove).mockReset()
    vi.mocked(reminderApi.list).mockReset().mockResolvedValue([])
    vi.mocked(reminderApi.add).mockReset()
    vi.mocked(reminderApi.remove).mockReset()
    vi.mocked(settingsApi.get).mockReset().mockResolvedValue(testSettings())
  })

  describe('danh sách', () => {
    it('hiển thị task, đánh dấu quá hạn và mặc định lọc việc chưa xong', async () => {
      const { wrapper } = await mountTasks()

      await vi.waitFor(() => expect(wrapper.findAll('[data-task-id]')).toHaveLength(2))
      expect(taskApi.list).toHaveBeenCalledWith(
        expect.objectContaining({ status: ['TODO', 'IN_PROGRESS'], sort: 'dueAt,asc', page: 0 }),
      )
      const first = wrapper.get('[data-task-id="task-overdue"]')
      expect(first.text()).toContain('Báo cáo quý')
      expect(first.get('[data-testid="task-due"]').text()).toContain('Quá hạn')
      expect(first.get('[data-priority="URGENT"]').text()).toBe('Khẩn cấp')
      expect(wrapper.get('[data-task-id="task-nodue"]').text()).toContain('Không có hạn')
    })

    it('đổi bộ lọc thì tải lại và ghi vào URL', async () => {
      const { wrapper, router } = await mountTasks()
      await flushPromises()

      await wrapper.get('#task-view').setValue('all')
      await wrapper.get('#task-priority-filter').setValue('HIGH')

      await vi.waitFor(() =>
        expect(taskApi.list).toHaveBeenLastCalledWith(
          expect.objectContaining({ status: undefined, priority: ['HIGH'] }),
        ),
      )
      await vi.waitFor(() =>
        expect(router.currentRoute.value.query).toEqual({ view: 'all', priority: 'HIGH' }),
      )
    })

    it('đọc bộ lọc từ URL (ví dụ link "Quá hạn" từ Dashboard)', async () => {
      await mountTasks('/tasks?overdue=true')

      await vi.waitFor(() =>
        expect(taskApi.list).toHaveBeenCalledWith(expect.objectContaining({ overdue: true })),
      )
    })

    it('tìm kiếm chờ người dùng ngừng gõ rồi mới gọi API', async () => {
      const { wrapper } = await mountTasks()
      await flushPromises()
      vi.mocked(taskApi.list).mockClear()

      await wrapper.get('#task-search').setValue('báo')
      await wrapper.get('#task-search').setValue('báo cáo')

      await vi.waitFor(() =>
        expect(taskApi.list).toHaveBeenCalledWith(expect.objectContaining({ q: 'báo cáo' })),
      )
      expect(taskApi.list).not.toHaveBeenCalledWith(expect.objectContaining({ q: 'báo' }))
    })

    it('trống: gợi ý thêm việc; trống do bộ lọc: cho xóa bộ lọc', async () => {
      vi.mocked(taskApi.list).mockResolvedValue(testTaskPage([]))
      const { wrapper } = await mountTasks()

      await vi.waitFor(() => expect(wrapper.text()).toContain('Chưa có công việc nào'))

      await wrapper.get('#task-priority-filter').setValue('LOW')
      await vi.waitFor(() => expect(wrapper.text()).toContain('Không có công việc phù hợp'))
      const clear = wrapper.findAll('button').find((b) => b.text() === 'Xóa bộ lọc')!
      await clear.trigger('click')
      await vi.waitFor(() => expect(wrapper.text()).toContain('Chưa có công việc nào'))
    })

    it('lỗi tải thì cho thử lại', async () => {
      vi.mocked(taskApi.list).mockRejectedValueOnce(new Error('Network Error'))
      const { wrapper } = await mountTasks()

      await vi.waitFor(() =>
        expect(wrapper.get('[role="alert"]').text()).toContain(
          'Không tải được danh sách công việc.',
        ),
      )
      await wrapper
        .findAll('button')
        .find((b) => b.text() === 'Thử lại')!
        .trigger('click')
      await vi.waitFor(() => expect(wrapper.findAll('[data-task-id]')).toHaveLength(2))
    })

    it('phân trang', async () => {
      vi.mocked(taskApi.list).mockResolvedValue(
        testTaskPage([overdue], { totalItems: 21, totalPages: 2 }),
      )
      const { wrapper } = await mountTasks()

      await vi.waitFor(() => expect(wrapper.text()).toContain('Trang 1/2'))
      await wrapper
        .findAll('button')
        .find((b) => b.text() === 'Trang sau')!
        .trigger('click')
      await vi.waitFor(() =>
        expect(taskApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 })),
      )
    })
  })

  describe('đánh dấu hoàn thành', () => {
    it('tick thì đổi trạng thái ngay, có nút hoàn tác', async () => {
      vi.mocked(taskApi.changeStatus).mockResolvedValue(testTask({ status: 'DONE' }))
      const { wrapper } = await mountTasks()
      await vi.waitFor(() => expect(wrapper.findAll('[data-task-id]')).toHaveLength(2))

      await wrapper.get('[data-task-id="task-overdue"] button[role="checkbox"]').trigger('click')

      await vi.waitFor(() =>
        expect(taskApi.changeStatus).toHaveBeenCalledWith('task-overdue', 'DONE'),
      )
      await vi.waitFor(() => expect(body().text()).toContain('Đã hoàn thành "Báo cáo quý"'))
      const undo = body()
        .findAll('button')
        .find((b) => b.text() === 'Hoàn tác')!
      await undo.trigger('click')
      await vi.waitFor(() =>
        expect(taskApi.changeStatus).toHaveBeenLastCalledWith('task-overdue', 'TODO'),
      )
    })

    it('lỗi thì trả lại trạng thái cũ và báo lỗi', async () => {
      vi.mocked(taskApi.changeStatus).mockRejectedValue(new Error('Network Error'))
      const { wrapper } = await mountTasks()
      await vi.waitFor(() => expect(wrapper.findAll('[data-task-id]')).toHaveLength(2))

      await wrapper.get('[data-task-id="task-overdue"] button[role="checkbox"]').trigger('click')

      await vi.waitFor(() => expect(body().text()).toContain('Đã có lỗi xảy ra'))
      expect(
        wrapper
          .get('[data-task-id="task-overdue"] button[role="checkbox"]')
          .attributes('aria-checked'),
      ).toBe('false')
    })
  })

  describe('thêm công việc', () => {
    it('kiểm tra dữ liệu, rồi tạo với hạn tính theo múi giờ người dùng', async () => {
      vi.mocked(taskApi.create).mockResolvedValue(testTask())
      const { wrapper } = await mountTasks()

      await wrapper
        .findAll('button')
        .find((b) => b.text() === 'Thêm công việc')!
        .trigger('click')
      await vi.waitFor(() => expect(body().find('#task-title').exists()).toBe(true))

      await body().get('form#task-form').trigger('submit')
      await vi.waitFor(() => expect(body().text()).toContain('Không được để trống'))
      expect(taskApi.create).not.toHaveBeenCalled()

      await body().get('#task-title').setValue('Họp nhóm')
      await body()
        .findAll('button')
        .find((b) => b.text() === 'Ngày mai 09:00')!
        .trigger('click')
      await body().get('#task-estimate').setValue('30')
      await body().get('form#task-form').trigger('submit')

      await vi.waitFor(() => expect(taskApi.create).toHaveBeenCalled())
      const sent = vi.mocked(taskApi.create).mock.calls[0]![0]
      expect(sent).toMatchObject({ title: 'Họp nhóm', priority: 'MEDIUM', estimatedMinutes: 30 })
      // 09:00 giờ Việt Nam = 02:00 UTC
      expect(sent.dueAt).toMatch(/T02:00:00\.000Z$/)
      // Mặc định: lời nhắc theo cài đặt (server tự tạo)
      expect(sent.reminders).toBeUndefined()
      await vi.waitFor(() => expect(body().text()).toContain('Đã thêm công việc'))
    })

    async function openCreate() {
      const { wrapper } = await mountTasks()
      await wrapper
        .findAll('button')
        .find((b) => b.text() === 'Thêm công việc')!
        .trigger('click')
      await vi.waitFor(() => expect(body().find('#task-reminder').exists()).toBe(true))
      await body().get('#task-title').setValue('Họp nhóm')
      return wrapper
    }

    const reminderOption = (value: string) =>
      body().get<HTMLOptionElement>(`#task-reminder option[value="${value}"]`)

    it('chọn nhắc việc: theo cài đặt, không nhắc, hoặc trước hạn (cần có hạn)', async () => {
      vi.mocked(taskApi.create).mockResolvedValue(testTask())
      await openCreate()

      await vi.waitFor(() =>
        expect(reminderOption('default').text()).toBe('Theo cài đặt (trước hạn 30 phút)'),
      )
      expect(reminderOption('60').text()).toBe('Trước hạn 1 giờ')
      expect(reminderOption('1440').text()).toBe('Trước hạn 1 ngày')
      // Chưa có hạn: không chọn được nhắc trước hạn
      expect(reminderOption('60').element.disabled).toBe(true)
      expect(body().text()).toContain('Đặt hạn chót để chọn nhắc trước hạn.')

      await body()
        .findAll('button')
        .find((b) => b.text() === 'Ngày mai 09:00')!
        .trigger('click')
      expect(reminderOption('60').element.disabled).toBe(false)
      await body().get('#task-reminder').setValue('60')
      await body().get('form#task-form').trigger('submit')

      await vi.waitFor(() => expect(taskApi.create).toHaveBeenCalled())
      expect(vi.mocked(taskApi.create).mock.calls[0]![0].reminders).toEqual([
        { type: 'BEFORE_DUE', offsetMinutes: 60 },
      ])
    })

    it('"Không nhắc" gửi danh sách rỗng; bỏ hạn thì quay về theo cài đặt', async () => {
      vi.mocked(taskApi.create).mockResolvedValue(testTask())
      vi.mocked(settingsApi.get).mockResolvedValue(testSettings({ defaultReminderMinutes: null }))
      await openCreate()
      await vi.waitFor(() =>
        expect(reminderOption('default').text()).toBe('Theo cài đặt (không nhắc)'),
      )

      await body().get('#task-due').setValue('2030-12-04T15:00')
      await body().get('#task-reminder').setValue('15')
      await body().get('#task-due').setValue('')
      await vi.waitFor(() =>
        expect(body().get<HTMLSelectElement>('#task-reminder').element.value).toBe('default'),
      )

      await body().get('#task-reminder').setValue('none')
      await body().get('form#task-form').trigger('submit')

      await vi.waitFor(() => expect(taskApi.create).toHaveBeenCalled())
      expect(vi.mocked(taskApi.create).mock.calls[0]![0].reminders).toEqual([])
    })

    it('lỗi lời nhắc từ server hiện dưới ô "Nhắc việc"', async () => {
      vi.mocked(taskApi.create).mockRejectedValue(
        problemError({
          status: 400,
          code: 'VALIDATION_ERROR',
          errors: [
            {
              field: 'reminders[0].offsetMinutes',
              message: 'Thời điểm nhắc đã qua, hãy chọn thời điểm trong tương lai',
            },
          ],
        }),
      )
      await openCreate()
      await body().get('#task-due').setValue('2030-12-04T15:00')
      await body().get('#task-reminder').setValue('1440')
      await body().get('form#task-form').trigger('submit')

      await vi.waitFor(() =>
        expect(body().get('#task-reminder-error').text()).toBe(
          'Thời điểm nhắc đã qua, hãy chọn thời điểm trong tương lai',
        ),
      )
    })

    it('phím tắt N mở bảng thêm công việc', async () => {
      await mountTasks()

      document.body.dispatchEvent(new KeyboardEvent('keydown', { key: 'n', bubbles: true }))

      await vi.waitFor(() => expect(body().find('#task-title').exists()).toBe(true))
    })
  })

  describe('sửa công việc (/tasks/:id)', () => {
    it('mở theo URL, lưu thay đổi kèm version và trạng thái', async () => {
      vi.mocked(taskApi.get).mockResolvedValue(testTask({ id: 'task-1', title: 'Cũ', version: 3 }))
      vi.mocked(taskApi.update).mockResolvedValue(
        testTask({ id: 'task-1', title: 'Mới', version: 4 }),
      )
      vi.mocked(taskApi.changeStatus).mockResolvedValue(testTask({ id: 'task-1', status: 'DONE' }))
      const { router } = await mountTasks('/tasks/task-1')

      await vi.waitFor(() =>
        expect(body().get<HTMLInputElement>('#task-title').element.value).toBe('Cũ'),
      )
      // Hạn 08:00 UTC hiển thị 15:00 giờ Việt Nam
      expect(body().get<HTMLInputElement>('#task-due').element.value).toBe('2030-12-04T15:00')

      await body().get('#task-title').setValue('Mới')
      await body().get('#task-status').setValue('DONE')
      await body().get('form#task-form').trigger('submit')

      await vi.waitFor(() =>
        expect(taskApi.update).toHaveBeenCalledWith(
          'task-1',
          expect.objectContaining({ title: 'Mới', version: 3, dueAt: '2030-12-04T08:00:00.000Z' }),
        ),
      )
      await vi.waitFor(() => expect(taskApi.changeStatus).toHaveBeenCalledWith('task-1', 'DONE'))
      await vi.waitFor(() => expect(router.currentRoute.value.params.id ?? '').toBe(''), NAV_WAIT)
    })

    it('xung đột phiên bản: báo và cho tải lại', async () => {
      vi.mocked(taskApi.get).mockResolvedValue(testTask({ id: 'task-1', title: 'Cũ' }))
      vi.mocked(taskApi.update).mockRejectedValue(
        problemError({ status: 409, code: 'VERSION_CONFLICT', title: 'Xung đột' }),
      )
      await mountTasks('/tasks/task-1')
      await vi.waitFor(() =>
        expect(body().get<HTMLInputElement>('#task-title').element.value).toBe('Cũ'),
      )

      await body().get('form#task-form').trigger('submit')

      await vi.waitFor(() => expect(body().text()).toContain('vừa được sửa ở nơi khác'))
      vi.mocked(taskApi.get).mockResolvedValue(testTask({ id: 'task-1', title: 'Bản mới nhất' }))
      await body()
        .findAll('button')
        .find((b) => b.text() === 'Tải lại')!
        .trigger('click')
      await vi.waitFor(() =>
        expect(body().get<HTMLInputElement>('#task-title').element.value).toBe('Bản mới nhất'),
      )
    })

    it('xóa sau khi xác nhận', async () => {
      vi.mocked(taskApi.get).mockResolvedValue(testTask({ id: 'task-1', title: 'Xóa tôi' }))
      vi.mocked(taskApi.remove).mockResolvedValue()
      await mountTasks('/tasks/task-1')
      await vi.waitFor(() =>
        expect(body().get<HTMLInputElement>('#task-title').element.value).toBe('Xóa tôi'),
      )

      await body()
        .findAll('button')
        .find((b) => b.text() === 'Xóa')!
        .trigger('click')
      await vi.waitFor(() => expect(body().text()).toContain('"Xóa tôi" sẽ bị xóa khỏi danh sách.'))
      const confirm = body()
        .findAll('[role="alertdialog"] button')
        .find((b) => b.text() === 'Xóa')!
      await confirm.trigger('click')

      await vi.waitFor(() => expect(taskApi.remove).toHaveBeenCalledWith('task-1'))
      await vi.waitFor(() => expect(body().text()).toContain('Đã xóa công việc'))
    })
  })

  describe('lời nhắc (trong bảng sửa)', () => {
    async function openTask(task = testTask({ id: 'task-1' })) {
      vi.mocked(taskApi.get).mockResolvedValue(task)
      await mountTasks('/tasks/task-1')
      await vi.waitFor(() => expect(body().find('#task-reminders-heading').exists()).toBe(true))
    }

    const reminderRow = (id: string) => body().get(`[data-reminder-id="${id}"]`)

    it('hiển thị trạng thái, giờ gửi bị hoãn và lý do chưa gửi được', async () => {
      vi.mocked(reminderApi.list).mockResolvedValue([
        testReminder({ id: 'r-pending' }),
        testReminder({
          id: 'r-deferred',
          type: 'ABSOLUTE',
          offsetMinutes: null,
          remindAt: '2030-12-03T16:00:00Z', // 23:00 giờ Việt Nam
          scheduledAt: '2030-12-04T00:00:00Z', // 07:00 sáng hôm sau
        }),
        testReminder({
          id: 'r-failed',
          status: 'FAILED',
          scheduledAt: null,
          failureReason: 'NO_CHANNEL',
        }),
        testReminder({ id: 'r-sent', status: 'SENT', scheduledAt: null }),
        testReminder({
          id: 'r-retry',
          scheduledAt: '2030-12-04T07:35:00Z',
          attemptCount: 2,
        }),
      ])
      await openTask()

      await vi.waitFor(() => expect(body().findAll('[data-reminder-id]')).toHaveLength(5))
      expect(reminderRow('r-retry').text()).toContain('Gửi lỗi, sẽ thử lại lúc 04/12/2030 14:35')
      expect(reminderRow('r-pending').text()).toContain('Trước hạn 30 phút · 04/12/2030 14:30')
      expect(reminderRow('r-pending').get('[data-status]').text()).toBe('Đang chờ')
      expect(reminderRow('r-deferred').text()).toContain('Nhắc lúc 03/12/2030 23:00')
      expect(reminderRow('r-deferred').text()).toContain(
        'Hoãn tới 04/12/2030 07:00 do giờ yên lặng',
      )
      expect(reminderRow('r-failed').text()).toContain('Chưa gửi được')
      expect(reminderRow('r-failed').text()).toContain('Chưa kết nối kênh nhận thông báo')
      // Chỉ xóa được lời nhắc đang chờ
      expect(reminderRow('r-sent').find('button').exists()).toBe(false)
      expect(body().text()).toContain('Telegram')
    })

    it('thêm nhắc trước hạn và nhắc vào lúc cụ thể', async () => {
      vi.mocked(reminderApi.add).mockResolvedValue(testReminder())
      await openTask()
      await vi.waitFor(() => expect(body().text()).toContain('Chưa có lời nhắc nào.'))

      expect(body().get<HTMLSelectElement>('#reminder-choice').element.value).toBe('60')
      await body()
        .findAll('button')
        .find((b) => b.text() === 'Thêm')!
        .trigger('click')
      await vi.waitFor(() =>
        expect(reminderApi.add).toHaveBeenCalledWith('task-1', {
          type: 'BEFORE_DUE',
          offsetMinutes: 60,
        }),
      )
      await vi.waitFor(() => expect(body().text()).toContain('Đã thêm lời nhắc'))

      await body().get('#reminder-choice').setValue('at')
      const add = body()
        .findAll('button')
        .find((b) => b.text() === 'Thêm')!
      await add.trigger('click')
      await vi.waitFor(() => expect(body().text()).toContain('Chọn ngày giờ nhắc'))

      await body().get('#reminder-at').setValue('2030-12-03T21:00')
      await add.trigger('click')
      // 21:00 giờ Việt Nam = 14:00 UTC
      await vi.waitFor(() =>
        expect(reminderApi.add).toHaveBeenLastCalledWith('task-1', {
          type: 'ABSOLUTE',
          remindAt: '2030-12-03T14:00:00.000Z',
        }),
      )
      // Tải lại danh sách sau mỗi lần thêm
      await vi.waitFor(() => expect(reminderApi.list).toHaveBeenCalledTimes(3))
    })

    it('báo lỗi của server khi thêm', async () => {
      vi.mocked(reminderApi.add).mockRejectedValue(
        problemError({
          status: 400,
          code: 'VALIDATION_ERROR',
          errors: [{ field: 'offsetMinutes', message: 'Thời điểm nhắc đã qua' }],
        }),
      )
      await openTask()

      await body()
        .findAll('button')
        .find((b) => b.text() === 'Thêm')!
        .trigger('click')

      await vi.waitFor(() =>
        expect(
          body().get('#task-reminders-heading').element.closest('section')!.textContent,
        ).toContain('Thời điểm nhắc đã qua'),
      )
    })

    it('xóa lời nhắc đang chờ; lỗi thì báo', async () => {
      vi.mocked(reminderApi.list).mockResolvedValue([testReminder({ id: 'r-1' })])
      vi.mocked(reminderApi.remove)
        .mockResolvedValueOnce()
        .mockRejectedValueOnce(
          problemError({
            status: 409,
            code: 'REMINDER_NOT_PENDING',
            title: 'Lời nhắc đã gửi hoặc đã hủy nên không thể xóa',
          }),
        )
      await openTask()
      await vi.waitFor(() => expect(body().find('[data-reminder-id="r-1"]').exists()).toBe(true))

      const deleteButton = () =>
        body().get('[data-reminder-id="r-1"] button[aria-label^="Xóa lời nhắc"]')
      await deleteButton().trigger('click')
      await vi.waitFor(() => expect(reminderApi.remove).toHaveBeenCalledWith('task-1', 'r-1'))
      await vi.waitFor(() => expect(body().text()).toContain('Đã xóa lời nhắc'))

      await deleteButton().trigger('click')
      await vi.waitFor(() =>
        expect(body().text()).toContain('Lời nhắc đã gửi hoặc đã hủy nên không thể xóa'),
      )
    })

    it('task đã xong thì không cho thêm', async () => {
      await openTask(testTask({ id: 'task-1', status: 'DONE' }))
      await vi.waitFor(() =>
        expect(body().text()).toContain(
          'Công việc đã xong hoặc đã hủy nên không thể thêm lời nhắc.',
        ),
      )
      expect(body().find('#reminder-choice').exists()).toBe(false)
    })

    it('đủ 5 lời nhắc đang chờ thì không cho thêm', async () => {
      vi.mocked(reminderApi.list).mockResolvedValue(
        Array.from({ length: 5 }, (_, i) => testReminder({ id: `r-${i}` })),
      )
      await openTask()
      await vi.waitFor(() =>
        expect(body().text()).toContain('Mỗi công việc có tối đa 5 lời nhắc đang chờ.'),
      )
    })

    it('task không có hạn: chỉ nhắc vào lúc cụ thể', async () => {
      await openTask(testTask({ id: 'task-1', dueAt: null }))
      await vi.waitFor(() => expect(body().find('#reminder-choice').exists()).toBe(true))

      expect(body().get<HTMLSelectElement>('#reminder-choice').element.value).toBe('at')
      expect(
        body().get<HTMLOptionElement>('#reminder-choice option[value="60"]').element.disabled,
      ).toBe(true)
      expect(body().text()).toContain('Đặt hạn chót để chọn nhắc trước hạn.')
    })

    it('lỗi tải lời nhắc thì báo', async () => {
      vi.mocked(reminderApi.list).mockRejectedValue(new Error('Network Error'))
      await openTask()
      await vi.waitFor(() => expect(body().text()).toContain('Không tải được lời nhắc.'))
    })
  })
})
