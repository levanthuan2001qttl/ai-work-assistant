import { describe, it, expect, afterEach, vi } from 'vitest'
import { i18n, setLocale } from '..'
import vi_ from '../locales/vi'
import en from '../locales/en'

/** Lấy danh sách key lồng nhau, ví dụ "auth.login.title". */
function keys(obj: object, prefix = ''): string[] {
  return Object.entries(obj).flatMap(([k, v]) =>
    typeof v === 'object' && v !== null ? keys(v, `${prefix}${k}.`) : [`${prefix}${k}`],
  )
}

/** Storage trong bộ nhớ (Node 25+ có localStorage riêng, che mất bản của jsdom). */
function memoryStorage(): Pick<Storage, 'getItem' | 'setItem'> {
  const data = new Map<string, string>()
  return {
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => void data.set(key, value),
  }
}

describe('i18n', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    setLocale('vi')
  })

  it('mặc định là tiếng Việt', () => {
    expect(i18n.global.t('nav.tasks')).toBe('Công việc')
  })

  it('đổi ngôn ngữ, cập nhật thẻ html và ghi nhớ lựa chọn', () => {
    const storage = memoryStorage()
    vi.stubGlobal('localStorage', storage)

    setLocale('en')

    expect(i18n.global.t('nav.tasks')).toBe('Tasks')
    expect(document.documentElement.lang).toBe('en')
    expect(storage.getItem('aiwa.locale')).toBe('en')
  })

  it('vẫn đổi được ngôn ngữ khi trình duyệt chặn storage', () => {
    vi.stubGlobal('localStorage', {
      getItem: () => null,
      setItem: () => {
        throw new Error('blocked')
      },
    })

    setLocale('en')

    expect(i18n.global.locale.value).toBe('en')
  })

  it('bản tiếng Anh có đủ key như bản tiếng Việt', () => {
    expect(keys(en).sort()).toEqual(keys(vi_).sort())
  })
})
