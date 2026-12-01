<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { toast } from 'vue-sonner'
import { Bell, Trash2 } from '@lucide/vue'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { Label } from '@/components/ui/label'
import { formatDue, fromDateTimeLocalValue } from '@/lib/datetime'
import { applyServerErrors } from '@/lib/form-errors'
import { nativeSelectClass } from '@/lib/styles'
import type { ReminderInput, ReminderResponse, ReminderStatus, TaskResponse } from '@/api/types'
import { useAddReminderMutation, useDeleteReminderMutation, useRemindersQuery } from '../queries'
import { MAX_PENDING_REMINDERS, PRESET_OFFSETS, formatOffset } from '../format'

/** Danh sách và thêm/xóa lời nhắc của một task (trong bảng sửa task). */
const props = defineProps<{ task: TaskResponse; timeZone: string }>()

const { t } = useI18n()
const { data: reminders, isError, isPending: loading } = useRemindersQuery(() => props.task.id)
const { mutateAsync: addReminder, isPending: adding } = useAddReminderMutation()
const { mutateAsync: deleteReminder } = useDeleteReminderMutation()

const labels = computed(() => ({
  today: t('tasks.today'),
  tomorrow: t('tasks.tomorrow'),
  yesterday: t('tasks.yesterday'),
}))
const formatTime = (iso: string) => formatDue(iso, props.timeZone, labels.value)
const offsetText = (minutes: number) => formatOffset(minutes, (key, n) => t(key, n))

const closed = computed(() => props.task.status === 'DONE' || props.task.status === 'CANCELLED')
const full = computed(
  () =>
    (reminders.value?.filter((r) => r.status === 'PENDING').length ?? 0) >= MAX_PENDING_REMINDERS,
)

function describe(reminder: ReminderResponse): string {
  return reminder.type === 'BEFORE_DUE' && reminder.offsetMinutes
    ? t('reminders.list.beforeDue', {
        offset: offsetText(reminder.offsetMinutes),
        time: formatTime(reminder.remindAt),
      })
    : t('reminders.list.absolute', { time: formatTime(reminder.remindAt) })
}

/** Đang chờ nhưng sẽ gửi muộn hơn thời điểm đã chọn (giờ yên lặng hoặc đang gửi lại). */
function deferredUntil(reminder: ReminderResponse): string | null {
  return reminder.status === 'PENDING' &&
    reminder.scheduledAt &&
    reminder.scheduledAt !== reminder.remindAt
    ? reminder.scheduledAt
    : null
}

const BADGE: Record<ReminderStatus, 'default' | 'secondary' | 'destructive' | 'outline'> = {
  PENDING: 'secondary',
  PROCESSING: 'secondary',
  SENT: 'default',
  FAILED: 'destructive',
  CANCELLED: 'outline',
}

// Lựa chọn thêm mới: mặc định "trước hạn 1 giờ" nếu task có hạn, không thì "vào lúc…"
const choice = ref('at')
const at = ref('')
const error = ref<string | null>(null)
watch(
  () => props.task.dueAt,
  (dueAt) => {
    choice.value = dueAt ? '60' : 'at'
  },
  { immediate: true },
)

async function onAdd() {
  error.value = null
  let body: ReminderInput
  if (choice.value === 'at') {
    const remindAt = fromDateTimeLocalValue(at.value, props.timeZone)
    if (!remindAt) {
      error.value = t('reminders.atRequired')
      return
    }
    body = { type: 'ABSOLUTE', remindAt }
  } else {
    body = { type: 'BEFORE_DUE', offsetMinutes: Number(choice.value) }
  }
  try {
    await addReminder({ taskId: props.task.id, body })
    toast.success(t('reminders.toast.added'))
    at.value = ''
  } catch (err) {
    let fieldMessage: string | null = null
    const message = applyServerErrors(
      err,
      (_field, text) => {
        fieldMessage ??= text
      },
      ['type', 'offsetMinutes', 'remindAt'],
      t('errors.unexpected'),
    )
    error.value = message ?? fieldMessage
  }
}

