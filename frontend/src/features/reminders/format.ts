type Translate = (key: string, plural: number) => string

/** Các mốc nhắc trước hạn hay dùng (phút): 15 phút, 1 giờ, 1 ngày. */
export const PRESET_OFFSETS = [15, 60, 1440] as const

/** Số lời nhắc đang chờ tối đa của một task (backend: ReminderInput.MAX_PER_TASK). */
export const MAX_PENDING_REMINDERS = 5

/** "15 phút", "1 giờ", "2 ngày": dùng đơn vị lớn nhất chia hết. */
export function formatOffset(minutes: number, t: Translate): string {
  if (minutes % 1440 === 0) return t('reminders.units.days', minutes / 1440)
  if (minutes % 60 === 0) return t('reminders.units.hours', minutes / 60)
  return t('reminders.units.minutes', minutes)
}
