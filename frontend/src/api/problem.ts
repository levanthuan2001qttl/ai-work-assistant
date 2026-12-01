import { isAxiosError } from 'axios'

/** Lỗi API theo RFC 9457 (docs/API.md §1). */
export interface ProblemDetail {
  type?: string
  title?: string
  status: number
  detail?: string
  instance?: string
  code: string
  traceId?: string
  errors?: { field: string; message: string }[]
}

export function isProblemDetail(value: unknown): value is ProblemDetail {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as ProblemDetail).status === 'number' &&
    typeof (value as ProblemDetail).code === 'string'
  )
}

/** Lấy ProblemDetail từ lỗi Axios (nếu server trả về đúng định dạng). */
export function toProblem(error: unknown): ProblemDetail | null {
  if (isAxiosError(error) && isProblemDetail(error.response?.data)) {
    return error.response.data
  }
  return null
}
