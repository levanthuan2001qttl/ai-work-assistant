import { describe, it, expect, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useSessionStore } from '../session'

describe('session store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('lưu và xóa phiên đăng nhập', () => {
    const session = useSessionStore()
    expect(session.isAuthenticated).toBe(false)

    session.setSession({
      accessToken: 'abc',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: { id: 'u1', email: 'a@b.c', fullName: 'A', timezone: 'Asia/Ho_Chi_Minh', locale: 'vi' },
    })
    expect(session.isAuthenticated).toBe(true)
    expect(session.user?.email).toBe('a@b.c')

    session.clear()
    expect(session.isAuthenticated).toBe(false)
    expect(session.user).toBeNull()
  })
})
