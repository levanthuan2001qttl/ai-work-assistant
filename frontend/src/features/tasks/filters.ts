import { TASK_PRIORITIES, type TaskPriority, type TaskStatus } from '@/api/types'
import type { TaskFilters } from './api'

/** Cách xem danh sách, quy ra danh sách trạng thái gửi lên API. */
export const TASK_VIEWS = ['open', 'all', 'done', 'cancelled'] as const
export type TaskView = (typeof TASK_VIEWS)[number]

const VIEW_STATUSES: Record<TaskView, TaskStatus[] | undefined> = {
  open: ['TODO', 'IN_PROGRESS'],
  all: undefined,
  done: ['DONE'],
  cancelled: ['CANCELLED'],
}

export const TASK_SORTS = [
  'dueAt,asc',
  'priority,desc',
  'createdAt,desc',
  'updatedAt,desc',
] as const
export type TaskSort = (typeof TASK_SORTS)[number]

/** Trạng thái bộ lọc trên giao diện; được đồng bộ với query của URL để chia sẻ/đánh dấu được. */
export interface TaskFilterState {
  view: TaskView
  priority: TaskPriority | ''
  overdue: boolean
  q: string
  sort: TaskSort
}

export const DEFAULT_FILTERS: TaskFilterState = {
  view: 'open',
  priority: '',
  overdue: false,
  q: '',
  sort: 'dueAt,asc',
}

export function isDefaultFilters(state: TaskFilterState): boolean {
  return (
    state.view === DEFAULT_FILTERS.view &&
    state.priority === '' &&
    !state.overdue &&
    state.q.trim() === '' &&
    state.sort === DEFAULT_FILTERS.sort
  )
}

export function toApiFilters(state: TaskFilterState, page: number, size: number): TaskFilters {
  return {
    status: VIEW_STATUSES[state.view],
    priority: state.priority ? [state.priority] : undefined,
    overdue: state.overdue || undefined,
    q: state.q.trim() || undefined,
    sort: state.sort,
    page,
    size,
  }
}

type Query = Record<string, unknown>

const pick = <T extends string>(value: unknown, allowed: readonly T[], fallback: T): T =>
  typeof value === 'string' && (allowed as readonly string[]).includes(value)
    ? (value as T)
    : fallback

/** Đọc bộ lọc từ query URL, bỏ qua giá trị không hợp lệ. Ví dụ /tasks?overdue=true từ Dashboard. */
export function filtersFromQuery(query: Query): TaskFilterState {
  return {
    view: pick(query.view, TASK_VIEWS, DEFAULT_FILTERS.view),
    priority: pick<TaskPriority | ''>(query.priority, TASK_PRIORITIES, ''),
    overdue: query.overdue === 'true',
    q: typeof query.q === 'string' ? query.q : '',
    sort: pick(query.sort, TASK_SORTS, DEFAULT_FILTERS.sort),
  }
}

/** Chỉ ghi vào URL các giá trị khác mặc định để URL gọn. */
export function filtersToQuery(state: TaskFilterState, page: number): Record<string, string> {
  const query: Record<string, string> = {}
  if (state.view !== DEFAULT_FILTERS.view) query.view = state.view
  if (state.priority) query.priority = state.priority
  if (state.overdue) query.overdue = 'true'
  if (state.q.trim()) query.q = state.q.trim()
  if (state.sort !== DEFAULT_FILTERS.sort) query.sort = state.sort
  if (page > 0) query.page = String(page + 1)
  return query
}

export function pageFromQuery(query: Query): number {
  const page = Number(query.page)
  return Number.isInteger(page) && page > 1 ? page - 1 : 0
}
