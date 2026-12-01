import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from './api'
import { useSessionStore } from '@/stores/session'
import { SUPPORTED_LOCALES, setLocale, type AppLocale } from '@/i18n'
import type { AuthResponse, LoginRequest, RegisterRequest } from '@/api/types'

/** Chỉ chấp nhận đường dẫn nội bộ để tránh open redirect. */
export function safeRedirect(value: unknown): string | null {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')
    ? value
    : null
}

/** Lưu phiên, áp dụng ngôn ngữ của người dùng và chuyển trang sau khi đăng nhập/đăng ký. */
function useStartSession() {
  const session = useSessionStore()
  const router = useRouter()
  const route = useRoute()
  return async (tokens: AuthResponse) => {
    session.setSession(tokens)
    if (SUPPORTED_LOCALES.includes(tokens.user.locale as AppLocale)) {
      setLocale(tokens.user.locale as AppLocale)
    }
    await router.push(safeRedirect(route.query.redirect) ?? { name: 'dashboard' })
  }
}

export function useLoginMutation() {
  const startSession = useStartSession()
  return useMutation({
    mutationFn: (body: LoginRequest) => authApi.login(body),
    onSuccess: startSession,
  })
}

export function useRegisterMutation() {
  const startSession = useStartSession()
  return useMutation({
    mutationFn: (body: RegisterRequest) => authApi.register(body),
    onSuccess: startSession,
  })
}

/** Đăng xuất: luôn xóa phiên phía client kể cả khi gọi API lỗi. */
export function useLogoutMutation() {
  const session = useSessionStore()
  const queryClient = useQueryClient()
  const router = useRouter()
  return useMutation({
    mutationFn: () => authApi.logout(),
    onSettled: async () => {
      session.clear()
      queryClient.clear()
      await router.push({ name: 'login' })
    },
  })
}
