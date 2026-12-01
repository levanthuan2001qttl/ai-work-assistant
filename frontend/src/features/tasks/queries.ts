import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { taskApi, type TaskFilters } from './api'
import type {
  CreateTaskRequest,
  TaskPage,
  TaskResponse,
  TaskStatus,
  UpdateTaskRequest,
} from '@/api/types'

export const taskKeys = {
  all: ['tasks'] as const,
  lists: () => [...taskKeys.all, 'list'] as const,
  list: (filters: TaskFilters) => [...taskKeys.lists(), filters] as const,
  detail: (id: string) => [...taskKeys.all, 'detail', id] as const,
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
      return queryClient.invalidateQueries({ queryKey: taskKeys.lists() })
    },
  })
}

export function useUpdateTaskMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: UpdateTaskRequest }) => taskApi.update(id, body),
    onSuccess: (task) => {
      queryClient.setQueryData(taskKeys.detail(task.id), task)
      return queryClient.invalidateQueries({ queryKey: taskKeys.lists() })
    },
  })
}

/** Đổi trạng thái với cập nhật lạc quan: giao diện đổi ngay, lỗi thì trả lại như cũ. */
export function useChangeTaskStatusMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: TaskStatus }) =>
      taskApi.changeStatus(id, status),
    onMutate: async ({ id, status }) => {
      await queryClient.cancelQueries({ queryKey: taskKeys.lists() })
      const previous = queryClient.getQueriesData<TaskPage>({ queryKey: taskKeys.lists() })
      queryClient.setQueriesData<TaskPage>({ queryKey: taskKeys.lists() }, (page) =>
        page
          ? {
              ...page,
              items: page.items.map((item) =>
                item.id === id
                  ? {
                      ...item,
                      status,
                      overdue: status === 'DONE' || status === 'CANCELLED' ? false : item.overdue,
                    }
                  : item,
              ),
            }
          : page,
      )
      return { previous }
    },
    onError: (_error, _variables, context) => {
      context?.previous.forEach(([key, data]) => queryClient.setQueryData(key, data))
    },
    onSuccess: (task: TaskResponse) => {
      queryClient.setQueryData(taskKeys.detail(task.id), task)
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: taskKeys.lists() }),
  })
}

export function useDeleteTaskMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => taskApi.remove(id),
    onSuccess: (_result, id) => {
      queryClient.removeQueries({ queryKey: taskKeys.detail(id) })
      return queryClient.invalidateQueries({ queryKey: taskKeys.lists() })
    },
  })
}
