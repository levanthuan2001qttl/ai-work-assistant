<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { AlertTriangle, CalendarClock, CircleDashed, Loader, Plus } from '@lucide/vue'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { useSessionStore } from '@/stores/session'
import { detectTimezone } from '@/lib/timezones'
import { dayKey, formatDayHeading } from '@/lib/datetime'
import TaskListItem from '@/features/tasks/components/TaskListItem.vue'
import { useToggleDone } from '@/features/tasks/useToggleDone'
import StatTile from '@/features/dashboard/components/StatTile.vue'
import CompletionChart from '@/features/dashboard/components/CompletionChart.vue'
import {
  useDashboardSummaryQuery,
  useTodayTasksQuery,
  useUpcomingTasksQuery,
} from '@/features/dashboard/queries'
import type { TaskSummary } from '@/api/types'

const { t, locale } = useI18n()
const router = useRouter()
const session = useSessionStore()
const timeZone = computed(() => session.user?.timezone ?? detectTimezone())

const summary = useDashboardSummaryQuery()
const today = useTodayTasksQuery()
const upcoming = useUpcomingTasksQuery(7)
const toggleDone = useToggleDone()

const firstName = computed(() => session.user?.fullName.trim().split(/\s+/).pop() ?? '')

/** Việc sắp tới nhóm theo ngày (theo múi giờ người dùng). */
const upcomingGroups = computed(() => {
  const groups = new Map<string, TaskSummary[]>()
  for (const task of upcoming.data.value ?? []) {
    if (!task.dueAt) continue
    const key = dayKey(task.dueAt, timeZone.value)
    groups.set(key, [...(groups.get(key) ?? []), task])
  }
  return [...groups].map(([day, tasks]) => ({
    day,
    heading: formatDayHeading(
      day,
      timeZone.value,
      { today: t('tasks.today'), tomorrow: t('tasks.tomorrow'), yesterday: t('tasks.yesterday') },
      locale.value,
    ),
    tasks,
  }))
})

function openTask(id: string) {
  void router.push({ name: 'tasks', params: { id } })
}
</script>

<template>
  <section class="max-w-4xl space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <div>
        <h1 class="text-2xl font-semibold">{{ t('dashboard.title') }}</h1>
        <p v-if="firstName" class="text-sm text-muted-foreground">
          {{ t('dashboard.greeting', { name: firstName }) }}
        </p>
      </div>
      <Button as-child>
        <RouterLink :to="{ name: 'tasks', query: { new: '1' } }">
          <Plus aria-hidden="true" />
          {{ t('tasks.add') }}
        </RouterLink>
      </Button>
    </div>

    <!-- Thẻ số liệu -->
    <Alert v-if="summary.isError.value" variant="destructive" role="alert">
      <AlertDescription class="flex items-center justify-between gap-3">
        {{ t('dashboard.loadError') }}
        <Button size="sm" variant="outline" @click="summary.refetch()">{{
          t('tasks.retry')
        }}</Button>
      </AlertDescription>
    </Alert>
    <div v-else class="grid grid-cols-2 gap-3 md:grid-cols-4">
      <template v-if="summary.data.value">
        <StatTile
          :label="t('dashboard.stats.todo')"
          :value="summary.data.value.counts.todo"
          :icon="CircleDashed"
          :to="{ name: 'tasks' }"
        />
        <StatTile
          :label="t('dashboard.stats.inProgress')"
          :value="summary.data.value.counts.inProgress"
          :icon="Loader"
          :to="{ name: 'tasks' }"
        />
        <StatTile
          :label="t('dashboard.stats.overdue')"
          :value="summary.data.value.counts.overdue"
          :icon="AlertTriangle"
          tone="critical"
          :to="{ name: 'tasks', query: { overdue: 'true' } }"
        />
        <StatTile
          :label="t('dashboard.stats.dueToday')"
          :value="summary.data.value.counts.dueToday"
          :icon="CalendarClock"
        />
      </template>
      <template v-else>
        <Skeleton v-for="n in 4" :key="n" class="h-24 rounded-xl" />
      </template>
    </div>

    <div class="grid gap-6 lg:grid-cols-5">
      <!-- Hôm nay -->
      <Card class="lg:col-span-3">
        <CardHeader>
          <CardTitle>{{ t('dashboard.today.title') }}</CardTitle>
        </CardHeader>
        <CardContent>
          <ul v-if="today.isPending.value" class="space-y-2">
            <li v-for="n in 3" :key="n"><Skeleton class="h-14 rounded-lg" /></li>
          </ul>
          <p v-else-if="today.isError.value" role="alert" class="text-sm text-destructive">
            {{ t('dashboard.loadError') }}
          </p>
          <p
            v-else-if="(today.data.value ?? []).length === 0"
            class="rounded-lg border border-dashed p-6 text-center text-sm text-muted-foreground"
            data-testid="today-empty"
          >
            {{ t('dashboard.today.empty') }}
          </p>
          <ul v-else class="space-y-2" data-testid="today-list">
            <TaskListItem
              v-for="task in today.data.value"
              :key="task.id"
              :task="task"
              :time-zone="timeZone"
              @open="openTask"
              @toggle="toggleDone"
            />
          </ul>
        </CardContent>
      </Card>

      <!-- Biểu đồ hoàn thành 7 ngày -->
      <Card class="lg:col-span-2">
        <CardHeader>
          <CardTitle>{{ t('dashboard.chart.title') }}</CardTitle>
        </CardHeader>
        <CardContent>
          <CompletionChart v-if="summary.data.value" :days="summary.data.value.completedByDay" />
          <Skeleton v-else class="h-48 rounded-lg" />
        </CardContent>
      </Card>
    </div>

    <!-- Sắp tới -->
    <Card>
      <CardHeader>
        <CardTitle>{{ t('dashboard.upcoming.title') }}</CardTitle>
      </CardHeader>
      <CardContent>
        <Skeleton v-if="upcoming.isPending.value" class="h-24 rounded-lg" />
        <p
          v-else-if="upcomingGroups.length === 0"
          class="text-sm text-muted-foreground"
          data-testid="upcoming-empty"
        >
          {{ t('dashboard.upcoming.empty') }}
        </p>
        <div v-else class="space-y-4" data-testid="upcoming">
          <section v-for="group in upcomingGroups" :key="group.day" class="space-y-2">
            <h3 class="text-sm font-medium text-muted-foreground">{{ group.heading }}</h3>
            <ul class="space-y-2">
              <TaskListItem
                v-for="task in group.tasks"
                :key="task.id"
                :task="task"
                :time-zone="timeZone"
                @open="openTask"
                @toggle="toggleDone"
              />
            </ul>
          </section>
        </div>
      </CardContent>
    </Card>
  </section>
</template>
