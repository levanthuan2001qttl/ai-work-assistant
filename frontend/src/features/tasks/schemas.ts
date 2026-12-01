import { z } from 'zod'
import { TASK_PRIORITIES, TASK_STATUSES, type ReminderInput } from '@/api/types'

type Translate = (key: string, params?: Record<string, unknown>) => string

/** Ô nhập số trả về chuỗi hoặc số; rỗng = không đặt. */
const optionalMinutes = (t: Translate) =>
  z
    .union([z.string(), z.number()])
    .optional()
    .transform((value) => (value === '' || value === undefined ? undefined : Number(value)))
    .pipe(
      z
        .number(t('validation.number'))
        .int(t('validation.number'))
        .min(1, t('validation.minutesRange'))
        .max(1440, t('validation.minutesRange'))
        .optional(),
    )

/** Lựa chọn nhắc việc khi tạo task: theo cài đặt, không nhắc, hoặc số phút trước hạn (dạng chuỗi). */
export const REMINDER_DEFAULT = 'default'
export const REMINDER_NONE = 'none'

export function taskFormSchema(t: Translate) {
  return z
    .object({
      title: z.string().trim().min(1, t('validation.required')).max(200, t('validation.tooLong')),
      description: z.string().max(5000, t('validation.tooLong')),
      priority: z.enum(TASK_PRIORITIES),
      status: z.enum(TASK_STATUSES),
      /** Giá trị của `<input type="datetime-local">`, rỗng = không có hạn. */
      dueAt: z.string(),
      estimatedMinutes: optionalMinutes(t),
      reminder: z.string(),
    })
    .refine((v) => !/^\d+$/.test(v.reminder) || v.dueAt !== '', {
      path: ['reminder'],
      message: t('reminders.needDue'),
    })
}

/** Lựa chọn nhắc việc → trường `reminders` khi tạo task (undefined = theo cài đặt). */
export function toReminderInputs(reminder: string): ReminderInput[] | undefined {
  if (reminder === REMINDER_DEFAULT) return undefined
  if (reminder === REMINDER_NONE) return []
  return [{ type: 'BEFORE_DUE', offsetMinutes: Number(reminder) }]
}

export type TaskFormValues = z.output<ReturnType<typeof taskFormSchema>>
