import { http } from '@/api/client'
import type { UserSettingsRequest, UserSettingsResponse } from '@/api/types'

/** Cài đặt làm việc và nhắc việc (docs/API.md §3.2). */
export const settingsApi = {
  async get(): Promise<UserSettingsResponse> {
    return (await http.get<UserSettingsResponse>('/users/me/settings')).data
  },
  async update(body: UserSettingsRequest): Promise<UserSettingsResponse> {
    return (await http.put<UserSettingsResponse>('/users/me/settings', body)).data
  },
}
