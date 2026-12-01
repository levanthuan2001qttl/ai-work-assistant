import { AxiosError, type AxiosResponse } from 'axios'
import type { AuthResponse, TaskPage, TaskResponse, TaskSummary, UserResponse } from '@/api/types'

export function testTask(overrides: Partial<TaskResponse> = {}): TaskResponse {
  return {
    id: '0193a1c4-0000-7000-8000-000000000001',
    title: 'Gửi báo cáo tuần',
    description: 'Tổng hợp tiến độ',
    status: 'TODO',
    priority: 'HIGH',
    dueAt: '2030-12-04T08:00:00Z',
    startAt: null,
    estimatedMinutes: 45,
    startedAt: null,
    completedAt: null,
    overdue: false,
    source: 'WEB',
    version: 3,
    createdAt: '2026-12-01T00:00:00Z',
    updatedAt: '2026-12-01T00:00:00Z',
    ...overrides,
  }
}

export function testTaskSummary(overrides: Partial<TaskSummary> = {}): TaskSummary {
  const { description: _d, startAt: _s, startedAt: _st, source: _src, ...summary } = testTask()
  return { ...summary, ...overrides }
}

export function testTaskPage(items: TaskSummary[], overrides: Partial<TaskPage> = {}): TaskPage {
  return { items, page: 0, size: 20, totalItems: items.length, totalPages: 1, ...overrides }
}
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
