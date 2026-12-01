import { describe, it, expect, vi, beforeEach } from 'vitest'
import { DOMWrapper, flushPromises } from '@vue/test-utils'
import App from '@/App.vue'
import { mountWithApp, NAV_WAIT } from '@/__tests__/utils'
import { testTask, testTaskPage, testTaskSummary, testTokens } from '@/__tests__/fixtures'
import { dashboardApi } from '@/features/dashboard/api'
import { taskApi } from '@/features/tasks/api'
import { useSessionStore } from '@/stores/session'
import type { DashboardSummary } from '@/api/types'

vi.mock('@/features/dashboard/api', () => ({
  dashboardApi: {
    summary: vi.fn<typeof dashboardApi.summary>(),
    today: vi.fn<typeof dashboardApi.today>(),
    upcoming: vi.fn<typeof dashboardApi.upcoming>(),
  },
}))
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

const body = () => new DOMWrapper(document.body)

function lastSevenDays(counts: number[]) {
  const today = new Date()
  return counts.map((count, index) => {
    const date = new Date(today.getTime() - (counts.length - 1 - index) * 86_400_000)
    return { date: date.toISOString().slice(0, 10), count }
  })
}

const summary: DashboardSummary = {
  counts: { todo: 5, inProgress: 2, overdue: 1, dueToday: 3 },
  completedLast7Days: 9,
  completedByDay: lastSevenDays([1, 0, 2, 3, 0, 1, 2]),
}

const overdue = testTaskSummary({
  id: 'overdue',
  title: 'Báo cáo quý',
  dueAt: '2020-01-01T02:00:00Z',
  overdue: true,
})
const tomorrow = testTaskSummary({
  id: 'tomorrow',
  title: 'Họp nhóm',
  dueAt: new Date(Date.now() + 86_400_000).toISOString(),
})

async function mountDashboard() {
  const result = await mountWithApp(App, '/dashboard')
  useSessionStore().setSession(testTokens())
  await flushPromises()
  return result
}

