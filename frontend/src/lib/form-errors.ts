import { toProblem, type ProblemDetail } from '@/api/problem'

/**
 * Đưa lỗi từ server (RFC 9457) vào form: lỗi theo trường gán vào trường tương ứng,
 * còn lại trả về thông báo chung để hiển thị (đã được server dịch theo Accept-Language).
 * Trả về null khi mọi lỗi đã được gán vào trường.
 *
 * `mapField` đổi tên trường của server sang tên trường của form, ví dụ `reminders[0].offsetMinutes` → `reminder`.
 */
export function applyServerErrors<TField extends string>(
  error: unknown,
  setFieldError: (field: TField, message: string) => void,
  knownFields: readonly TField[],
  fallbackMessage: string,
  mapField: (field: string) => string = (field) => field,
): string | null {
  const problem: ProblemDetail | null = toProblem(error)
  if (!problem) {
    return fallbackMessage
  }
  const isKnown = (field: string): field is TField =>
    (knownFields as readonly string[]).includes(field)
  let unmatched = false
  for (const fieldError of problem.errors ?? []) {
    const field = mapField(fieldError.field)
    if (isKnown(field)) {
      setFieldError(field, fieldError.message)
    } else {
      unmatched = true
    }
  }
  if (problem.errors?.length && !unmatched) {
    return null
  }
  return problem.detail ?? problem.title ?? fallbackMessage
}
