<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Label } from '@/components/ui/label'
import AppFormField from '@/components/AppFormField.vue'
import { toTypedSchema } from '@/lib/zod-form'
import { applyServerErrors } from '@/lib/form-errors'
import { nativeSelectClass } from '@/lib/styles'
import { formatOffset } from '@/features/reminders/format'
import type { UserSettingsResponse } from '@/api/types'
import { preferencesSchema } from '../schemas'
import { useSettingsQuery, useUpdateSettingsMutation } from '../queries'

/** Nhắc mặc định, giờ yên lặng, giờ và ngày làm việc (FR-USER-02, FR-REM-02, FR-REM-03). */
const { t } = useI18n()
const { data: settings, isError: loadFailed } = useSettingsQuery()
const { mutateAsync: updateSettings, isPending } = useUpdateSettingsMutation()

const REMINDER_CHOICES = [5, 10, 15, 30, 60, 120, 1440]
const WEEKDAYS = [1, 2, 3, 4, 5, 6, 7] as const

const { defineField, handleSubmit, errors, setFieldError, resetForm, setFieldValue } = useForm({
  validationSchema: computed(() => toTypedSchema(preferencesSchema(t))),
  initialValues: {
    defaultReminderMinutes: '30',
    quietHoursStart: '',
    quietHoursEnd: '',
    workStartTime: '08:30',
    workEndTime: '17:30',
    workDays: [1, 2, 3, 4, 5] as number[],
  },
})
const [defaultReminderMinutes] = defineField('defaultReminderMinutes')
const [quietHoursStart] = defineField('quietHoursStart')
const [quietHoursEnd] = defineField('quietHoursEnd')
const [workStartTime] = defineField('workStartTime')
const [workEndTime] = defineField('workEndTime')
const [workDays] = defineField('workDays')

function fill(value: UserSettingsResponse) {
  resetForm({
    values: {
      defaultReminderMinutes: value.defaultReminderMinutes
        ? String(value.defaultReminderMinutes)
        : '',
      quietHoursStart: value.quietHoursStart ?? '',
      quietHoursEnd: value.quietHoursEnd ?? '',
      workStartTime: value.workStartTime,
      workEndTime: value.workEndTime,
      workDays: [...value.workDays],
    },
  })
}
watch(settings, (value) => value && fill(value), { immediate: true })

/** Các lựa chọn nhắc mặc định; giữ cả giá trị đang lưu nếu không nằm trong danh sách. */
const reminderChoices = computed(() => {
  const saved = settings.value?.defaultReminderMinutes
  return saved && !REMINDER_CHOICES.includes(saved)
    ? [...REMINDER_CHOICES, saved].sort((a, b) => a - b)
    : REMINDER_CHOICES
})
const offsetText = (minutes: number) => formatOffset(minutes, (key, n) => t(key, n))

function toggleDay(day: number) {
  const days = workDays.value ?? []
  workDays.value = days.includes(day) ? days.filter((d) => d !== day) : [...days, day].sort()
}

function clearQuietHours() {
  setFieldValue('quietHoursStart', '')
  setFieldValue('quietHoursEnd', '')
}

const status = ref<{ kind: 'success' | 'error'; message: string } | null>(null)

const onSubmit = handleSubmit(async (values) => {
  status.value = null
  try {
    await updateSettings({
      workStartTime: values.workStartTime,
      workEndTime: values.workEndTime,
      workDays: values.workDays,
      defaultReminderMinutes: values.defaultReminderMinutes
        ? Number(values.defaultReminderMinutes)
        : undefined,
      quietHoursStart: values.quietHoursStart || undefined,
      quietHoursEnd: values.quietHoursEnd || undefined,
    })
    status.value = { kind: 'success', message: t('settings.preferences.saved') }
  } catch (error) {
    const message = applyServerErrors(
      error,
      setFieldError,
      [
        'defaultReminderMinutes',
        'quietHoursStart',
        'quietHoursEnd',
        'workStartTime',
        'workEndTime',
        'workDays',
      ],
      t('errors.unexpected'),
      // Lỗi kiểm tra chéo của server (quietHoursValid, workHoursValid) hiện ở ô kết thúc
      (field) =>
        ({ quietHoursValid: 'quietHoursEnd', workHoursValid: 'workEndTime' })[field] ??
        field.replace(/\[\d+]$/, ''),
    )
    status.value = message ? { kind: 'error', message } : null
  }
})
</script>

