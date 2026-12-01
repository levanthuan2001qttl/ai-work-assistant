<script setup lang="ts">
import { computed, type Component } from 'vue'
import { RouterLink, type RouteLocationRaw } from 'vue-router'

/**
 * Ô số liệu: nhãn + giá trị. `tone="critical"` (ví dụ Quá hạn) luôn đi kèm biểu tượng và nhãn,
 * không để màu đỏ tự mang ý nghĩa.
 */
const props = defineProps<{
  label: string
  value: number
  icon: Component
  tone?: 'default' | 'critical'
  to?: RouteLocationRaw
}>()

// computed: giá trị phải cập nhật khi số liệu được tải lại (ví dụ sau khi tick hoàn thành)
const formatted = computed(() => new Intl.NumberFormat().format(props.value))
</script>

<template>
  <component
    :is="to ? RouterLink : 'div'"
    :to="to"
    class="flex flex-col gap-2 rounded-xl border bg-card p-4 text-card-foreground"
    :class="{
      'transition-colors hover:bg-muted/50 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none':
        to,
      'border-destructive/40': tone === 'critical' && value > 0,
    }"
    data-testid="stat-tile"
  >
    <span class="flex items-center gap-1.5 text-sm text-muted-foreground">
      <component
        :is="icon"
        class="size-4"
        :class="{ 'text-destructive': tone === 'critical' && value > 0 }"
        aria-hidden="true"
      />
      {{ label }}
    </span>
    <span
      class="text-3xl font-semibold"
      :class="{ 'text-destructive': tone === 'critical' && value > 0 }"
      data-testid="stat-value"
    >
      {{ formatted }}
    </span>
  </component>
</template>
