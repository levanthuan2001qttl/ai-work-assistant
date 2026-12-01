<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<template>
  <section>
    <h1 class="mb-2 text-xl font-semibold">{{ t('auth.register.title') }}</h1>
    <p class="mb-6 text-sm text-muted-foreground">{{ t('common.comingSoon') }}</p>
    <p class="text-sm">
      {{ t('auth.register.hasAccount') }}
      <RouterLink :to="{ name: 'login' }" class="font-medium underline-offset-4 hover:underline">
        {{ t('auth.register.loginLink') }}
      </RouterLink>
    </p>
  </section>
</template>
