const FALLBACK_TIMEZONE = 'Asia/Ho_Chi_Minh'

/**
 * Trình duyệt (ICU/CLDR) dùng một số tên múi giờ cũ, ví dụ trả về "Asia/Saigon" cho Việt Nam.
 * Chuẩn hóa về tên IANA hiện hành để thống nhất với backend và dữ liệu đã lưu.
 */
const LEGACY_TIMEZONE_ALIASES: Record<string, string> = {
  'Asia/Saigon': 'Asia/Ho_Chi_Minh',
  'Asia/Calcutta': 'Asia/Kolkata',
  'Asia/Katmandu': 'Asia/Kathmandu',
  'Asia/Rangoon': 'Asia/Yangon',
  'Europe/Kiev': 'Europe/Kyiv',
  'Atlantic/Faeroe': 'Atlantic/Faroe',
  'America/Godthab': 'America/Nuuk',
  'Pacific/Enderbury': 'Pacific/Kanton',
  'Pacific/Truk': 'Pacific/Chuuk',
  'Pacific/Ponape': 'Pacific/Pohnpei',
  'Africa/Asmera': 'Africa/Asmara',
  'America/Coral_Harbour': 'America/Atikokan',
  'America/Buenos_Aires': 'America/Argentina/Buenos_Aires',
  'America/Catamarca': 'America/Argentina/Catamarca',
  'America/Cordoba': 'America/Argentina/Cordoba',
  'America/Jujuy': 'America/Argentina/Jujuy',
  'America/Mendoza': 'America/Argentina/Mendoza',
  'America/Indianapolis': 'America/Indiana/Indianapolis',
  'America/Louisville': 'America/Kentucky/Louisville',
}

/** `Intl.supportedValuesOf` có ở mọi trình duyệt hiện đại nhưng chưa có trong lib TypeScript đang dùng. */
type IntlWithSupportedValues = typeof Intl & {
  supportedValuesOf?: (key: 'timeZone') => string[]
}

export function normalizeTimezone(zone: string): string {
  return LEGACY_TIMEZONE_ALIASES[zone] ?? zone
}

/** Múi giờ IANA của trình duyệt, ví dụ "Asia/Ho_Chi_Minh". */
export function detectTimezone(): string {
  try {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone
    return zone ? normalizeTimezone(zone) : FALLBACK_TIMEZONE
  } catch {
    return FALLBACK_TIMEZONE
  }
}

/** Danh sách múi giờ (đã chuẩn hóa, sắp xếp) cho ô chọn; luôn chứa `current`. */
export function listTimezones(current?: string): string[] {
  const supported = (Intl as IntlWithSupportedValues).supportedValuesOf?.('timeZone') ?? []
  const zones = new Set([FALLBACK_TIMEZONE, ...supported.map(normalizeTimezone)])
  if (current) {
    zones.add(current)
  }
  return [...zones].sort()
}
