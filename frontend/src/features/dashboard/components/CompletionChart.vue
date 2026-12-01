<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { DailyCompletion } from '@/api/types'
import { weekdayShort } from '@/lib/datetime'

/**
 * Biểu đồ cột một chuỗi: số việc hoàn thành mỗi ngày (7 ngày, ngày cuối là hôm nay).
 * Theo hướng dẫn trực quan hóa: cột ≤ 24px, bo 4px ở đầu cột, gốc vuông; lưới mảnh, nhạt;
 * chỉ ghi số trên cột hôm nay; chú thích khi rê chuột/chọn bằng bàn phím; có dạng bảng.
 */
const props = defineProps<{ days: DailyCompletion[] }>()
const { t, locale } = useI18n()

/** Giá trị trục tròn và chia đôi được: 0, max/2, max (tối thiểu 4). */
const axisMax = computed(() => {
  const max = Math.max(0, ...props.days.map((d) => d.count))
  if (max <= 4) return 4
  if (max <= 20) return Math.ceil(max / 2) * 2
  return Math.ceil(max / 10) * 10
})
const ticks = computed(() => [0, axisMax.value / 2, axisMax.value])
const total = computed(() => props.days.reduce((sum, d) => sum + d.count, 0))
const lastIndex = computed(() => props.days.length - 1)

function label(day: DailyCompletion, index: number) {
  return index === lastIndex.value
    ? t('dashboard.chart.today')
    : weekdayShort(day.date, locale.value)
}
/** Chú thích nằm ngay trên đầu cột; cột sát mép thì canh vào trong để không tràn khỏi thẻ. */
function tooltipAlign(index: number) {
  if (index <= 1) return 'left-0'
  if (index >= lastIndex.value - 1) return 'right-0'
  return 'left-1/2 -translate-x-1/2'
}
function fullLabel(day: DailyCompletion, index: number) {
  const date = `${day.date.slice(8, 10)}/${day.date.slice(5, 7)}`
  return `${label(day, index)} ${date}: ${t('dashboard.chart.completedCount', { count: day.count })}`
}
</script>

<template>
  <figure class="completion-chart space-y-3">
    <!-- Vùng vẽ: trục số bên trái, cột bên phải -->
    <div class="flex h-40 gap-2" aria-hidden="false">
      <div class="relative w-6 shrink-0 text-right text-xs text-muted-foreground tabular-nums">
        <span
          v-for="tick in ticks"
          :key="tick"
          class="absolute right-0 -translate-y-1/2"
          :style="{ bottom: `calc(${(tick / axisMax) * 100}% - 0.5rem)` }"
        >
          {{ tick }}
        </span>
      </div>
      <div class="relative flex-1">
        <!-- Lưới: đường mảnh 1px, liền nét -->
        <div
          v-for="tick in ticks"
          :key="tick"
          class="absolute inset-x-0 h-px"
          :class="tick === 0 ? 'chart-baseline' : 'chart-grid'"
          :style="{ bottom: `${(tick / axisMax) * 100}%` }"
        />
        <ul class="absolute inset-0 flex items-end justify-around">
          <li
            v-for="(day, index) in days"
            :key="day.date"
            class="group relative flex h-full flex-1 items-end justify-center outline-none"
            tabindex="0"
            :aria-label="fullLabel(day, index)"
            data-testid="chart-bar"
          >
            <!-- Số trên đầu cột: chỉ ghi cho hôm nay -->
            <span
              v-if="index === lastIndex && day.count > 0"
              class="absolute text-xs font-medium text-foreground"
              :style="{ bottom: `calc(${(day.count / axisMax) * 100}% + 2px)` }"
            >
              {{ day.count }}
            </span>
            <span
              class="chart-bar block w-full max-w-6 rounded-t-[4px]"
              :style="{ height: `${(day.count / axisMax) * 100}%` }"
            />
            <!-- Chú thích khi rê chuột hoặc chọn bằng bàn phím -->
            <span
              role="tooltip"
              class="pointer-events-none absolute z-10 rounded-md border bg-popover px-2 py-1 text-xs whitespace-nowrap text-popover-foreground opacity-0 shadow-sm transition-opacity group-hover:opacity-100 group-focus-visible:opacity-100"
              :class="tooltipAlign(index)"
              :style="{ bottom: `calc(${(day.count / axisMax) * 100}% + 1.5rem)` }"
            >
              {{ fullLabel(day, index) }}
            </span>
          </li>
        </ul>
      </div>
    </div>
    <!-- Nhãn ngày -->
    <div class="flex gap-2">
      <div class="w-6 shrink-0" />
      <div class="flex flex-1 justify-around text-xs text-muted-foreground">
        <span
          v-for="(day, index) in days"
          :key="day.date"
          class="flex-1 text-center"
          :class="{ 'font-medium text-foreground': index === lastIndex }"
        >
          {{ label(day, index) }}
        </span>
      </div>
    </div>

    <figcaption class="text-sm text-muted-foreground">
      {{
        total === 0 ? t('dashboard.chart.empty') : t('dashboard.chart.summary', { count: total })
      }}
    </figcaption>

    <!-- Dạng bảng cho người dùng trình đọc màn hình hoặc muốn xem số chính xác -->
    <details class="text-sm">
      <summary class="cursor-pointer text-muted-foreground">
        {{ t('dashboard.chart.showTable') }}
      </summary>
      <table class="mt-2 w-full text-left tabular-nums">
        <thead>
          <tr class="text-muted-foreground">
            <th class="py-1 font-normal">{{ t('dashboard.chart.day') }}</th>
            <th class="py-1 text-right font-normal">{{ t('dashboard.chart.completed') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(day, index) in days" :key="day.date" class="border-t">
            <td class="py-1">
              {{ label(day, index) }} {{ day.date.slice(8, 10) }}/{{ day.date.slice(5, 7) }}
            </td>
            <td class="py-1 text-right">{{ day.count }}</td>
          </tr>
        </tbody>
      </table>
    </details>
  </figure>
</template>

<style scoped>
/* Màu biểu đồ: một chuỗi số liệu, đã kiểm tra tương phản trên nền sáng và nền tối */
.completion-chart {
  --chart-series: #257de0;
  --chart-grid: #e7e7e7;
  --chart-baseline: #c2c2c2;
}
:global(.dark) .completion-chart {
  --chart-series: #338ced;
  --chart-grid: #303030;
  --chart-baseline: #474747;
}
.chart-bar {
  background: var(--chart-series);
}
.chart-grid {
  background: var(--chart-grid);
}
.chart-baseline {
  background: var(--chart-baseline);
}
</style>
