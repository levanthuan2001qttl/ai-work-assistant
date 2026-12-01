import { useQuery } from '@tanstack/vue-query'
import { dashboardApi } from './api'

/** Mọi thay đổi task đều làm mới các query này (xem features/tasks/queries.ts). */
export const dashboardKeys = {
  all: ['dashboard'] as const,
  summary: () => [...dashboardKeys.all, 'summary'] as const,
  today: () => [...dashboardKeys.all, 'today'] as const,
  upcoming: (days: number) => [...dashboardKeys.all, 'upcoming', days] as const,
}

export function useDashboardSummaryQuery() {
  return useQuery({ queryKey: dashboardKeys.summary(), queryFn: () => dashboardApi.summary() })
}

export function useTodayTasksQuery() {
  return useQuery({ queryKey: dashboardKeys.today(), queryFn: () => dashboardApi.today() })
}

export function useUpcomingTasksQuery(days = 7) {
  return useQuery({
    queryKey: dashboardKeys.upcoming(days),
    queryFn: () => dashboardApi.upcoming(days),
  })
}
