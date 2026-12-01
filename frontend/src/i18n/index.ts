import { createI18n } from 'vue-i18n'
import vi from './locales/vi'
import en from './locales/en'

export type MessageSchema = typeof vi
export type AppLocale = 'vi' | 'en'

export const SUPPORTED_LOCALES: AppLocale[] = ['vi', 'en']
const STORAGE_KEY = 'aiwa.locale'

function readStoredLocale(): AppLocale | null {
  try {
    const stored = localStorage.getItem(STORAGE_KEY)
    return SUPPORTED_LOCALES.includes(stored as AppLocale) ? (stored as AppLocale) : null
  } catch {
    return null
  }
}

export const i18n = createI18n<[MessageSchema], AppLocale, false>({
  legacy: false,
  locale: readStoredLocale() ?? 'vi',
  fallbackLocale: 'vi',
  messages: { vi, en },
})

/** Đổi ngôn ngữ giao diện và ghi nhớ lựa chọn trên trình duyệt này. */
export function setLocale(locale: AppLocale) {
  i18n.global.locale.value = locale
  document.documentElement.lang = locale
  try {
    localStorage.setItem(STORAGE_KEY, locale)
  } catch {
    // Trình duyệt chặn storage: chỉ đổi trong phiên hiện tại
  }
}
