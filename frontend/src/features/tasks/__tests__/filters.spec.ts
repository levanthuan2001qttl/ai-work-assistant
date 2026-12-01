import { describe, it, expect } from 'vitest'
import {
  DEFAULT_FILTERS,
  filtersFromQuery,
  filtersToQuery,
  isDefaultFilters,
  pageFromQuery,
  toApiFilters,
} from '../filters'

describe('bộ lọc task', () => {
  it('mặc định hiển thị việc chưa xong, hạn gần nhất trước', () => {
    expect(toApiFilters(DEFAULT_FILTERS, 0, 20)).toEqual({
      status: ['TODO', 'IN_PROGRESS'],
      priority: undefined,
      overdue: undefined,
      q: undefined,
      sort: 'dueAt,asc',
      page: 0,
      size: 20,
    })
    expect(isDefaultFilters(DEFAULT_FILTERS)).toBe(true)
  })

  it('đọc từ URL và bỏ qua giá trị không hợp lệ', () => {
    expect(
      filtersFromQuery({
        view: 'done',
        priority: 'HIGH',
        overdue: 'true',
        q: 'báo cáo',
        sort: 'x',
      }),
    ).toEqual({ view: 'done', priority: 'HIGH', overdue: true, q: 'báo cáo', sort: 'dueAt,asc' })
    expect(filtersFromQuery({ view: 'nope', priority: 'SUPER' })).toEqual(DEFAULT_FILTERS)
  })

  it('chỉ ghi giá trị khác mặc định vào URL; số trang hiển thị bắt đầu từ 1', () => {
    expect(filtersToQuery(DEFAULT_FILTERS, 0)).toEqual({})
    const state = { ...DEFAULT_FILTERS, view: 'all' as const, overdue: true, q: ' a ' }
    expect(filtersToQuery(state, 2)).toEqual({ view: 'all', overdue: 'true', q: 'a', page: '3' })
    expect(isDefaultFilters(state)).toBe(false)
  })

  it('đọc số trang từ URL', () => {
    expect(pageFromQuery({ page: '3' })).toBe(2)
    expect(pageFromQuery({ page: 'abc' })).toBe(0)
    expect(pageFromQuery({})).toBe(0)
  })

  it('chuyển cách xem sang danh sách trạng thái', () => {
    expect(toApiFilters({ ...DEFAULT_FILTERS, view: 'all' }, 0, 20).status).toBeUndefined()
    expect(toApiFilters({ ...DEFAULT_FILTERS, view: 'cancelled' }, 0, 20).status).toEqual([
      'CANCELLED',
    ])
    expect(
      toApiFilters({ ...DEFAULT_FILTERS, priority: 'URGENT', overdue: true }, 1, 20),
    ).toMatchObject({ priority: ['URGENT'], overdue: true, page: 1 })
  })
})
