import { describe, it, expect, vi, beforeEach } from 'vitest'
import { DOMWrapper, flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp, NAV_WAIT } from '@/__tests__/utils'
import {
  problemError,
  testTask,
  testTaskPage,
  testTaskSummary,
  testTokens,
} from '@/__tests__/fixtures'
import { taskApi } from '@/features/tasks/api'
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
      await vi.waitFor(() => expect(body().text()).toContain('Đã thêm công việc'))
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
})
