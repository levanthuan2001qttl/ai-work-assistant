import { describe, it, expect, vi, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { RouteLocationNormalized } from 'vue-router'
import { createAuthGuard, pageTitle } from '../guards'
import { useSessionStore } from '@/stores/session'
import type { TokenResponse } from '@/api/http'

function route(meta: RouteLocationNormalized['meta'], fullPath = '/x'): RouteLocationNormalized {
  return { meta, fullPath } as RouteLocationNormalized
}

type Restore = () => Promise<TokenResponse | null>

const tokens: TokenResponse = {
  accessToken: 't',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 'u1', email: 'a@b.c', fullName: 'A', timezone: 'Asia/Ho_Chi_Minh', locale: 'vi' },
}

describe('createAuthGuard', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('chuyển tới login kèm redirect khi chưa đăng nhập và không khôi phục được phiên', async () => {
    const restore = vi.fn<Restore>().mockResolvedValue(null)
    const guard = createAuthGuard(restore)

    const result = await guard(route({ requiresAuth: true }, '/tasks?status=TODO'))

    expect(result).toEqual({ name: 'login', query: { redirect: '/tasks?status=TODO' } })
    expect(restore).toHaveBeenCalledTimes(1)
  })

  it('cho qua khi khôi phục phiên thành công', async () => {
    const restore = vi.fn<Restore>(async () => {
      useSessionStore().setSession(tokens)
      return tokens
    })
    const guard = createAuthGuard(restore)

    expect(await guard(route({ requiresAuth: true }))).toBe(true)
  })

  it('chỉ thử khôi phục phiên một lần', async () => {
    const restore = vi.fn<Restore>().mockResolvedValue(null)
    const guard = createAuthGuard(restore)

    await guard(route({ requiresAuth: true }))
    await guard(route({ requiresAuth: true }))

    expect(restore).toHaveBeenCalledTimes(1)
  })

  it('đã đăng nhập mà vào trang khách thì về Dashboard', async () => {
    useSessionStore().setSession(tokens)
    const restore = vi.fn<Restore>()
    const guard = createAuthGuard(restore)

    expect(await guard(route({ guestOnly: true }))).toEqual({ name: 'dashboard' })
    expect(restore).not.toHaveBeenCalled()
  })

  it('trang công khai luôn cho qua', async () => {
    const guard = createAuthGuard(vi.fn<Restore>().mockResolvedValue(null))

    expect(await guard(route({}))).toBe(true)
  })
})

describe('pageTitle', () => {
  const t = (key: string) => ({ 'app.name': 'App', 'tasks.title': 'Tasks' })[key] ?? key

  it('ghép tiêu đề trang với tên app', () => {
    expect(pageTitle(route({ titleKey: 'tasks.title' }), t)).toBe('Tasks · App')
  })

  it('chỉ dùng tên app khi route không có tiêu đề', () => {
    expect(pageTitle(route({}), t)).toBe('App')
  })
})
