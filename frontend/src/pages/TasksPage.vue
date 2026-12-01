<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { onKeyStroke, refDebounced } from '@vueuse/core'
import { toast } from 'vue-sonner'
import { Plus } from '@lucide/vue'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { useSessionStore } from '@/stores/session'
import { detectTimezone } from '@/lib/timezones'
import type { TaskStatus, TaskSummary } from '@/api/types'
import TaskFiltersBar from '@/features/tasks/components/TaskFiltersBar.vue'
import TaskListItem from '@/features/tasks/components/TaskListItem.vue'
import TaskFormSheet from '@/features/tasks/components/TaskFormSheet.vue'
import { useChangeTaskStatusMutation, useTasksQuery } from '@/features/tasks/queries'
import {
  DEFAULT_FILTERS,
  filtersFromQuery,
  filtersToQuery,
  isDefaultFilters,
  pageFromQuery,
  toApiFilters,
  type TaskFilterState,
} from '@/features/tasks/filters'

const PAGE_SIZE = 20

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const timeZone = computed(() => session.user?.timezone ?? detectTimezone())

// ---- Bộ lọc (đồng bộ với URL) ----
const filters = ref<TaskFilterState>(filtersFromQuery(route.query))
const page = ref(pageFromQuery(route.query))
// Ô tìm kiếm: chờ người dùng ngừng gõ 300ms mới gọi API
const debouncedQ = refDebounced(
  computed(() => filters.value.q),
  300,
)

const apiFilters = computed(() =>
  toApiFilters({ ...filters.value, q: debouncedQ.value }, page.value, PAGE_SIZE),
)

watch(
  () => [
    filters.value.view,
    filters.value.priority,
    filters.value.overdue,
    debouncedQ.value,
    filters.value.sort,
  ],
  () => {
    page.value = 0
  },
)
watch([() => ({ ...filters.value, q: debouncedQ.value }), page], ([state, currentPage]) => {
  void router.replace({ query: filtersToQuery(state, currentPage), params: route.params })
})

function clearFilters() {
  filters.value = { ...DEFAULT_FILTERS }
}

const { data, isPending, isError, isFetching, refetch } = useTasksQuery(apiFilters)
const items = computed(() => data.value?.items ?? [])
const totalPages = computed(() => data.value?.totalPages ?? 0)

// ---- Bảng thêm/sửa: /tasks/:id mở task tương ứng (dùng cho link từ Telegram) ----
const editingId = computed(() => {
  const id = route.params.id
  return typeof id === 'string' && id ? id : null
})
const creating = ref(false)
const sheetOpen = computed({
  get: () => creating.value || editingId.value !== null,
  set: (open: boolean) => {
    if (!open) closeSheet()
  },
})

function openCreate() {
  creating.value = true
}
function openTask(id: string) {
  creating.value = false
  void router.push({ name: 'tasks', params: { id }, query: route.query })
}
function closeSheet() {
  creating.value = false
  if (editingId.value) {
    void router.push({ name: 'tasks', params: {}, query: route.query })
  }
}

// Phím tắt N: thêm công việc (bỏ qua khi đang gõ trong ô nhập)
onKeyStroke(['n', 'N'], (event) => {
  const target = event.target as HTMLElement | null
  if (
    sheetOpen.value ||
    event.ctrlKey ||
    event.metaKey ||
    event.altKey ||
    target?.closest('input, textarea, select, [contenteditable="true"]')
  ) {
    return
  }
  event.preventDefault()
  openCreate()
})

// ---- Tick hoàn thành nhanh, có hoàn tác ----
const { mutate: changeStatus } = useChangeTaskStatusMutation()

function toggleDone(task: TaskSummary) {
  const previous: TaskStatus = task.status
  const next: TaskStatus = previous === 'DONE' ? 'TODO' : 'DONE'
  changeStatus(
    { id: task.id, status: next },
    {
      onSuccess: () => {
        const message =
          next === 'DONE'
            ? t('tasks.toast.completed', { title: task.title })
            : t('tasks.toast.reopened', { title: task.title })
        toast.success(message, {
          action: {
            label: t('common.undo'),
            onClick: () => changeStatus({ id: task.id, status: previous }),
          },
        })
      },
      onError: () => {
        toast.error(t('errors.unexpected'))
      },
    },
  )
}
</script>

<template>
  <section class="max-w-3xl space-y-5">
    <div class="flex items-center justify-between gap-3">
      <h1 class="text-2xl font-semibold">{{ t('tasks.title') }}</h1>
      <Button :title="t('tasks.addShortcut')" @click="openCreate">
        <Plus aria-hidden="true" />
        {{ t('tasks.add') }}
      </Button>
    </div>

    <TaskFiltersBar v-model="filters" />

    <!-- Đang tải lần đầu -->
    <ul v-if="isPending" class="space-y-2" :aria-label="t('common.loading')">
      <li v-for="n in 4" :key="n"><Skeleton class="h-14 w-full rounded-lg" /></li>
    </ul>

    <!-- Lỗi tải -->
    <Alert v-else-if="isError" variant="destructive" role="alert">
      <AlertDescription class="flex items-center justify-between gap-3">
        {{ t('tasks.loadError') }}
        <Button size="sm" variant="outline" @click="refetch()">{{ t('tasks.retry') }}</Button>
      </AlertDescription>
    </Alert>

    <!-- Trống -->
    <div
      v-else-if="items.length === 0"
      class="rounded-xl border border-dashed p-10 text-center"
      data-testid="tasks-empty"
    >
      <template v-if="isDefaultFilters({ ...filters, q: debouncedQ })">
        <p class="font-medium">{{ t('tasks.empty.title') }}</p>
        <p class="mb-4 text-sm text-muted-foreground">{{ t('tasks.empty.description') }}</p>
        <Button @click="openCreate">
          <Plus aria-hidden="true" />
          {{ t('tasks.add') }}
        </Button>
      </template>
      <template v-else>
        <p class="font-medium">{{ t('tasks.empty.filteredTitle') }}</p>
        <p class="mb-4 text-sm text-muted-foreground">
          {{ t('tasks.empty.filteredDescription') }}
        </p>
        <Button variant="outline" @click="clearFilters">{{ t('tasks.filters.clear') }}</Button>
      </template>
    </div>

    <!-- Danh sách -->
    <template v-else>
      <ul class="space-y-2" :class="{ 'opacity-70': isFetching }" data-testid="task-list">
        <TaskListItem
          v-for="task in items"
          :key="task.id"
          :task="task"
          :time-zone="timeZone"
          @open="openTask"
          @toggle="toggleDone"
        />
      </ul>

      <nav
        v-if="totalPages > 1"
        class="flex items-center justify-between gap-2"
        :aria-label="t('tasks.pagination.label')"
      >
        <Button variant="outline" size="sm" :disabled="page === 0" @click="page--">
          {{ t('tasks.pagination.previous') }}
        </Button>
        <span class="text-sm text-muted-foreground">
          {{ t('tasks.pagination.page', { page: page + 1, total: totalPages }) }}
        </span>
        <Button variant="outline" size="sm" :disabled="page + 1 >= totalPages" @click="page++">
          {{ t('tasks.pagination.next') }}
        </Button>
      </nav>
    </template>

    <TaskFormSheet v-model:open="sheetOpen" :task-id="editingId" :time-zone="timeZone" />
  </section>
</template>
