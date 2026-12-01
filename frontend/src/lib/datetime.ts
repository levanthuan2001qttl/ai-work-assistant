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
