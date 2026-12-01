<script setup lang="ts">
import { computed } from 'vue'
import EfPagination from './EfPagination.vue'

const props = withDefaults(
  defineProps<{
    page: number
    size: number
    total: number
    unit?: string
    sizes?: number[]
    hasMore?: boolean
    loading?: boolean
  }>(),
  { unit: 'bản ghi', sizes: () => [10, 20, 50], hasMore: false, loading: false },
)

const emit = defineEmits<{
  (e: 'update:page', value: number): void
  (e: 'update:size', value: number): void
  (e: 'load-more'): void
}>()
</script>

<template>
  <EfPagination
    :page="page"
    :size="size"
    :total="total"
    :unit="unit"
    :sizes="sizes"
    :hasMore="hasMore"
    :loading="loading"
    :showSizeSelector="true"
    :showQuickJumper="false"
    @update:page="emit('update:page', $event)"
    @update:size="emit('update:size', $event)"
    @load-more="emit('load-more')"
  />
</template>