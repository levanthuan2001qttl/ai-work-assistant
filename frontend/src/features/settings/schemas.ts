import { z } from 'zod'

type Translate = (key: string) => string

/** Giá trị ô `<input type="time">`: "HH:mm"; rỗng = không đặt. */
const time = z.string().regex(/^(\d{2}:\d{2})?$/)

export function preferencesSchema(t: Translate) {
  return z
    .object({
      /** "" = không tự nhắc; còn lại là số phút dạng chuỗi (giá trị của `<select>`). */
      defaultReminderMinutes: z.string(),
      quietHoursStart: time,
      quietHoursEnd: time,
      workStartTime: time.min(1, t('validation.required')),
      workEndTime: time.min(1, t('validation.required')),
      workDays: z
        .array(z.number().int().min(1).max(7))
        .min(1, t('settings.preferences.workDaysRequired')),
    })
    .refine((v) => !v.workStartTime || !v.workEndTime || v.workStartTime < v.workEndTime, {
      path: ['workEndTime'],
      message: t('settings.preferences.workHoursInvalid'),
    })
    .refine((v) => !v.quietHoursStart === !v.quietHoursEnd, {
      path: ['quietHoursEnd'],
      message: t('settings.preferences.quietHoursInvalid'),
    })
}

export type PreferencesFormValues = z.output<ReturnType<typeof preferencesSchema>>
