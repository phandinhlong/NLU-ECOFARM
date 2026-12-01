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
  /** Ghi chú ngắn hiện khi rê chuột vào icon (i) — thay cho dòng phụ dưới tiêu đề bảng */
  hint?: string
}>()

const emit = defineEmits<{ (event: 'toggle', field: string): void }>()

const active = computed(() => props.sortKey === props.field)
const ariaSort = computed(() => {
  if (!active.value || !props.sortDir) return 'none'
  return props.sortDir === 'asc' ? 'ascending' : 'descending'
})
const icon = computed(() => (props.sortDir === 'asc' ? 'sort-up' : 'sort-down'))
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
      <!-- Chỉ hiện mũi tên khi cột đang được sắp xếp. Trước đây mọi cột đều có
           cặp mũi tên ▲▼ mờ, nhìn rối và làm tiêu đề bảng nặng hơn dữ liệu. -->
      <FontAwesomeIcon v-if="active" :icon="icon" class="ef-sort__arrow" aria-hidden="true" />
    </button>
    <span v-if="hint" class="ef-sort__hint" :title="hint" :aria-label="hint" tabindex="0">
      <FontAwesomeIcon icon="circle-info" aria-hidden="true" />
    </span>
  </th>
</template>
