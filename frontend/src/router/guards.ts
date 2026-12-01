import type { RouteLocationNormalized, RouteLocationRaw } from 'vue-router'
import type { TokenResponse } from '@/api/http'
import { useSessionStore } from '@/stores/session'

/**
 * Guard điều hướng (docs/UserFlow.md §3):
 * - Lần điều hướng đầu tiên sau khi tải trang: thử khôi phục phiên bằng refresh token (cookie).
 * - Trang cần đăng nhập mà chưa có phiên → chuyển tới /login?redirect=...
 * - Đã đăng nhập mà vào /login, /register → chuyển về Dashboard.
 */
export function createAuthGuard(restoreSession: () => Promise<TokenResponse | null>) {
  return async (to: RouteLocationNormalized): Promise<true | RouteLocationRaw> => {
    const session = useSessionStore()

    if (!session.isAuthenticated && !session.restoreAttempted) {
      session.restoreAttempted = true
      await restoreSession()
    }

    if (to.meta.requiresAuth && !session.isAuthenticated) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }
    if (to.meta.guestOnly && session.isAuthenticated) {
      return { name: 'dashboard' }
    }
    return true
  }
}

/** Đặt tiêu đề tab trình duyệt theo route. */
export function pageTitle(to: RouteLocationNormalized, translate: (key: string) => string): string {
  const appName = translate('app.name')
  return to.meta.titleKey ? `${translate(to.meta.titleKey)} · ${appName}` : appName
}
