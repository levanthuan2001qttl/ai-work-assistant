<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useForm } from 'vee-validate'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Alert, AlertDescription } from '@/components/ui/alert'
import AppFormField from '@/components/AppFormField.vue'
import { toTypedSchema } from '@/lib/zod-form'
import { applyServerErrors } from '@/lib/form-errors'
import { loginSchema } from '@/features/auth/schemas'
import { useLoginMutation } from '@/features/auth/queries'

const { t } = useI18n()

const { defineField, handleSubmit, errors, setFieldError } = useForm({
  validationSchema: computed(() => toTypedSchema(loginSchema(t))),
  initialValues: { email: '', password: '' },
})
const [email, emailAttrs] = defineField('email')
const [password, passwordAttrs] = defineField('password')

const { mutateAsync: login, isPending } = useLoginMutation()
const formError = ref<string | null>(null)

const onSubmit = handleSubmit(async (values) => {
  formError.value = null
  try {
    await login(values)
  } catch (error) {
    formError.value = applyServerErrors(
      error,
      setFieldError,
      ['email', 'password'],
      t('errors.unexpected'),
    )
  }
})
</script>

<template>
  <section>
    <h1 class="mb-6 text-xl font-semibold">{{ t('auth.login.title') }}</h1>

    <form class="space-y-4" novalidate @submit="onSubmit">
      <Alert v-if="formError" variant="destructive" role="alert">
        <AlertDescription>{{ formError }}</AlertDescription>
      </Alert>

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

      <AppFormField id="password" :label="t('auth.fields.password')" :error="errors.password">
        <Input
          id="password"
          v-model="password"
          v-bind="passwordAttrs"
          type="password"
          autocomplete="current-password"
          :aria-invalid="!!errors.password || undefined"
        />
      </AppFormField>

      <Button type="submit" size="lg" class="w-full" :disabled="isPending">
        {{ isPending ? t('common.loading') : t('auth.login.submit') }}
      </Button>
    </form>

    <p class="mt-6 text-sm">
      {{ t('auth.login.noAccount') }}
      <RouterLink :to="{ name: 'register' }" class="font-medium underline-offset-4 hover:underline">
        {{ t('auth.login.registerLink') }}
      </RouterLink>
    </p>
  </section>
</template>
