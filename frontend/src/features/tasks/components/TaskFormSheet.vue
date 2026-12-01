<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { toast } from 'vue-sonner'
import { Trash2 } from '@lucide/vue'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'
import { Alert, AlertDescription } from '@/components/ui/alert'
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import AppFormField from '@/components/AppFormField.vue'
import { toTypedSchema } from '@/lib/zod-form'
import { applyServerErrors } from '@/lib/form-errors'
import { fromDateTimeLocalValue, quickDueValue, toDateTimeLocalValue } from '@/lib/datetime'
import { nativeSelectClass as selectClass } from '@/lib/styles'
import { toProblem } from '@/api/problem'
import { TASK_PRIORITIES, TASK_STATUSES, type TaskResponse } from '@/api/types'
import TaskReminders from '@/features/reminders/components/TaskReminders.vue'
import { PRESET_OFFSETS, formatOffset } from '@/features/reminders/format'
import { useSettingsQuery } from '@/features/settings/queries'
import { REMINDER_DEFAULT, REMINDER_NONE, taskFormSchema, toReminderInputs } from '../schemas'
import {
  useCreateTaskMutation,
  useDeleteTaskMutation,
  useTaskQuery,
  useUpdateTaskMutation,
  useChangeTaskStatusMutation,
} from '../queries'

/** Bảng thêm/sửa task. `taskId` = null là thêm mới. */
const props = defineProps<{ open: boolean; taskId: string | null; timeZone: string }>()
const emit = defineEmits<{ 'update:open': [open: boolean] }>()

const { t } = useI18n()
const isEdit = computed(() => props.taskId !== null)

const { data: task, isError: loadFailed, refetch } = useTaskQuery(() => props.taskId)
const { mutateAsync: createTask, isPending: creating } = useCreateTaskMutation()
const { mutateAsync: updateTask, isPending: updating } = useUpdateTaskMutation()
const { mutateAsync: changeStatus } = useChangeTaskStatusMutation()
const { mutateAsync: deleteTask, isPending: deleting } = useDeleteTaskMutation()

const emptyValues = () => ({
  title: '',
  description: '',
  priority: 'MEDIUM' as const,
  status: 'TODO' as const,
  dueAt: '',
  estimatedMinutes: undefined as number | undefined,
  reminder: REMINDER_DEFAULT,
})

// Nhãn "Theo cài đặt (trước hạn 30 phút)" lấy từ cài đặt của người dùng
const { data: settings } = useSettingsQuery()
const offsetText = (minutes: number) => formatOffset(minutes, (key, n) => t(key, n))
const defaultReminderLabel = computed(() => {
  if (!settings.value) return t('reminders.defaultOptionPlain')
  const minutes = settings.value.defaultReminderMinutes
  return minutes
    ? t('reminders.defaultOption', { offset: offsetText(minutes) })
    : t('reminders.defaultOptionOff')
})

const { defineField, handleSubmit, errors, setFieldError, setFieldValue, resetForm } = useForm({
  validationSchema: computed(() => toTypedSchema(taskFormSchema(t))),
  initialValues: emptyValues(),
})
const [title, titleAttrs] = defineField('title')
const [description] = defineField('description')
const [priority] = defineField('priority')
const [status] = defineField('status')
const [dueAt] = defineField('dueAt')
const [estimatedMinutes] = defineField('estimatedMinutes')
const [reminder] = defineField('reminder')

// Bỏ hạn thì không còn nhắc trước hạn được: quay về "Theo cài đặt"
watch(dueAt, (value) => {
  if (!value && /^\d+$/.test(reminder.value)) reminder.value = REMINDER_DEFAULT
})

const formError = ref<string | null>(null)
const conflict = ref(false)
const confirmDelete = ref(false)

function fill(value: TaskResponse | undefined) {
  if (!value) return
  resetForm({
    values: {
      title: value.title,
      description: value.description ?? '',
      priority: value.priority,
      status: value.status,
      dueAt: toDateTimeLocalValue(value.dueAt, props.timeZone),
      estimatedMinutes: value.estimatedMinutes ?? undefined,
      reminder: REMINDER_DEFAULT,
    },
  })
}

