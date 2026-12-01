import { http } from '@/api/client'
import type { AuthResponse, LoginRequest, RegisterRequest } from '@/api/types'

/** API xác thực (docs/API.md §3.1). Refresh token nằm trong cookie HttpOnly, trình duyệt tự gửi. */
export const authApi = {
  async register(body: RegisterRequest): Promise<AuthResponse> {
    return (await http.post<AuthResponse>('/auth/register', body)).data
  },
  async login(body: LoginRequest): Promise<AuthResponse> {
    return (await http.post<AuthResponse>('/auth/login', body)).data
  },
  async logout(): Promise<void> {
    await http.post('/auth/logout')
  },
}
