<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { SUPPORTED_LOCALES, setLocale, type AppLocale } from '@/i18n'
import { Button } from '@/components/ui/button'

const { locale, t } = useI18n()

const labels: Record<AppLocale, string> = { vi: 'VI', en: 'EN' }
</script>

<template>
  <div role="group" :aria-label="t('nav.language')" class="inline-flex gap-1">
    <Button
      v-for="code in SUPPORTED_LOCALES"
      :key="code"
      size="xs"
      :variant="locale === code ? 'default' : 'ghost'"
      :aria-pressed="locale === code"
      @click="setLocale(code)"
    >
      {{ labels[code] }}
    </Button>
  </div>
</template>
