<script setup lang="ts">
import { RouterView } from 'vue-router'
import { useI18n } from 'vue-i18n'
import AppLanguageSwitcher from '@/components/AppLanguageSwitcher.vue'

const { t } = useI18n()
</script>

<template>
  <div class="flex min-h-screen flex-col items-center justify-center bg-muted/40 px-4 py-10">
    <div class="mb-6 text-center">
      <p class="text-2xl font-semibold">{{ t('app.name') }}</p>
      <p class="text-sm text-muted-foreground">{{ t('app.tagline') }}</p>
    </div>
    <main class="w-full max-w-md rounded-xl border bg-card p-6 text-card-foreground shadow-sm">
      <RouterView />
    </main>
    <div class="mt-6">
      <AppLanguageSwitcher />
    </div>
  </div>
</template>
