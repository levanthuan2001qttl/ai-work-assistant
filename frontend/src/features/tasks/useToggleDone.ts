import { useI18n } from 'vue-i18n'
import { toast } from 'vue-sonner'
import { useChangeTaskStatusMutation } from './queries'
import type { TaskStatus, TaskSummary } from '@/api/types'

/**
 * Tick hoàn thành / bỏ tick một task, kèm thông báo có nút "Hoàn tác".
 * Dùng chung cho trang Công việc và trang Tổng quan.
 */
export function useToggleDone() {
  const { t } = useI18n()
  const { mutate: changeStatus } = useChangeTaskStatusMutation()

  return function toggleDone(task: TaskSummary) {
    const previous: TaskStatus = task.status
    const next: TaskStatus = previous === 'DONE' ? 'TODO' : 'DONE'
    changeStatus(
      { id: task.id, status: next },
      {
        onSuccess: () => {
          const message =
            next === 'DONE'
              ? t('tasks.toast.completed', { title: task.title })
              : t('tasks.toast.reopened', { title: task.title })
          toast.success(message, {
            action: {
              label: t('common.undo'),
              onClick: () => changeStatus({ id: task.id, status: previous }),
            },
          })
        },
        onError: () => {
          toast.error(t('errors.unexpected'))
        },
      },
    )
  }
}
