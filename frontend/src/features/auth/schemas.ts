import { z } from 'zod'

type Translate = (key: string) => string

/** Cùng quy tắc với backend (PasswordPolicy): 8–64 ký tự, có chữ và số. */
const PASSWORD_PATTERN = /^(?=.*\p{L})(?=.*\d).{8,64}$/u

export function loginSchema(t: Translate) {
  return z.object({
    email: z.string().trim().min(1, t('validation.required')),
    password: z.string().min(1, t('validation.required')),
  })
}

export function registerSchema(t: Translate) {
  return z.object({
    fullName: z.string().trim().min(1, t('validation.required')).max(100, t('validation.tooLong')),
    email: z.email(t('validation.email')).max(255, t('validation.tooLong')),
    password: z.string().regex(PASSWORD_PATTERN, t('validation.password')),
    timezone: z.string().min(1, t('validation.required')),
  })
}

export type LoginForm = z.infer<ReturnType<typeof loginSchema>>
export type RegisterForm = z.infer<ReturnType<typeof registerSchema>>

export { PASSWORD_PATTERN }
