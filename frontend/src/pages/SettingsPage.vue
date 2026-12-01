<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import ProfileForm from '@/features/profile/components/ProfileForm.vue'
import ChangePasswordForm from '@/features/profile/components/ChangePasswordForm.vue'
import PreferencesForm from '@/features/settings/components/PreferencesForm.vue'
import { useSessionStore } from '@/stores/session'
import { detectTimezone } from '@/lib/timezones'

const { t } = useI18n()
const session = useSessionStore()
const timeZone = computed(() => session.user?.timezone ?? detectTimezone())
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
        <CardTitle>{{ t('settings.preferences.title') }}</CardTitle>
        <CardDescription>{{ t('settings.preferences.description', { timeZone }) }}</CardDescription>
      </CardHeader>
      <CardContent>
        <PreferencesForm />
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
