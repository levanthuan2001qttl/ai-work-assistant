<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Badge } from '@/components/ui/badge'
import type { TaskPriority } from '@/api/types'

defineProps<{ priority: TaskPriority }>()

const { t } = useI18n()

const styles: Record<TaskPriority, string> = {
  URGENT: 'border-transparent bg-destructive/15 text-destructive',
  HIGH: 'border-transparent bg-orange-500/15 text-orange-700 dark:text-orange-400',
  MEDIUM: 'border-transparent bg-secondary text-secondary-foreground',
  LOW: 'border-border bg-transparent text-muted-foreground',
}
</script>

<template>
  <Badge :class="styles[priority]" :data-priority="priority">
    {{ t(`tasks.priority.${priority}`) }}
  </Badge>
</template>
