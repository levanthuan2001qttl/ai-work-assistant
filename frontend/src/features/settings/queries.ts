import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { settingsApi } from './api'
import type { UserSettingsRequest } from '@/api/types'

export const settingsKeys = {
  all: ['settings'] as const,
}

export function useSettingsQuery() {
  return useQuery({
    queryKey: settingsKeys.all,
    queryFn: () => settingsApi.get(),
    staleTime: 5 * 60_000,
  })
}

export function useUpdateSettingsMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: UserSettingsRequest) => settingsApi.update(body),
    onSuccess: (settings) => queryClient.setQueryData(settingsKeys.all, settings),
  })
}
