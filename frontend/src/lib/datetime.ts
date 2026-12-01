import { addDays } from 'date-fns'
import { formatInTimeZone, fromZonedTime } from 'date-fns-tz'

/**
 * Mọi tính toán ngày giờ theo **múi giờ của người dùng** (trong hồ sơ), không theo múi giờ trình duyệt.
 * Backend lưu và trả thời điểm dạng UTC (ISO 8601).
 */

const DAY = 'yyyy-MM-dd'

/** Giá trị cho `<input type="datetime-local">`: "yyyy-MM-ddTHH:mm" theo múi giờ người dùng. */
export function toDateTimeLocalValue(iso: string | null | undefined, timeZone: string): string {
  return iso ? formatInTimeZone(iso, timeZone, "yyyy-MM-dd'T'HH:mm") : ''
}

/** Ngược lại: giá trị ô nhập (giờ địa phương của người dùng) → ISO UTC; rỗng → null. */
export function fromDateTimeLocalValue(
  value: string | null | undefined,
  timeZone: string,
): string | null {
  return value ? fromZonedTime(value, timeZone).toISOString() : null
}

/** Mốc chọn nhanh: hôm nay 17:00 hoặc ngày mai 09:00 (theo múi giờ người dùng), dạng cho ô nhập. */
export function quickDueValue(
  kind: 'today' | 'tomorrow',
  timeZone: string,
  now = new Date(),
): string {
  const day = formatInTimeZone(kind === 'today' ? now : addDays(now, 1), timeZone, DAY)
  return `${day}T${kind === 'today' ? '17:00' : '09:00'}`
}

export interface RelativeLabels {
  today: string
  tomorrow: string
  yesterday: string
}

/** Hiển thị hạn: "Hôm nay 15:00", "Ngày mai 09:00", "05/12 14:00", "05/12/2027 14:00". */
export function formatDue(
  iso: string,
  timeZone: string,
  labels: RelativeLabels,
  now = new Date(),
): string {
  const time = formatInTimeZone(iso, timeZone, 'HH:mm')
  const day = formatInTimeZone(iso, timeZone, DAY)
  const relative: Record<string, string> = {
    [formatInTimeZone(now, timeZone, DAY)]: labels.today,
    [formatInTimeZone(addDays(now, 1), timeZone, DAY)]: labels.tomorrow,
    [formatInTimeZone(addDays(now, -1), timeZone, DAY)]: labels.yesterday,
  }
  if (relative[day]) {
    return `${relative[day]} ${time}`
  }
  const sameYear = day.slice(0, 4) === formatInTimeZone(now, timeZone, 'yyyy')
  return formatInTimeZone(iso, timeZone, sameYear ? 'dd/MM HH:mm' : 'dd/MM/yyyy HH:mm')
}

/** Khóa ngày "yyyy-MM-dd" của một thời điểm theo múi giờ người dùng (để nhóm theo ngày). */
export function dayKey(iso: string, timeZone: string): string {
  return formatInTimeZone(iso, timeZone, DAY)
}

const VI_WEEKDAYS = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7']

/** Thứ viết tắt cho trục biểu đồ: "T2"… "CN" (vi) hoặc "Mon"… (en). `day` dạng "yyyy-MM-dd". */
export function weekdayShort(day: string, locale: string): string {
  const date = new Date(`${day}T00:00:00Z`)
  return locale === 'vi'
    ? VI_WEEKDAYS[date.getUTCDay()]!
    : new Intl.DateTimeFormat(locale, { weekday: 'short', timeZone: 'UTC' }).format(date)
}

/** Tiêu đề nhóm theo ngày: "Ngày mai" hoặc "Thứ Tư, 03/12". `day` dạng "yyyy-MM-dd". */
export function formatDayHeading(
  day: string,
  timeZone: string,
  labels: RelativeLabels,
  locale: string,
  now = new Date(),
): string {
  if (day === formatInTimeZone(now, timeZone, DAY)) return labels.today
  if (day === formatInTimeZone(addDays(now, 1), timeZone, DAY)) return labels.tomorrow
  const date = new Date(`${day}T00:00:00Z`)
  const weekday = new Intl.DateTimeFormat(locale, { weekday: 'long', timeZone: 'UTC' }).format(date)
  const capitalized = weekday.charAt(0).toUpperCase() + weekday.slice(1)
  return `${capitalized}, ${day.slice(8, 10)}/${day.slice(5, 7)}`
}
