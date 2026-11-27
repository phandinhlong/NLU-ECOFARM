<script setup lang="ts">
import { computed, toRef } from 'vue'
import { useQrExportHistoryQuery } from '@/composables/useBatchActivation'

const props = defineProps<{
  modelValue: boolean
  batchId: number
  batchCode?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const batchIdRef = toRef(props, 'batchId')
const { data, isLoading, isError, error } = useQrExportHistoryQuery(
  batchIdRef,
  () => props.modelValue && props.batchId > 0,
)

const rows = computed(() => data.value ?? [])
const errorMessage = computed(() => (error.value as Error | null)?.message ?? 'Đã xảy ra lỗi.')

const formatTime = (timestamp: number) => new Date(timestamp).toLocaleString('vi-VN')
</script>

<template>
  <BModal
    :model-value="modelValue"
    size="lg"
    title="Lịch sử sinh và in tem QR"
    ok-only
    ok-title="Đóng"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <p class="ef-help">
      Các lần sinh/in/in lại tem của lô <strong>{{ batchCode || `#${batchId}` }}</strong> do backend
      ghi nhận.
    </p>

    <BAlert v-if="isError" variant="danger">{{ errorMessage }}</BAlert>
    <div v-else-if="isLoading" class="ef-stack">
      <div v-for="n in 4" :key="n" class="ef-skeleton" style="height: 32px" />
    </div>
    <div v-else-if="rows.length === 0" class="ef-empty">
      <span class="ef-empty__icon">
        <FontAwesomeIcon icon="clock-rotate-left" aria-hidden="true" />
      </span>
      <p class="ef-empty__title">Chưa có lịch sử in tem</p>
      <p class="ef-empty__text">Lịch sử sẽ xuất hiện sau lần xuất tem đầu tiên.</p>
    </div>
    <div v-else class="ef-table-wrap">
      <table class="table table-sm">
        <thead>
          <tr>
            <th scope="col">Thời gian</th>
            <th scope="col">Hành động</th>
            <th scope="col">Người thực hiện</th>
            <th scope="col">Chi tiết</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in rows" :key="item.id">
            <td class="ef-nowrap">{{ formatTime(item.createdAt) }}</td>
            <td class="ef-mono">{{ item.action }}</td>
            <td>{{ item.actorName || 'Hệ thống' }}</td>
            <td>{{ item.detail || '—' }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </BModal>
</template>
