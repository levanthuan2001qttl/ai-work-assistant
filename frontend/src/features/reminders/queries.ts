import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { reminderApi } from './api'
import type { ReminderInput } from '@/api/types'

export const reminderKeys = {
  all: ['reminders'] as const,
  forTask: (taskId: string) => [...reminderKeys.all, taskId] as const,
}

export function useRemindersQuery(taskId: MaybeRefOrGetter<string | null>) {
  return useQuery({
    queryKey: computed(() => reminderKeys.forTask(toValue(taskId) ?? '')),
    queryFn: () => reminderApi.list(toValue(taskId)!),
    enabled: computed(() => !!toValue(taskId)),
  })
}

export function useAddReminderMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ taskId, body }: { taskId: string; body: ReminderInput }) =>
      reminderApi.add(taskId, body),
    onSuccess: (_reminder, { taskId }) =>
      queryClient.invalidateQueries({ queryKey: reminderKeys.forTask(taskId) }),
  })
}

export function useDeleteReminderMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ taskId, reminderId }: { taskId: string; reminderId: string }) =>
      reminderApi.remove(taskId, reminderId),
    // Lỗi (ví dụ lời nhắc vừa được gửi) cũng tải lại để hiện trạng thái mới
    onSettled: (_data, _error, { taskId }) =>
      queryClient.invalidateQueries({ queryKey: reminderKeys.forTask(taskId) }),
  })
}
