import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import type { SessionUser, TokenResponse } from '@/api/http'

/**
 * Phiên đăng nhập. Access token chỉ giữ trong bộ nhớ (không lưu localStorage);
 * refresh token nằm trong cookie HttpOnly do backend quản lý (docs/Architecture.md §5.3).
 */
export const useSessionStore = defineStore('session', () => {
  const accessToken = ref<string | null>(null)
  const user = ref<SessionUser | null>(null)
  /** Đã thử khôi phục phiên (gọi /auth/refresh) sau khi tải trang chưa. */
  const restoreAttempted = ref(false)

  const isAuthenticated = computed(() => accessToken.value !== null)

  function setSession(tokens: TokenResponse) {
    accessToken.value = tokens.accessToken
    user.value = tokens.user
  }

  function updateUser(updated: SessionUser) {
    user.value = updated
  }

  function clear() {
    accessToken.value = null
    user.value = null
  }

  return { accessToken, user, restoreAttempted, isAuthenticated, setSession, updateUser, clear }
})
