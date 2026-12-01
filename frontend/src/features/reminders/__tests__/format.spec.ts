import { describe, it, expect, afterEach } from 'vitest'
import { i18n, setLocale } from '@/i18n'
import { formatOffset } from '../format'
import { toReminderInputs } from '@/features/tasks/schemas'

const t = (key: string, n: number) => i18n.global.t(key, n)

describe('formatOffset', () => {
  afterEach(() => setLocale('vi'))

  it('dùng đơn vị lớn nhất chia hết', () => {
    expect(formatOffset(15, t)).toBe('15 phút')
    expect(formatOffset(90, t)).toBe('90 phút')
    expect(formatOffset(120, t)).toBe('2 giờ')
    expect(formatOffset(1440, t)).toBe('1 ngày')
    expect(formatOffset(2880, t)).toBe('2 ngày')
  })

  it('tiếng Anh có số ít/số nhiều', () => {
    setLocale('en')
    expect(formatOffset(1, t)).toBe('1 minute')
    expect(formatOffset(60, t)).toBe('1 hour')
    expect(formatOffset(4320, t)).toBe('3 days')
  })
})

describe('toReminderInputs', () => {
  it('theo cài đặt → bỏ trống; không nhắc → rỗng; số phút → nhắc trước hạn', () => {
    expect(toReminderInputs('default')).toBeUndefined()
    expect(toReminderInputs('none')).toEqual([])
    expect(toReminderInputs('15')).toEqual([{ type: 'BEFORE_DUE', offsetMinutes: 15 }])
  })
})
