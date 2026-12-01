<script setup lang="ts">
import { computed } from 'vue'
import { listTimezones } from '@/lib/timezones'

const model = defineModel<string>({ required: true })
defineProps<{ id: string; invalid?: boolean }>()

const options = computed(() => listTimezones(model.value))
</script>

<template>
  <select
    :id="id"
    v-model="model"
    :aria-invalid="invalid || undefined"
    class="h-8 w-full rounded-lg border border-input bg-transparent px-2 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-invalid:border-destructive md:text-sm dark:bg-input/30"
  >
    <option v-for="zone in options" :key="zone" :value="zone">{{ zone }}</option>
  </select>
</template>
