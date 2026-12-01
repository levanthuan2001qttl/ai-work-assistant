import { http } from '@/api/client'
import type { ReminderInput, ReminderResponse } from '@/api/types'

/** Lời nhắc của một task (docs/API.md §3.4). */
export const reminderApi = {
  async list(taskId: string): Promise<ReminderResponse[]> {
    return (await http.get<ReminderResponse[]>(`/tasks/${taskId}/reminders`)).data
  },
  async add(taskId: string, body: ReminderInput): Promise<ReminderResponse> {
    return (await http.post<ReminderResponse>(`/tasks/${taskId}/reminders`, body)).data
  },
  async remove(taskId: string, reminderId: string): Promise<void> {
    await http.delete(`/tasks/${taskId}/reminders/${reminderId}`)
  },
}
