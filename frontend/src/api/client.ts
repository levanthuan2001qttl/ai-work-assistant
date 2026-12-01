import { createHttpClient } from './http'
import { useSessionStore } from '@/stores/session'
import { i18n } from '@/i18n'
import router from '@/router'

/** Axios instance dùng chung cho toàn app. Chỉ gọi trong `features/<feature>/api.ts`. */
export const http = createHttpClient({
  getAccessToken: () => useSessionStore().accessToken,
  getLocale: () => i18n.global.locale.value,
  onRefreshed: (tokens) => useSessionStore().setSession(tokens),
  onSessionExpired: () => {
    useSessionStore().clear()
    const current = router.currentRoute.value
    if (current.meta.requiresAuth) {
      void router.push({ name: 'login', query: { redirect: current.fullPath } })
    }
  },
})
