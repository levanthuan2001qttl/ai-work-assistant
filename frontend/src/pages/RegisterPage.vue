<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Alert, AlertDescription } from '@/components/ui/alert'
import AppFormField from '@/components/AppFormField.vue'
import TimezoneSelect from '@/components/TimezoneSelect.vue'
import { toTypedSchema } from '@/lib/zod-form'
import { applyServerErrors } from '@/lib/form-errors'
import { detectTimezone } from '@/lib/timezones'
import { toProblem } from '@/api/problem'
import { registerSchema } from '@/features/auth/schemas'
import { useRegisterMutation } from '@/features/auth/queries'

const { t, locale } = useI18n()

const { defineField, handleSubmit, errors, setFieldError } = useForm({
  validationSchema: computed(() => toTypedSchema(registerSchema(t))),
  initialValues: { fullName: '', email: '', password: '', timezone: detectTimezone() },
})
const [fullName, fullNameAttrs] = defineField('fullName')
const [email, emailAttrs] = defineField('email')
const [password, passwordAttrs] = defineField('password')
const [timezone] = defineField('timezone')

const { mutateAsync: register, isPending } = useRegisterMutation()
const formError = ref<string | null>(null)

const onSubmit = handleSubmit(async (values) => {
  formError.value = null
  try {
    await register({ ...values, locale: locale.value })
  } catch (error) {
    const problem = toProblem(error)
    if (problem?.code === 'EMAIL_ALREADY_EXISTS') {
      setFieldError('email', problem.title ?? t('errors.unexpected'))
      return
    }
    formError.value = applyServerErrors(
      error,
      setFieldError,
      ['fullName', 'email', 'password', 'timezone'],
      t('errors.unexpected'),
    )
  }
})
</script>

<template>
  <section>
    <h1 class="mb-6 text-xl font-semibold">{{ t('auth.register.title') }}</h1>

    <form class="space-y-4" novalidate @submit="onSubmit">
      <Alert v-if="formError" variant="destructive" role="alert">
        <AlertDescription>{{ formError }}</AlertDescription>
      </Alert>

      <AppFormField id="fullName" :label="t('auth.fields.fullName')" :error="errors.fullName">
        <Input
          id="fullName"
          v-model="fullName"
          v-bind="fullNameAttrs"
          autocomplete="name"
          :aria-invalid="!!errors.fullName || undefined"
        />
      </AppFormField>

      <AppFormField id="email" :label="t('auth.fields.email')" :error="errors.email">
        <Input
          id="email"
          v-model="email"
          v-bind="emailAttrs"
          type="email"
          autocomplete="email"
          :aria-invalid="!!errors.email || undefined"
        />
      </AppFormField>

      <AppFormField
        id="password"
        :label="t('auth.fields.password')"
        :error="errors.password"
        :hint="t('auth.fields.passwordHint')"
      >
        <Input
          id="password"
          v-model="password"
          v-bind="passwordAttrs"
          type="password"
          autocomplete="new-password"
          :aria-invalid="!!errors.password || undefined"
        />
      </AppFormField>

      <AppFormField
        id="timezone"
        :label="t('auth.fields.timezone')"
        :error="errors.timezone"
        :hint="t('auth.fields.timezoneHint')"
      >
        <TimezoneSelect id="timezone" v-model="timezone" :invalid="!!errors.timezone" />
      </AppFormField>

      <Button type="submit" size="lg" class="w-full" :disabled="isPending">
        {{ isPending ? t('common.loading') : t('auth.register.submit') }}
      </Button>
    </form>

    <p class="mt-6 text-sm">
      {{ t('auth.register.hasAccount') }}
      <RouterLink :to="{ name: 'login' }" class="font-medium underline-offset-4 hover:underline">
        {{ t('auth.register.loginLink') }}
      </RouterLink>
    </p>
  </section>
</template>