// Mở bảng: điền dữ liệu task (sửa) hoặc làm trống (thêm mới)
watch(
  () => [props.open, props.taskId, task.value] as const,
  ([open, taskId, value]) => {
    if (!open) return
    formError.value = null
    conflict.value = false
    if (taskId) fill(value)
    else resetForm({ values: emptyValues() })
  },
  { immediate: true },
)

async function reload() {
  const result = await refetch()
  conflict.value = false
  fill(result.data)
}

const onSubmit = handleSubmit(async (values) => {
  formError.value = null
  conflict.value = false
  const due = fromDateTimeLocalValue(values.dueAt, props.timeZone)
  try {
    if (!isEdit.value) {
      await createTask({
        title: values.title,
        description: values.description || undefined,
        priority: values.priority,
        dueAt: due ?? undefined,
        estimatedMinutes: values.estimatedMinutes,
        reminders: toReminderInputs(values.reminder),
      })
      toast.success(t('tasks.toast.created'))
    } else if (task.value) {
      const updated = await updateTask({
        id: task.value.id,
        body: {
          title: values.title,
          description: values.description || undefined,
          priority: values.priority,
          dueAt: due ?? undefined,
          estimatedMinutes: values.estimatedMinutes,
          version: task.value.version,
        },
      })
      if (values.status !== updated.status) {
        await changeStatus({ id: updated.id, status: values.status })
      }
      toast.success(t('tasks.toast.saved'))
    }
    emit('update:open', false)
  } catch (error) {
    if (toProblem(error)?.code === 'VERSION_CONFLICT') {
      conflict.value = true
      return
    }
    formError.value = applyServerErrors(
      error,
      setFieldError,
      ['title', 'description', 'priority', 'dueAt', 'estimatedMinutes', 'reminder'],
      t('errors.unexpected'),
      // Lỗi của lời nhắc gửi kèm (reminders[0].offsetMinutes…) hiện dưới ô "Nhắc việc"
      (field) => (field.startsWith('reminders') ? 'reminder' : field),
    )
  }
})

async function onDelete() {
  if (!task.value) return
  try {
    await deleteTask(task.value.id)
    toast.success(t('tasks.toast.deleted'))
    confirmDelete.value = false
    emit('update:open', false)
  } catch (error) {
    confirmDelete.value = false
    formError.value = applyServerErrors(error, () => {}, [], t('errors.unexpected'))
  }
}
</script>

