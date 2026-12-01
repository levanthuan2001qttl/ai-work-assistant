import { z } from 'zod'
import { PASSWORD_PATTERN } from '@/features/auth/schemas'

type Translate = (key: string) => string

export function profileSchema(t: Translate) {
  return z.object({
    fullName: z.string().trim().min(1, t('validation.required')).max(100, t('validation.tooLong')),
    timezone: z.string().min(1, t('validation.required')),
    locale: z.enum(['vi', 'en']),
  })
}

export function changePasswordSchema(t: Translate) {
  return z
    .object({
      currentPassword: z.string().min(1, t('validation.required')),
      newPassword: z.string().regex(PASSWORD_PATTERN, t('validation.password')),
      confirmPassword: z.string(),
    })
    .refine((v) => v.newPassword === v.confirmPassword, {
      path: ['confirmPassword'],
      message: t('validation.passwordMismatch'),
    })
}