<template>
  <form id="preferences-form" class="space-y-5" novalidate @submit="onSubmit">
    <Alert v-if="loadFailed" variant="destructive" role="alert">
      <AlertDescription>{{ t('settings.preferences.loadError') }}</AlertDescription>
    </Alert>
    <Alert
      v-if="status"
      :variant="status.kind === 'error' ? 'destructive' : 'default'"
      :role="status.kind === 'error' ? 'alert' : 'status'"
    >
      <AlertDescription>{{ status.message }}</AlertDescription>
    </Alert>

    <!-- Khóa các ô cho tới khi tải xong, tránh dữ liệu tải về ghi đè điều người dùng vừa nhập -->
    <fieldset :disabled="!settings" class="min-w-0 space-y-5">
      <AppFormField
        id="pref-default-reminder"
        :label="t('settings.preferences.defaultReminder')"
        :error="errors.defaultReminderMinutes"
        :hint="t('settings.preferences.defaultReminderHint')"
      >
        <select
          id="pref-default-reminder"
          v-model="defaultReminderMinutes"
          :class="nativeSelectClass"
        >
          <option value="">{{ t('settings.preferences.noDefault') }}</option>
          <option v-for="minutes in reminderChoices" :key="minutes" :value="String(minutes)">
            {{ t('reminders.before', { offset: offsetText(minutes) }) }}
          </option>
        </select>
      </AppFormField>

      <fieldset class="space-y-1.5">
        <legend class="text-sm font-medium">{{ t('settings.preferences.quietHours') }}</legend>
        <div class="flex flex-wrap items-end gap-3">
          <div class="space-y-1">
            <Label for="pref-quiet-start" class="text-xs text-muted-foreground">
              {{ t('settings.preferences.quietStart') }}
            </Label>
            <Input
              id="pref-quiet-start"
              v-model="quietHoursStart"
              type="time"
              class="w-32"
              :aria-invalid="!!errors.quietHoursStart || undefined"
            />
          </div>
          <span class="pb-1.5 text-muted-foreground" aria-hidden="true">→</span>
          <div class="space-y-1">
            <Label for="pref-quiet-end" class="text-xs text-muted-foreground">
              {{ t('settings.preferences.quietEnd') }}
            </Label>
            <Input
              id="pref-quiet-end"
              v-model="quietHoursEnd"
              type="time"
              class="w-32"
              :aria-invalid="!!errors.quietHoursEnd || undefined"
              :aria-describedby="errors.quietHoursEnd ? 'pref-quiet-error' : 'pref-quiet-hint'"
            />
          </div>
          <Button
            v-if="quietHoursStart || quietHoursEnd"
            type="button"
            variant="ghost"
            size="sm"
            @click="clearQuietHours"
          >
            {{ t('settings.preferences.clearQuietHours') }}
          </Button>
        </div>
        <p v-if="errors.quietHoursEnd" id="pref-quiet-error" class="text-sm text-destructive">
          {{ errors.quietHoursEnd }}
        </p>
        <p v-else id="pref-quiet-hint" class="text-xs text-muted-foreground">
          {{ t('settings.preferences.quietHoursHint') }}
        </p>
      </fieldset>

      <fieldset class="space-y-1.5">
        <legend class="text-sm font-medium">{{ t('settings.preferences.workHours') }}</legend>
        <div class="flex flex-wrap items-end gap-3">
          <div class="space-y-1">
            <Label for="pref-work-start" class="text-xs text-muted-foreground">
              {{ t('settings.preferences.workStart') }}
            </Label>
            <Input
              id="pref-work-start"
              v-model="workStartTime"
              type="time"
              class="w-32"
              :aria-invalid="!!errors.workStartTime || undefined"
            />
          </div>
          <span class="pb-1.5 text-muted-foreground" aria-hidden="true">→</span>
          <div class="space-y-1">
            <Label for="pref-work-end" class="text-xs text-muted-foreground">
              {{ t('settings.preferences.workEnd') }}
            </Label>
            <Input
              id="pref-work-end"
              v-model="workEndTime"
              type="time"
              class="w-32"
              :aria-invalid="!!errors.workEndTime || undefined"
            />
          </div>
        </div>
        <p v-if="errors.workStartTime || errors.workEndTime" class="text-sm text-destructive">
          {{ errors.workStartTime ?? errors.workEndTime }}
        </p>
        <p v-else class="text-xs text-muted-foreground">
          {{ t('settings.preferences.workHoursHint') }}
        </p>
      </fieldset>

      <fieldset class="space-y-1.5">
        <legend class="text-sm font-medium">{{ t('settings.preferences.workDays') }}</legend>
        <div class="flex flex-wrap gap-1.5">
          <Button
            v-for="day in WEEKDAYS"
            :key="day"
            type="button"
            size="sm"
            class="w-11"
            :variant="workDays?.includes(day) ? 'default' : 'outline'"
            :aria-pressed="workDays?.includes(day) ?? false"
            :aria-label="t(`settings.preferences.weekdaysLong.${day}`)"
            :data-day="day"
            @click="toggleDay(day)"
          >
            {{ t(`settings.preferences.weekdays.${day}`) }}
          </Button>
        </div>
        <p v-if="errors.workDays" class="text-sm text-destructive">{{ errors.workDays }}</p>
      </fieldset>
    </fieldset>

    <Button type="submit" :disabled="isPending || !settings">
      {{ isPending ? t('common.loading') : t('common.save') }}
    </Button>
  </form>
</template>
