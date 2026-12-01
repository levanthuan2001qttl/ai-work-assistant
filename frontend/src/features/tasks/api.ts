import { http } from '@/api/client'
import type {
  CreateTaskRequest,
  TaskPage,
  TaskPriority,
  TaskResponse,
  TaskStatus,
  UpdateTaskRequest,
} from '@/api/types'

/** Bộ lọc danh sách task (docs/API.md §3.3). */
export interface TaskFilters {
  status?: TaskStatus[]
  priority?: TaskPriority[]
  overdue?: boolean
  q?: string
  sort?: string
  page?: number
  size?: number
}

/** Backend nhận danh sách dạng "A,B" nên không dùng cách tuần tự hóa mảng mặc định của axios. */
function toParams(filters: TaskFilters): Record<string, string | number | boolean> {
  const params: Record<string, string | number | boolean> = {}
  if (filters.status?.length) params.status = filters.status.join(',')
  if (filters.priority?.length) params.priority = filters.priority.join(',')
  if (filters.overdue) params.overdue = true
  if (filters.q?.trim()) params.q = filters.q.trim()
  if (filters.sort) params.sort = filters.sort
  if (filters.page) params.page = filters.page
  if (filters.size) params.size = filters.size
  return params
}

export const taskApi = {
  async list(filters: TaskFilters): Promise<TaskPage> {
    return (await http.get<TaskPage>('/tasks', { params: toParams(filters) })).data
  },
  async get(id: string): Promise<TaskResponse> {
    return (await http.get<TaskResponse>(`/tasks/${id}`)).data
  },
  async create(body: CreateTaskRequest): Promise<TaskResponse> {
    return (await http.post<TaskResponse>('/tasks', body)).data
  },
  async update(id: string, body: UpdateTaskRequest): Promise<TaskResponse> {
    return (await http.put<TaskResponse>(`/tasks/${id}`, body)).data
  },
  async changeStatus(id: string, status: TaskStatus): Promise<TaskResponse> {
    return (await http.patch<TaskResponse>(`/tasks/${id}/status`, { status })).data
  },
  async remove(id: string): Promise<void> {
    await http.delete(`/tasks/${id}`)
  },
}
