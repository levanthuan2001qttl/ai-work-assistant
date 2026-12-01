import { http } from '@/api/client'
import type { ChangePasswordRequest, UpdateProfileRequest, UserResponse } from '@/api/types'

/** Hồ sơ người dùng hiện tại (docs/API.md §3.2). */
export const profileApi = {
  async getMe(): Promise<UserResponse> {
    return (await http.get<UserResponse>('/users/me')).data
  },
  async updateMe(body: UpdateProfileRequest): Promise<UserResponse> {
    return (await http.put<UserResponse>('/users/me', body)).data
  },
  async changePassword(body: ChangePasswordRequest): Promise<void> {
    await http.put('/users/me/password', body)
  },
}
