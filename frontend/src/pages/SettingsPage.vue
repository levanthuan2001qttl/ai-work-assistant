<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import ProfileForm from '@/features/profile/components/ProfileForm.vue'
import ChangePasswordForm from '@/features/profile/components/ChangePasswordForm.vue'

const { t } = useI18n()
</script>

<template>
  <section class="max-w-2xl space-y-6">
    <h1 class="text-2xl font-semibold">{{ t('settings.title') }}</h1>

    <Card>
      <CardHeader>
        <CardTitle>{{ t('settings.profile.title') }}</CardTitle>
        <CardDescription>{{ t('settings.profile.description') }}</CardDescription>
      </CardHeader>
      <CardContent>
        <ProfileForm />
      </CardContent>
    </Card>

    <Card>
      <CardHeader>
        <CardTitle>{{ t('settings.password.title') }}</CardTitle>
        <CardDescription>{{ t('settings.password.description') }}</CardDescription>
      </CardHeader>
      <CardContent>
        <ChangePasswordForm />
      </CardContent>
    </Card>
  </section>
</template>
