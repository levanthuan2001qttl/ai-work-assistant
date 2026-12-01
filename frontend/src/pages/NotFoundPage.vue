<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Button } from '@/components/ui/button'

const { t } = useI18n()
const router = useRouter()
</script>

<template>
  <main class="flex min-h-screen flex-col items-center justify-center gap-4 px-4 text-center">
    <p class="text-6xl font-bold">404</p>
    <h1 class="text-xl font-semibold">{{ t('notFound.title') }}</h1>
    <Button size="lg" @click="router.push({ name: 'dashboard' })">{{ t('notFound.back') }}</Button>
  </main>
</template>
