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
