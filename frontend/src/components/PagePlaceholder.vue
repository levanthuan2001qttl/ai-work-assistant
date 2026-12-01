<script setup lang="ts">
import { useI18n } from 'vue-i18n'

defineProps<{ titleKey: string }>()

const { t } = useI18n()
</script>

<template>
  <section>
    <h1 class="mb-2 text-2xl font-semibold">{{ t(titleKey) }}</h1>
    <p class="text-muted-foreground">{{ t('common.comingSoon') }}</p>
    <slot />
  </section>
</template>
