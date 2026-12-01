import { describe, it, expect } from 'vitest'
import {
  dayKey,
  formatDayHeading,
  formatDue,
  fromDateTimeLocalValue,
  quickDueValue,
  toDateTimeLocalValue,
  weekdayShort,
} from '../datetime'

const VN = 'Asia/Ho_Chi_Minh'
const labels = { today: 'Hôm nay', tomorrow: 'Ngày mai', yesterday: 'Hôm qua' }
// 2026-12-01 10:00 giờ Việt Nam
const NOW = new Date('2026-12-01T03:00:00Z')

describe('chuyển đổi giá trị ô nhập ngày giờ', () => {
  it('hiển thị theo múi giờ người dùng, không theo múi giờ trình duyệt', () => {
    expect(toDateTimeLocalValue('2026-12-04T08:00:00Z', VN)).toBe('2026-12-04T15:00')
    expect(toDateTimeLocalValue('2026-12-04T08:00:00Z', 'Europe/London')).toBe('2026-12-04T08:00')
    expect(toDateTimeLocalValue(null, VN)).toBe('')
  })

  it('đổi giờ địa phương của người dùng sang UTC', () => {
    expect(fromDateTimeLocalValue('2026-12-04T15:00', VN)).toBe('2026-12-04T08:00:00.000Z')
    expect(fromDateTimeLocalValue('', VN)).toBeNull()
  })

  it('mốc chọn nhanh tính theo ngày của người dùng', () => {
    expect(quickDueValue('today', VN, NOW)).toBe('2026-12-01T17:00')
    expect(quickDueValue('tomorrow', VN, NOW)).toBe('2026-12-02T09:00')
    // 23:30 UTC ngày 1 = 06:30 ngày 2 ở Việt Nam → "hôm nay" là ngày 2
    expect(quickDueValue('today', VN, new Date('2026-12-01T23:30:00Z'))).toBe('2026-12-02T17:00')
  })
})

describe('formatDue', () => {
  it.each([
    ['2026-12-01T08:00:00Z', 'Hôm nay 15:00'],
    ['2026-12-02T02:00:00Z', 'Ngày mai 09:00'],
    ['2026-11-30T10:00:00Z', 'Hôm qua 17:00'],
    ['2026-12-20T01:30:00Z', '20/12 08:30'],
    ['2027-01-05T01:30:00Z', '05/01/2027 08:30'],
  ])('%s → %s', (iso, expected) => {
    expect(formatDue(iso, VN, labels, NOW)).toBe(expected)
  })
})

describe('nhóm theo ngày', () => {
  it('khóa ngày tính theo múi giờ người dùng', () => {
    // 17:30Z ngày 1 = 00:30 ngày 2 ở Việt Nam
    expect(dayKey('2026-12-01T17:30:00Z', VN)).toBe('2026-12-02')
    expect(dayKey('2026-12-01T17:30:00Z', 'Europe/London')).toBe('2026-12-01')
  })

  it('thứ viết tắt cho trục biểu đồ', () => {
    expect(weekdayShort('2026-11-30', 'vi')).toBe('T2')
    expect(weekdayShort('2026-12-06', 'vi')).toBe('CN')
    expect(weekdayShort('2026-11-30', 'en')).toBe('Mon')
  })

  it('tiêu đề nhóm: hôm nay, ngày mai, hoặc thứ và ngày', () => {
    expect(formatDayHeading('2026-12-01', VN, labels, 'vi', NOW)).toBe('Hôm nay')
    expect(formatDayHeading('2026-12-02', VN, labels, 'vi', NOW)).toBe('Ngày mai')
    expect(formatDayHeading('2026-12-03', VN, labels, 'vi', NOW)).toBe('Thứ Năm, 03/12')
    expect(formatDayHeading('2026-12-03', VN, labels, 'en', NOW)).toBe('Thursday, 03/12')
  })
})
