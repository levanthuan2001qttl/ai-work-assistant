/**
 * Alias cho các type sinh từ OpenAPI (src/api/schema.d.ts).
 * Không sửa schema.d.ts bằng tay: chạy `pnpm gen:api` khi backend đang chạy.
 */
import type { components } from './schema'

type Schemas = components['schemas']

export type UserResponse = Schemas['UserResponse']
export type AuthResponse = Schemas['AuthResponse']
export type RegisterRequest = Schemas['RegisterRequest']
export type LoginRequest = Schemas['LoginRequest']
export type UpdateProfileRequest = Schemas['UpdateProfileRequest']
export type ChangePasswordRequest = Schemas['ChangePasswordRequest']
export type UserSettingsRequest = Schemas['UserSettingsRequest']
export type UserSettingsResponse = Schemas['UserSettingsResponse']

export type TaskResponse = Schemas['TaskResponse']
export type TaskSummary = Schemas['TaskSummaryResponse']
export type TaskPage = Schemas['PageResponseTaskSummaryResponse']
export type CreateTaskRequest = Schemas['CreateTaskRequest']
export type UpdateTaskRequest = Schemas['UpdateTaskRequest']
export type TaskStatus = TaskResponse['status']
export type TaskPriority = TaskResponse['priority']

export type ReminderInput = Schemas['ReminderInput']
export type ReminderResponse = Schemas['ReminderResponse']
export type ReminderStatus = ReminderResponse['status']

export type DashboardSummary = Schemas['DashboardSummaryResponse']
export type DailyCompletion = Schemas['DailyCompletionResponse']

export const TASK_STATUSES: readonly TaskStatus[] = ['TODO', 'IN_PROGRESS', 'DONE', 'CANCELLED']
export const TASK_PRIORITIES: readonly TaskPriority[] = ['URGENT', 'HIGH', 'MEDIUM', 'LOW']
