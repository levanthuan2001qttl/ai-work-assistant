import { AxiosError, type AxiosResponse } from 'axios'
import type { AuthResponse, UserResponse } from '@/api/types'
import type { ProblemDetail } from '@/api/problem'

/** Lỗi Axios với body ProblemDetail, giống lỗi backend trả về. */
export function problemError(problem: Partial<ProblemDetail> & { status: number; code: string }) {
  return new AxiosError('Request failed', 'ERR_BAD_REQUEST', undefined, null, {
    status: problem.status,
    data: problem,
  } as AxiosResponse)
}

export function testUser(overrides: Partial<UserResponse> = {}): UserResponse {
  return {
    id: '0193a1b2-0000-7000-8000-000000000001',
    email: 'a@example.com',
    fullName: 'Nguyễn Văn A',
    timezone: 'Asia/Ho_Chi_Minh',
    locale: 'vi',
    role: 'USER',
    createdAt: '2026-12-01T00:00:00Z',
    ...overrides,
  }
}

export function testTokens(overrides: Partial<AuthResponse> = {}): AuthResponse {
  return {
    accessToken: 'access-token',
    tokenType: 'Bearer',
    expiresIn: 900,
    user: testUser(),
    ...overrides,
  }
}
