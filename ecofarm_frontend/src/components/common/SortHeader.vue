<script setup lang="ts">
import { computed } from 'vue'
import type { SortDir } from '@/composables/useSortable'

const props = defineProps<{
  /** Khoá sắp xếp của cột này */
  field: string
  sortKey: string | null
  sortDir: SortDir
  /** Căn phải cho cột số liệu/ngày tháng */
  numeric?: boolean
}>()

const emit = defineEmits<{ (event: 'toggle', field: string): void }>()

const active = computed(() => props.sortKey === props.field)
const ariaSort = computed(() => {
  if (!active.value || !props.sortDir) return 'none'
  return props.sortDir === 'asc' ? 'ascending' : 'descending'
})
const icon = computed(() => {
  if (!active.value || !props.sortDir) return 'sort'
  return props.sortDir === 'asc' ? 'sort-up' : 'sort-down'
})
</script>

<template>
  <th scope="col" :aria-sort="ariaSort" :class="{ 'is-sorted': active }">
    <button
      type="button"
      class="ef-sort"
      :class="{ 'is-numeric': numeric }"
      @click="emit('toggle', field)"
    >
      <slot />
      <FontAwesomeIcon :icon="icon" aria-hidden="true" />
    </button>
  </th>
</template>
