<script setup lang="ts">
import { Label } from '@/components/ui/label'

/** Nhãn + ô nhập (slot) + gợi ý/lỗi. `id` phải trùng id của ô nhập bên trong. */
defineProps<{
  id: string
  label: string
  error?: string
  hint?: string
}>()
</script>

<template>
  <div class="space-y-1.5">
    <Label :for="id">{{ label }}</Label>
    <slot />
    <p v-if="error" :id="`${id}-error`" class="text-sm text-destructive">{{ error }}</p>
    <p v-else-if="hint" :id="`${id}-hint`" class="text-xs text-muted-foreground">{{ hint }}</p>
  </div>
</template>
