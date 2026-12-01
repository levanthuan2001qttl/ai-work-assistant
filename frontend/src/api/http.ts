import axios, {
  type AxiosInstance,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig,
} from 'axios'
import { isProblemDetail } from './problem'

export const API_BASE_URL = '/api/v1'

/** Kết quả của POST /auth/refresh (docs/API.md §3.1). */
export interface TokenResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: SessionUser
}

export interface SessionUser {
  id: string
  email: string
  fullName: string
  timezone: string
  locale: 'vi' | 'en'
}

export interface HttpClientOptions {
  baseURL?: string
  getAccessToken: () => string | null
  getLocale: () => string
  /** Gọi khi refresh thành công để lưu phiên mới. */
  onRefreshed: (tokens: TokenResponse) => void
  /** Gọi khi refresh thất bại: phiên đã hết, cần đăng nhập lại. */
  onSessionExpired: () => void
  /** Cho phép thay thế khi test. */
  refreshClient?: AxiosInstance
}

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean }

/**
 * Tạo Axios instance cho API:
 * - gắn `Authorization: Bearer` và `Accept-Language` vào mọi request
 * - gặp 401 TOKEN_EXPIRED → refresh **một lần** (các request đồng thời chờ chung), rồi gửi lại request
 */
export function createHttpClient(options: HttpClientOptions): AxiosInstance & {
  refreshAccessToken: () => Promise<TokenResponse | null>
} {
  const baseURL = options.baseURL ?? API_BASE_URL
  const client = axios.create({ baseURL, withCredentials: true, timeout: 15_000 })
  const refreshClient =
    options.refreshClient ?? axios.create({ baseURL, withCredentials: true, timeout: 15_000 })

  let refreshInFlight: Promise<TokenResponse | null> | null = null

  function refreshAccessToken(): Promise<TokenResponse | null> {
    refreshInFlight ??= refreshClient
      .post<TokenResponse>('/auth/refresh')
      .then((response) => {
        options.onRefreshed(response.data)
        return response.data
      })
      .catch(() => null)
      .finally(() => {
        refreshInFlight = null
      })
    return refreshInFlight
  }

  client.interceptors.request.use((config) => {
    const token = options.getAccessToken()
    if (token) {
      config.headers.set('Authorization', `Bearer ${token}`)
    }
    config.headers.set('Accept-Language', options.getLocale())
    return config
  })

  client.interceptors.response.use(undefined, async (error: unknown) => {
    if (!axios.isAxiosError(error) || !error.config) {
      throw error
    }
    const original = error.config as RetriableConfig
    const body: unknown = error.response?.data
    const tokenExpired =
      error.response?.status === 401 && isProblemDetail(body) && body.code === 'TOKEN_EXPIRED'

    if (!tokenExpired || original._retried) {
      throw error
    }

    original._retried = true
    const tokens = await refreshAccessToken()
    if (!tokens) {
      options.onSessionExpired()
      throw error
    }
    original.headers.set('Authorization', `Bearer ${tokens.accessToken}`)
    return client.request(original as AxiosRequestConfig)
  })

  return Object.assign(client, { refreshAccessToken })
}
