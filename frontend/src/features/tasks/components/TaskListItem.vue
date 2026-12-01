<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Checkbox } from '@/components/ui/checkbox'
import { formatDue } from '@/lib/datetime'
import type { TaskSummary } from '@/api/types'
import TaskPriorityBadge from './TaskPriorityBadge.vue'

const props = defineProps<{ task: TaskSummary; timeZone: string }>()
const emit = defineEmits<{ open: [id: string]; toggle: [task: TaskSummary] }>()

const { t } = useI18n()

const done = computed(() => props.task.status === 'DONE')
const closed = computed(() => done.value || props.task.status === 'CANCELLED')
const dueLabel = computed(() =>
  props.task.dueAt
    ? formatDue(props.task.dueAt, props.timeZone, {
        today: t('tasks.today'),
        tomorrow: t('tasks.tomorrow'),
        yesterday: t('tasks.yesterday'),
      })
    : t('tasks.noDue'),
)
</script>

<template>
  <li
    class="flex items-center gap-3 rounded-lg border bg-card px-3 py-2.5 transition-colors hover:bg-muted/50"
    :class="{ 'border-destructive/40': task.overdue }"
    :data-task-id="task.id"
  >
    <Checkbox
      :model-value="done"
      :disabled="task.status === 'CANCELLED'"
      :aria-label="t('tasks.markDone', { title: task.title })"
      @update:model-value="emit('toggle', task)"
    />
    <button
      type="button"
      class="flex min-w-0 flex-1 flex-col items-start gap-0.5 text-left"
      @click="emit('open', task.id)"
    >
      <span
        class="w-full truncate text-sm font-medium"
        :class="{ 'text-muted-foreground line-through': closed }"
      >
        {{ task.title }}
      </span>
      <span
        class="text-xs"
        :class="task.overdue ? 'font-medium text-destructive' : 'text-muted-foreground'"
        data-testid="task-due"
      >
        <template v-if="task.overdue">{{ t('tasks.overdue') }} · </template>{{ dueLabel }}
        <template v-if="task.status === 'IN_PROGRESS' || task.status === 'CANCELLED'">
          · {{ t(`tasks.status.${task.status}`) }}
        </template>
      </span>
    </button>
    <TaskPriorityBadge :priority="task.priority" />
  </li>
</template>