async function onDelete(reminder: ReminderResponse) {
  try {
    await deleteReminder({ taskId: props.task.id, reminderId: reminder.id })
    toast.success(t('reminders.toast.deleted'))
  } catch (err) {
    toast.error(applyServerErrors(err, () => {}, [], t('errors.unexpected')) ?? '')
  }
}
</script>

<template>
  <section class="space-y-3 border-t px-4 pt-4" aria-labelledby="task-reminders-heading">
    <div class="flex items-center gap-2">
      <Bell class="size-4 text-muted-foreground" aria-hidden="true" />
      <h3 id="task-reminders-heading" class="text-sm font-medium">{{ t('reminders.title') }}</h3>
    </div>
    <p class="text-xs text-muted-foreground">{{ t('reminders.channelNote') }}</p>

    <p v-if="isError" role="alert" class="text-sm text-destructive">
      {{ t('reminders.list.loadError') }}
    </p>
    <ul
      v-else-if="reminders?.length"
      class="divide-y rounded-lg border"
      data-testid="reminder-list"
    >
      <li
        v-for="reminder in reminders"
        :key="reminder.id"
        :data-reminder-id="reminder.id"
        class="flex items-start gap-2 px-3 py-2 text-sm"
      >
        <div class="min-w-0 flex-1 space-y-0.5">
          <p :class="{ 'text-muted-foreground line-through': reminder.status === 'CANCELLED' }">
            {{ describe(reminder) }}
          </p>
          <p v-if="deferredUntil(reminder)" class="text-xs text-muted-foreground">
            {{
              t(
                reminder.attemptCount > 0
                  ? 'reminders.list.retrying'
                  : 'reminders.list.quietDeferred',
                {
                  time: formatTime(deferredUntil(reminder)!),
                },
              )
            }}
          </p>
          <p
            v-if="reminder.status === 'FAILED' && reminder.failureReason"
            class="text-xs text-muted-foreground"
          >
            {{ t(`reminders.failure.${reminder.failureReason}`) }}
          </p>
        </div>
        <Badge :variant="BADGE[reminder.status]" :data-status="reminder.status" class="shrink-0">
          {{ t(`reminders.status.${reminder.status}`) }}
        </Badge>
        <Button
          v-if="reminder.status === 'PENDING'"
          type="button"
          size="icon-xs"
          variant="ghost"
          class="-my-0.5 shrink-0"
          :aria-label="t('reminders.list.delete', { label: describe(reminder) })"
          @click="onDelete(reminder)"
        >
          <Trash2 aria-hidden="true" />
        </Button>
      </li>
    </ul>
    <p v-else-if="!loading" class="text-sm text-muted-foreground">
      {{ t('reminders.list.empty') }}
    </p>

    <p v-if="closed" class="text-sm text-muted-foreground">{{ t('reminders.closed') }}</p>
    <p v-else-if="full" class="text-sm text-muted-foreground">
      {{ t('reminders.limit', { max: MAX_PENDING_REMINDERS }) }}
    </p>
    <div v-else class="space-y-1.5">
      <Label for="reminder-choice">{{ t('reminders.addLabel') }}</Label>
      <div class="flex flex-wrap gap-2">
        <select id="reminder-choice" v-model="choice" :class="[nativeSelectClass, 'sm:w-48']">
          <option
            v-for="minutes in PRESET_OFFSETS"
            :key="minutes"
            :value="String(minutes)"
            :disabled="!task.dueAt"
          >
            {{ t('reminders.before', { offset: offsetText(minutes) }) }}
          </option>
          <option value="at">{{ t('reminders.at') }}</option>
        </select>
        <Input
          v-if="choice === 'at'"
          id="reminder-at"
          v-model="at"
          type="datetime-local"
          class="min-w-0 flex-1"
          :aria-label="t('reminders.atLabel')"
          :aria-invalid="!!error || undefined"
        />
        <Button type="button" variant="outline" :disabled="adding" @click="onAdd">
          {{ t('reminders.add') }}
        </Button>
      </div>
      <p v-if="error" role="alert" class="text-sm text-destructive">{{ error }}</p>
      <p v-else class="text-xs text-muted-foreground">
        {{ task.dueAt ? t('reminders.savedDueHint') : t('reminders.needDueHint') }}
      </p>
    </div>
  </section>
</template>