<template>
  <Sheet :open="open" @update:open="emit('update:open', $event)">
    <SheetContent class="overflow-y-auto data-[side=right]:w-full data-[side=right]:sm:max-w-lg">
      <SheetHeader>
        <SheetTitle>{{
          isEdit ? t('tasks.form.editTitle') : t('tasks.form.createTitle')
        }}</SheetTitle>
        <SheetDescription>{{ t('tasks.form.dueHint', { timeZone }) }}</SheetDescription>
      </SheetHeader>

      <Alert v-if="isEdit && loadFailed" variant="destructive" role="alert" class="mx-4">
        <AlertDescription>{{ t('tasks.form.loadError') }}</AlertDescription>
      </Alert>

      <form id="task-form" class="space-y-4 px-4" novalidate @submit="onSubmit">
        <Alert v-if="conflict" variant="destructive" role="alert">
          <AlertDescription class="flex flex-col gap-2">
            {{ t('tasks.form.conflict') }}
            <Button type="button" size="sm" variant="outline" class="self-start" @click="reload">
              {{ t('tasks.form.reload') }}
            </Button>
          </AlertDescription>
        </Alert>
        <Alert v-if="formError" variant="destructive" role="alert">
          <AlertDescription>{{ formError }}</AlertDescription>
        </Alert>

        <AppFormField id="task-title" :label="t('tasks.form.title')" :error="errors.title">
          <Input
            id="task-title"
            v-model="title"
            v-bind="titleAttrs"
            :aria-invalid="!!errors.title || undefined"
          />
        </AppFormField>

        <AppFormField
          id="task-description"
          :label="t('tasks.form.description')"
          :error="errors.description"
        >
          <Textarea id="task-description" v-model="description" rows="4" />
        </AppFormField>

        <div class="grid gap-4 sm:grid-cols-2">
          <AppFormField id="task-priority" :label="t('tasks.form.priority')">
            <select id="task-priority" v-model="priority" :class="selectClass">
              <option v-for="value in TASK_PRIORITIES" :key="value" :value="value">
                {{ t(`tasks.priority.${value}`) }}
              </option>
            </select>
          </AppFormField>

          <AppFormField v-if="isEdit" id="task-status" :label="t('tasks.form.status')">
            <select id="task-status" v-model="status" :class="selectClass">
              <option v-for="value in TASK_STATUSES" :key="value" :value="value">
                {{ t(`tasks.status.${value}`) }}
              </option>
            </select>
          </AppFormField>
        </div>

        <AppFormField id="task-due" :label="t('tasks.form.dueAt')" :error="errors.dueAt">
          <Input id="task-due" v-model="dueAt" type="datetime-local" />
          <div class="flex flex-wrap gap-1.5 pt-1">
            <Button
              type="button"
              size="xs"
              variant="outline"
              @click="setFieldValue('dueAt', quickDueValue('today', timeZone))"
            >
              {{ t('tasks.form.quickToday') }}
            </Button>
            <Button
              type="button"
              size="xs"
              variant="outline"
              @click="setFieldValue('dueAt', quickDueValue('tomorrow', timeZone))"
            >
              {{ t('tasks.form.quickTomorrow') }}
            </Button>
            <Button
              v-if="dueAt"
              type="button"
              size="xs"
              variant="ghost"
              @click="setFieldValue('dueAt', '')"
            >
              {{ t('tasks.form.clearDue') }}
            </Button>
          </div>
        </AppFormField>

        <AppFormField
          id="task-estimate"
          :label="t('tasks.form.estimatedMinutes')"
          :error="errors.estimatedMinutes"
        >
          <Input
            id="task-estimate"
            v-model="estimatedMinutes"
            type="number"
            min="1"
            max="1440"
            inputmode="numeric"
            :aria-invalid="!!errors.estimatedMinutes || undefined"
          />
        </AppFormField>

        <AppFormField
          v-if="!isEdit"
          id="task-reminder"
          :label="t('reminders.field')"
          :error="errors.reminder"
          :hint="dueAt ? undefined : t('reminders.needDueHint')"
        >
          <select
            id="task-reminder"
            v-model="reminder"
            :class="selectClass"
            :aria-invalid="!!errors.reminder || undefined"
          >
            <option :value="REMINDER_DEFAULT">{{ defaultReminderLabel }}</option>
            <option :value="REMINDER_NONE">{{ t('reminders.none') }}</option>
            <option
              v-for="minutes in PRESET_OFFSETS"
              :key="minutes"
              :value="String(minutes)"
              :disabled="!dueAt"
            >
              {{ t('reminders.before', { offset: offsetText(minutes) }) }}
            </option>
          </select>
        </AppFormField>
      </form>

      <TaskReminders v-if="isEdit && task" :task="task" :time-zone="timeZone" />

      <SheetFooter class="flex-row justify-between gap-2">
        <Button
          v-if="isEdit"
          type="button"
          variant="destructive"
          :disabled="!task || deleting"
          @click="confirmDelete = true"
        >
          <Trash2 aria-hidden="true" />
          {{ t('tasks.form.delete') }}
        </Button>
        <Button
          type="submit"
          form="task-form"
          class="ml-auto"
          :disabled="creating || updating || (isEdit && !task)"
        >
          {{
            creating || updating
              ? t('common.loading')
              : isEdit
                ? t('common.save')
                : t('tasks.form.create')
          }}
        </Button>
      </SheetFooter>
    </SheetContent>
  </Sheet>

  <AlertDialog v-model:open="confirmDelete">
    <AlertDialogContent>
      <AlertDialogHeader>
        <AlertDialogTitle>{{ t('tasks.deleteDialog.title') }}</AlertDialogTitle>
        <AlertDialogDescription>
          {{ t('tasks.deleteDialog.description', { title: task?.title ?? '' }) }}
        </AlertDialogDescription>
      </AlertDialogHeader>
      <AlertDialogFooter>
        <AlertDialogCancel>{{ t('common.cancel') }}</AlertDialogCancel>
        <AlertDialogAction variant="destructive" :disabled="deleting" @click.prevent="onDelete">
          {{ t('tasks.deleteDialog.confirm') }}
        </AlertDialogAction>
      </AlertDialogFooter>
    </AlertDialogContent>
  </AlertDialog>
</template>
