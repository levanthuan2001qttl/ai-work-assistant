import { z } from 'zod'
import { TASK_PRIORITIES, TASK_STATUSES } from '@/api/types'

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

export function taskFormSchema(t: Translate) {
  return z.object({
    title: z.string().trim().min(1, t('validation.required')).max(200, t('validation.tooLong')),
    description: z.string().max(5000, t('validation.tooLong')),
    priority: z.enum(TASK_PRIORITIES),
    status: z.enum(TASK_STATUSES),
    /** Giá trị của `<input type="datetime-local">`, rỗng = không có hạn. */
    dueAt: z.string(),
    estimatedMinutes: optionalMinutes(t),
  })
}

export type TaskFormValues = z.output<ReturnType<typeof taskFormSchema>>