describe('DashboardPage', () => {
  beforeEach(() => {
    vi.mocked(dashboardApi.summary).mockReset().mockResolvedValue(summary)
    vi.mocked(dashboardApi.today).mockReset().mockResolvedValue([overdue])
    vi.mocked(dashboardApi.upcoming).mockReset().mockResolvedValue([tomorrow])
    vi.mocked(taskApi.changeStatus).mockReset()
    vi.mocked(taskApi.list).mockReset().mockResolvedValue(testTaskPage([]))
  })

  it('hiển thị thẻ số liệu, việc quá hạn được nhấn mạnh và dẫn tới danh sách đã lọc', async () => {
    const { wrapper, router } = await mountDashboard()

    await vi.waitFor(() => expect(wrapper.findAll('[data-testid="stat-tile"]')).toHaveLength(4))
    const values = wrapper.findAll('[data-testid="stat-value"]').map((v) => v.text())
    expect(values).toEqual(['5', '2', '1', '3'])
    expect(wrapper.text()).toContain('Chào A')

    const overdueTile = wrapper.findAll('[data-testid="stat-tile"]')[2]!
    expect(overdueTile.text()).toContain('Quá hạn')
    expect(overdueTile.classes()).toContain('border-destructive/40')
    await overdueTile.trigger('click')
    await vi.waitFor(
      () => expect(router.currentRoute.value.fullPath).toBe('/tasks?overdue=true'),
      NAV_WAIT,
    )
  })

  it('liệt kê việc hôm nay và việc sắp tới theo ngày', async () => {
    const { wrapper } = await mountDashboard()

    await vi.waitFor(() =>
      expect(wrapper.get('[data-testid="today-list"]').text()).toContain('Báo cáo quý'),
    )
    expect(wrapper.get('[data-testid="today-list"]').text()).toContain('Quá hạn')
    const upcoming = wrapper.get('[data-testid="upcoming"]')
    expect(upcoming.get('h3').text()).toBe('Ngày mai')
    expect(upcoming.text()).toContain('Họp nhóm')
    expect(dashboardApi.upcoming).toHaveBeenCalledWith(7)
  })

  it('trạng thái trống', async () => {
    vi.mocked(dashboardApi.today).mockResolvedValue([])
    vi.mocked(dashboardApi.upcoming).mockResolvedValue([])
    vi.mocked(dashboardApi.summary).mockResolvedValue({
      ...summary,
      completedLast7Days: 0,
      completedByDay: lastSevenDays([0, 0, 0, 0, 0, 0, 0]),
    })
    const { wrapper } = await mountDashboard()

    await vi.waitFor(() =>
      expect(wrapper.get('[data-testid="today-empty"]').text()).toContain(
        'Hôm nay không có việc nào đến hạn',
      ),
    )
    expect(wrapper.find('[data-testid="upcoming-empty"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('Chưa có việc nào hoàn thành trong 7 ngày qua.')
  })

  it('biểu đồ 7 cột, chỉ ghi số cho hôm nay, có chú thích và dạng bảng', async () => {
    const { wrapper } = await mountDashboard()

    await vi.waitFor(() => expect(wrapper.findAll('[data-testid="chart-bar"]')).toHaveLength(7))
    const bars = wrapper.findAll('[data-testid="chart-bar"]')
    expect(bars[6]!.attributes('aria-label')).toMatch(/^Hôm nay .*: 2 việc hoàn thành$/)
    expect(bars[6]!.attributes('tabindex')).toBe('0')
    expect(bars[6]!.text()).toContain('2')
    // Cột khác không ghi số trên đầu, chỉ có trong chú thích
    expect(bars[3]!.find('span.font-medium').exists()).toBe(false)
    expect(wrapper.text()).toContain('Tổng cộng 9 việc hoàn thành.')
    expect(wrapper.findAll('table tbody tr')).toHaveLength(7)
  })

  it('tick hoàn thành ngay trên trang Tổng quan', async () => {
    vi.mocked(taskApi.changeStatus).mockResolvedValue(testTask({ id: 'overdue', status: 'DONE' }))
    const { wrapper } = await mountDashboard()
    await vi.waitFor(() => expect(wrapper.find('[data-task-id="overdue"]').exists()).toBe(true))

    await wrapper.get('[data-task-id="overdue"] button[role="checkbox"]').trigger('click')

    await vi.waitFor(() => expect(taskApi.changeStatus).toHaveBeenCalledWith('overdue', 'DONE'))
    await vi.waitFor(() => expect(body().text()).toContain('Đã hoàn thành "Báo cáo quý"'))
    // Sau khi đổi, số liệu và danh sách được tải lại
    await vi.waitFor(() => expect(dashboardApi.summary).toHaveBeenCalledTimes(2))
  })

  it('bấm vào việc thì mở bảng sửa ở trang Công việc', async () => {
    vi.mocked(taskApi.get).mockResolvedValue(testTask({ id: 'overdue', title: 'Báo cáo quý' }))
    const { wrapper, router } = await mountDashboard()
    await vi.waitFor(() => expect(wrapper.find('[data-task-id="overdue"]').exists()).toBe(true))

    await wrapper.get('[data-task-id="overdue"] button:not([role="checkbox"])').trigger('click')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/tasks/overdue'), NAV_WAIT)
  })

  it('nút "Thêm công việc" mở sẵn bảng thêm mới ở trang Công việc', async () => {
    const { wrapper, router } = await mountDashboard()

    await wrapper
      .findAll('a')
      .find((a) => a.text() === 'Thêm công việc')!
      .trigger('click')

    await vi.waitFor(() => expect(body().find('#task-title').exists()).toBe(true), NAV_WAIT)
    await vi.waitFor(() => expect(router.currentRoute.value.query.new).toBeUndefined())
  })

  it('lỗi tải số liệu thì cho thử lại', async () => {
    vi.mocked(dashboardApi.summary).mockRejectedValueOnce(new Error('Network Error'))
    const { wrapper } = await mountDashboard()

    await vi.waitFor(() => expect(wrapper.text()).toContain('Không tải được số liệu.'))
    await wrapper
      .findAll('button')
      .find((b) => b.text() === 'Thử lại')!
      .trigger('click')
    await vi.waitFor(() => expect(wrapper.findAll('[data-testid="stat-tile"]')).toHaveLength(4))
  })
})
