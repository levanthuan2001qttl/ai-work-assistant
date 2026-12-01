<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Alert, AlertDescription } from '@/components/ui/alert'
import AppFormField from '@/components/AppFormField.vue'
import TimezoneSelect from '@/components/TimezoneSelect.vue'
import { toTypedSchema } from '@/lib/zod-form'
import { applyServerErrors } from '@/lib/form-errors'
import { SUPPORTED_LOCALES } from '@/i18n'
import { profileSchema } from '../schemas'
import { useProfileQuery, useUpdateProfileMutation } from '../queries'

const { t } = useI18n()
const { data: profile } = useProfileQuery()
const { mutateAsync: updateProfile, isPending } = useUpdateProfileMutation()

const { defineField, handleSubmit, errors, setFieldError, resetForm } = useForm({
  validationSchema: computed(() => toTypedSchema(profileSchema(t))),
  initialValues: { fullName: '', timezone: 'Asia/Ho_Chi_Minh', locale: 'vi' as 'vi' | 'en' },
})
const [fullName, fullNameAttrs] = defineField('fullName')
const [timezone] = defineField('timezone')
const [locale] = defineField('locale')

watch(
  profile,
  (user) => {
    if (user) {
      resetForm({
        values: {
          fullName: user.fullName,
          timezone: user.timezone,
          locale: user.locale as 'vi' | 'en',
        },
      })
    }
  },
  { immediate: true },
)

const status = ref<{ kind: 'success' | 'error'; message: string } | null>(null)

const onSubmit = handleSubmit(async (values) => {
  status.value = null
  try {
    await updateProfile(values)
    status.value = { kind: 'success', message: t('settings.profile.saved') }
  } catch (error) {
    const message = applyServerErrors(
      error,
      setFieldError,
      ['fullName', 'timezone', 'locale'],
      t('errors.unexpected'),
    )
    status.value = message ? { kind: 'error', message } : null
  }
})
</script>

<template>
  <form id="profile-form" class="space-y-4" novalidate @submit="onSubmit">
    <Alert
      v-if="status"
      :variant="status.kind === 'error' ? 'destructive' : 'default'"
      :role="status.kind === 'error' ? 'alert' : 'status'"
    >
      <AlertDescription>{{ status.message }}</AlertDescription>
    </Alert>

    <p v-if="profile" class="text-sm text-muted-foreground">{{ profile.email }}</p>

    <!-- Khóa các ô cho tới khi tải xong, tránh dữ liệu tải về ghi đè điều người dùng vừa nhập -->
    <fieldset :disabled="!profile" class="min-w-0 space-y-4">
      <AppFormField
        id="profile-fullName"
        :label="t('auth.fields.fullName')"
        :error="errors.fullName"
      >
        <Input
          id="profile-fullName"
          v-model="fullName"
          v-bind="fullNameAttrs"
          autocomplete="name"
          :aria-invalid="!!errors.fullName || undefined"
        />
      </AppFormField>

      <AppFormField
        id="profile-timezone"
        :label="t('auth.fields.timezone')"
        :error="errors.timezone"
      >
        <TimezoneSelect id="profile-timezone" v-model="timezone" :invalid="!!errors.timezone" />
      </AppFormField>

      <AppFormField
        id="profile-locale"
        :label="t('settings.profile.locale')"
        :error="errors.locale"
      >
        <select
          id="profile-locale"
          v-model="locale"
          class="h-8 w-full rounded-lg border border-input bg-transparent px-2 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 md:text-sm dark:bg-input/30"
        >
          <option v-for="code in SUPPORTED_LOCALES" :key="code" :value="code">
            {{ t(`languages.${code}`) }}
          </option>
        </select>
      </AppFormField>
    </fieldset>

    <Button type="submit" :disabled="isPending || !profile">
      {{ isPending ? t('common.loading') : t('common.save') }}
    </Button>
  </form>
</template>
