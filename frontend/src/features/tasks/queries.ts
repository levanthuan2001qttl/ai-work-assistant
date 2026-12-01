import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
  type QueryKey,
} from '@tanstack/vue-query'
import { taskApi, type TaskFilters } from './api'
import { dashboardKeys } from '@/features/dashboard/queries'
import { reminderKeys } from '@/features/reminders/queries'
import type {
  CreateTaskRequest,
  TaskPage,
  TaskResponse,
  TaskStatus,
  TaskSummary,
  UpdateTaskRequest,
} from '@/api/types'

export const taskKeys = {
  all: ['tasks'] as const,
  lists: () => [...taskKeys.all, 'list'] as const,
  list: (filters: TaskFilters) => [...taskKeys.lists(), filters] as const,
  detail: (id: string) => [...taskKeys.all, 'detail', id] as const,
}

/**
 * Làm mới mọi nơi hiển thị task: trang Công việc, trang Tổng quan, và lời nhắc (server tính lại khi đổi hạn,
 * hủy khi task đóng).
 */
function refreshTaskViews(queryClient: QueryClient) {
  return Promise.all([
    queryClient.invalidateQueries({ queryKey: taskKeys.lists() }),
    queryClient.invalidateQueries({ queryKey: dashboardKeys.all }),
    queryClient.invalidateQueries({ queryKey: reminderKeys.all }),
  ])
}

export function useTasksQuery(filters: MaybeRefOrGetter<TaskFilters>) {
  return useQuery({
    queryKey: computed(() => taskKeys.list(toValue(filters))),
    queryFn: () => taskApi.list(toValue(filters)),
    // Giữ danh sách cũ trong lúc tải trang/bộ lọc mới để giao diện không nhấp nháy
    placeholderData: keepPreviousData,
  })
}

export function useTaskQuery(id: MaybeRefOrGetter<string | null>) {
  return useQuery({
    queryKey: computed(() => taskKeys.detail(toValue(id) ?? '')),
    queryFn: () => taskApi.get(toValue(id)!),
    enabled: computed(() => !!toValue(id)),
  })
}

export function useCreateTaskMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: CreateTaskRequest) => taskApi.create(body),
    onSuccess: (task) => {
      queryClient.setQueryData(taskKeys.detail(task.id), task)
      return refreshTaskViews(queryClient)
    },
  })
}

export function useUpdateTaskMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: UpdateTaskRequest }) => taskApi.update(id, body),
    onSuccess: (task) => {
      queryClient.setQueryData(taskKeys.detail(task.id), task)
      return refreshTaskViews(queryClient)
    },
  })
}

function withStatus(item: TaskSummary, id: string, status: TaskStatus): TaskSummary {
  if (item.id !== id) return item
  const closed = status === 'DONE' || status === 'CANCELLED'
  return { ...item, status, overdue: closed ? false : item.overdue }
}

/**
 * Đổi trạng thái với cập nhật lạc quan: danh sách ở trang Công việc và trang Tổng quan đổi ngay,
 * lỗi thì trả lại như cũ.
 */
export function useChangeTaskStatusMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: TaskStatus }) =>
      taskApi.changeStatus(id, status),
    onMutate: async ({ id, status }) => {
      await Promise.all([
        queryClient.cancelQueries({ queryKey: taskKeys.lists() }),
        queryClient.cancelQueries({ queryKey: dashboardKeys.all }),
      ])
      const previous: [QueryKey, unknown][] = [
        ...queryClient.getQueriesData<TaskPage>({ queryKey: taskKeys.lists() }),
        ...queryClient.getQueriesData<TaskSummary[]>({ queryKey: dashboardKeys.all }),
      ]
      queryClient.setQueriesData<TaskPage>({ queryKey: taskKeys.lists() }, (page) =>
        page ? { ...page, items: page.items.map((item) => withStatus(item, id, status)) } : page,
      )
      queryClient.setQueriesData<unknown>({ queryKey: dashboardKeys.all }, (data: unknown) =>
        Array.isArray(data)
          ? (data as TaskSummary[]).map((item) => withStatus(item, id, status))
          : data,
      )
      return { previous }
    },
    onError: (_error, _variables, context) => {
      context?.previous.forEach(([key, data]) => queryClient.setQueryData(key, data))
    },
    onSuccess: (task: TaskResponse) => {
      queryClient.setQueryData(taskKeys.detail(task.id), task)
    },
    onSettled: () => refreshTaskViews(queryClient),
  })
}

export function useDeleteTaskMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => taskApi.remove(id),
    onSuccess: (_result, id) => {
      queryClient.removeQueries({ queryKey: taskKeys.detail(id) })
      return refreshTaskViews(queryClient)
    },
  })
}
