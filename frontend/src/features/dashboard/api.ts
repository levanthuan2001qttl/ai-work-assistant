import { http } from '@/api/client'
import type { DashboardSummary, TaskSummary } from '@/api/types'

/** Trang Tổng quan (docs/API.md §3.5). "Hôm nay" tính theo múi giờ trong hồ sơ người dùng. */
export const dashboardApi = {
  async summary(): Promise<DashboardSummary> {
    return (await http.get<DashboardSummary>('/dashboard/summary')).data
  },
  async today(): Promise<TaskSummary[]> {
    return (await http.get<TaskSummary[]>('/dashboard/today')).data
  },
  async upcoming(days = 7): Promise<TaskSummary[]> {
    return (await http.get<TaskSummary[]>('/dashboard/upcoming', { params: { days } })).data
  },
}
