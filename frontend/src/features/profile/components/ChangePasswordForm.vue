<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Alert, AlertDescription } from '@/components/ui/alert'
import AppFormField from '@/components/AppFormField.vue'
import { toTypedSchema } from '@/lib/zod-form'
import { applyServerErrors } from '@/lib/form-errors'
import { toProblem } from '@/api/problem'
import { changePasswordSchema } from '../schemas'
import { useChangePasswordMutation } from '../queries'

const { t } = useI18n()
const { mutateAsync: changePassword, isPending } = useChangePasswordMutation()

const { defineField, handleSubmit, errors, setFieldError, resetForm } = useForm({
  validationSchema: computed(() => toTypedSchema(changePasswordSchema(t))),
  initialValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
})
const [currentPassword, currentAttrs] = defineField('currentPassword')
const [newPassword, newAttrs] = defineField('newPassword')
const [confirmPassword, confirmAttrs] = defineField('confirmPassword')

const status = ref<{ kind: 'success' | 'error'; message: string } | null>(null)

const onSubmit = handleSubmit(async (values) => {
  status.value = null
  try {
    await changePassword({
      currentPassword: values.currentPassword,
      newPassword: values.newPassword,
    })
    resetForm()
    status.value = { kind: 'success', message: t('settings.password.changed') }
  } catch (error) {
    const problem = toProblem(error)
    if (problem?.code === 'INCORRECT_PASSWORD') {
      setFieldError('currentPassword', problem.title ?? t('errors.unexpected'))
      return
    }
    const message = applyServerErrors(
      error,
      setFieldError,
      ['currentPassword', 'newPassword'],
      t('errors.unexpected'),
    )
    status.value = message ? { kind: 'error', message } : null
  }
})
</script>

<template>
  <form id="password-form" class="space-y-4" novalidate @submit="onSubmit">
    <Alert
      v-if="status"
      :variant="status.kind === 'error' ? 'destructive' : 'default'"
      :role="status.kind === 'error' ? 'alert' : 'status'"
    >
      <AlertDescription>{{ status.message }}</AlertDescription>
    </Alert>

    <AppFormField
      id="currentPassword"
      :label="t('settings.password.current')"
      :error="errors.currentPassword"
    >
      <Input
        id="currentPassword"
        v-model="currentPassword"
        v-bind="currentAttrs"
        type="password"
        autocomplete="current-password"
        :aria-invalid="!!errors.currentPassword || undefined"
      />
    </AppFormField>

    <AppFormField
      id="newPassword"
      :label="t('settings.password.new')"
      :error="errors.newPassword"
      :hint="t('auth.fields.passwordHint')"
    >
      <Input
        id="newPassword"
        v-model="newPassword"
        v-bind="newAttrs"
        type="password"
        autocomplete="new-password"
        :aria-invalid="!!errors.newPassword || undefined"
      />
    </AppFormField>

    <AppFormField
      id="confirmPassword"
      :label="t('settings.password.confirm')"
      :error="errors.confirmPassword"
    >
      <Input
        id="confirmPassword"
        v-model="confirmPassword"
        v-bind="confirmAttrs"
        type="password"
        autocomplete="new-password"
        :aria-invalid="!!errors.confirmPassword || undefined"
      />
    </AppFormField>

    <Button type="submit" :disabled="isPending">
      {{ isPending ? t('common.loading') : t('settings.password.submit') }}
    </Button>
  </form>
</template>
