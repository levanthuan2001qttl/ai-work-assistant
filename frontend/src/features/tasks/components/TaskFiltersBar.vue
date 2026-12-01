<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { Search } from '@lucide/vue'
import { Input } from '@/components/ui/input'
import { Checkbox } from '@/components/ui/checkbox'
import { Label } from '@/components/ui/label'
import { TASK_PRIORITIES } from '@/api/types'
import { TASK_SORTS, TASK_VIEWS, type TaskFilterState } from '../filters'

const filters = defineModel<TaskFilterState>({ required: true })
const { t } = useI18n()

const sortLabels: Record<(typeof TASK_SORTS)[number], string> = {
  'dueAt,asc': 'tasks.sort.dueAsc',
  'priority,desc': 'tasks.sort.priorityDesc',
  'createdAt,desc': 'tasks.sort.createdDesc',
  'updatedAt,desc': 'tasks.sort.updatedDesc',
}

const selectClass =
  'h-8 rounded-lg border border-input bg-transparent px-2 text-sm outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 dark:bg-input/30'
</script>

<template>
  <div class="flex flex-col gap-3 md:flex-row md:flex-wrap md:items-center">
    <div class="relative md:w-64">
      <Search
        class="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground"
        aria-hidden="true"
      />
      <Input
        id="task-search"
        v-model="filters.q"
        type="search"
        class="pl-8"
        :placeholder="t('tasks.searchPlaceholder')"
        :aria-label="t('tasks.searchPlaceholder')"
      />
    </div>

    <div class="flex flex-wrap items-center gap-2">
      <select
        id="task-view"
        v-model="filters.view"
        :class="selectClass"
        :aria-label="t('tasks.view.label')"
      >
        <option v-for="view in TASK_VIEWS" :key="view" :value="view">
          {{ t(`tasks.view.${view}`) }}
        </option>
      </select>

      <select
        id="task-priority-filter"
        v-model="filters.priority"
        :class="selectClass"
        :aria-label="t('tasks.filters.priority')"
      >
        <option value="">{{ t('tasks.filters.anyPriority') }}</option>
        <option v-for="priority in TASK_PRIORITIES" :key="priority" :value="priority">
          {{ t(`tasks.priority.${priority}`) }}
        </option>
      </select>

      <select
        id="task-sort"
        v-model="filters.sort"
        :class="selectClass"
        :aria-label="t('tasks.filters.sort')"
      >
        <option v-for="sort in TASK_SORTS" :key="sort" :value="sort">
          {{ t(sortLabels[sort]) }}
        </option>
      </select>

      <div class="flex items-center gap-2 px-1">
        <Checkbox
          id="task-overdue-filter"
          :model-value="filters.overdue"
          @update:model-value="filters.overdue = $event === true"
        />
        <Label for="task-overdue-filter" class="text-sm font-normal">
          {{ t('tasks.filters.overdueOnly') }}
        </Label>
      </div>
    </div>
  </div>
</template>
