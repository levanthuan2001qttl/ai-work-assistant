import { describe, it, expect, vi, afterEach } from 'vitest'
import { z } from 'zod'
import { toTypedSchema } from '../zod-form'
import { applyServerErrors } from '../form-errors'
import { detectTimezone, listTimezones, normalizeTimezone } from '../timezones'
import { problemError } from '@/__tests__/fixtures'
import { safeRedirect } from '@/features/auth/queries'

describe('toTypedSchema', () => {
  const schema = toTypedSchema(
    z.object({ name: z.string().min(1, 'required'), tags: z.array(z.string().min(2, 'short')) }),
  )

  it('trả về giá trị đã parse khi hợp lệ', async () => {
    await expect(schema.parse({ name: 'A', tags: ['ab'] })).resolves.toEqual({
      value: { name: 'A', tags: ['ab'] },
      errors: [],
    })
  })

  it('gom lỗi theo đường dẫn trường', async () => {
    const result = await schema.parse({ name: '', tags: ['a'] })

    expect(result.errors).toEqual([
      { path: 'name', errors: ['required'] },
      { path: 'tags.0', errors: ['short'] },
    ])
  })
})

describe('applyServerErrors', () => {
  it('trả về thông báo chung khi lỗi không phải ProblemDetail', () => {
    expect(applyServerErrors(new Error('x'), vi.fn(), ['a'], 'fallback')).toBe('fallback')
  })

  it('đổi tên trường của server sang trường của form', () => {
    const setFieldError = vi.fn<(field: 'reminder', message: string) => void>()
    const error = problemError({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: [{ field: 'reminders[0].offsetMinutes', message: 'Đã qua' }],
    })

    const result = applyServerErrors(error, setFieldError, ['reminder'], 'fallback', (field) =>
      field.startsWith('reminders') ? 'reminder' : field,
    )

    expect(result).toBeNull()
    expect(setFieldError).toHaveBeenCalledWith('reminder', 'Đã qua')
  })

  it('gán lỗi vào trường đã biết, báo chung cho trường lạ', () => {
    const setFieldError = vi.fn<(field: 'email', message: string) => void>()
    const error = problemError({
      status: 400,
      code: 'VALIDATION_ERROR',
      title: 'Dữ liệu không hợp lệ',
      detail: 'Có 2 trường không hợp lệ.',
      errors: [
        { field: 'email', message: 'Email không hợp lệ' },
        { field: 'other', message: 'x' },
      ],
    })

    expect(applyServerErrors(error, setFieldError, ['email'], 'fallback')).toBe(
      'Có 2 trường không hợp lệ.',
    )
    expect(setFieldError).toHaveBeenCalledWith('email', 'Email không hợp lệ')
  })
})

describe('timezones', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  function mockBrowserTimezone(timeZone: string) {
    vi.spyOn(Intl, 'DateTimeFormat').mockImplementation(
      () => ({ resolvedOptions: () => ({ timeZone }) }) as Intl.DateTimeFormat,
    )
  }

  it('chuẩn hóa tên cũ của trình duyệt về tên IANA (Asia/Saigon → Asia/Ho_Chi_Minh)', () => {
    mockBrowserTimezone('Asia/Saigon')
    expect(detectTimezone()).toBe('Asia/Ho_Chi_Minh')
  })

  it('giữ nguyên tên đã chuẩn', () => {
    mockBrowserTimezone('Europe/London')
    expect(detectTimezone()).toBe('Europe/London')
  })

  it('dùng mặc định khi trình duyệt không cung cấp', () => {
    vi.spyOn(Intl, 'DateTimeFormat').mockImplementation(() => {
      throw new Error('unsupported')
    })
    expect(detectTimezone()).toBe('Asia/Ho_Chi_Minh')

    mockBrowserTimezone('')
    expect(detectTimezone()).toBe('Asia/Ho_Chi_Minh')
  })

  it('danh sách đã chuẩn hóa, sắp xếp và luôn chứa giá trị hiện tại', () => {
    const zones = listTimezones('Custom/Zone')

    expect(zones).toContain('Asia/Ho_Chi_Minh')
    expect(zones).not.toContain('Asia/Saigon')
    expect(zones).toContain('Custom/Zone')
    expect(zones).toEqual([...zones].sort())
    expect(normalizeTimezone('Asia/Calcutta')).toBe('Asia/Kolkata')
  })
})

describe('safeRedirect', () => {
  it.each([
    ['/tasks?x=1', '/tasks?x=1'],
    ['//evil.example.com', null],
    ['https://evil.example.com', null],
    [undefined, null],
    [['/a'], null],
  ])('%s → %s', (input, expected) => {
    expect(safeRedirect(input)).toBe(expected)
  })
})
