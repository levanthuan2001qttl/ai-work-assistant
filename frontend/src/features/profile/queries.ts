import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { profileApi } from './api'
import { useSessionStore } from '@/stores/session'
import { SUPPORTED_LOCALES, setLocale, type AppLocale } from '@/i18n'
import type { ChangePasswordRequest, UpdateProfileRequest, UserResponse } from '@/api/types'

export const profileKeys = {
  all: ['profile'] as const,
  me: () => [...profileKeys.all, 'me'] as const,
}

export function useProfileQuery() {
  return useQuery({ queryKey: profileKeys.me(), queryFn: () => profileApi.getMe() })
}

export function useUpdateProfileMutation() {
  const queryClient = useQueryClient()
  const session = useSessionStore()
  return useMutation({
    mutationFn: (body: UpdateProfileRequest) => profileApi.updateMe(body),
    onSuccess: (user: UserResponse) => {
      queryClient.setQueryData(profileKeys.me(), user)
      session.updateUser(user)
      if (SUPPORTED_LOCALES.includes(user.locale as AppLocale)) {
        setLocale(user.locale as AppLocale)
      }
    },
  })
}

export function useChangePasswordMutation() {
  return useMutation({
    mutationFn: (body: ChangePasswordRequest) => profileApi.changePassword(body),
  })
}
