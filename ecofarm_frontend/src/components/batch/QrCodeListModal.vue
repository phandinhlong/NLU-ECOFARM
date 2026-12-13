<script setup lang="ts">
import { computed, toRef } from 'vue'
import { useQrCodesQuery } from '@/composables/useBatchActivation'

const props = defineProps<{
  modelValue: boolean
  batchId: number
  batchCode?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const batchIdRef = toRef(props, 'batchId')
const { data, isLoading, isError, error } = useQrCodesQuery(
  batchIdRef,
  () => props.modelValue && props.batchId > 0,
)

const rows = computed(() => data.value ?? [])
const errorMessage = computed(() => (error.value as Error | null)?.message ?? 'Đã xảy ra lỗi.')
</script>

<template>
  <BModal
    :model-value="modelValue"
    size="lg"
    title="Danh sách tem QR của lô"
    ok-only
    ok-title="Đóng"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <p class="ef-help">
      Tất cả tem của lô <strong>{{ batchCode || `#${batchId}` }}</strong>, mỗi tem tương ứng một
      đơn vị đóng gói.
    </p>

    <BAlert v-if="isError" variant="danger">{{ errorMessage }}</BAlert>
    <div v-else-if="isLoading" class="ef-stack">
      <div v-for="n in 4" :key="n" class="ef-skeleton" style="height: 32px" />
    </div>
    <div v-else-if="rows.length === 0" class="ef-empty">
      <span class="ef-empty__icon">
        <FontAwesomeIcon icon="qrcode" aria-hidden="true" />
      </span>
      <p class="ef-empty__title">Chưa có tem QR</p>
      <p class="ef-empty__text">Tem được sinh sau khi lô kích hoạt và có Merkle snapshot.</p>
    </div>
    <div v-else class="ef-table-wrap">
      <table class="table table-sm">
        <thead>
          <tr>
            <th scope="col">#</th>
            <th scope="col">Mã tem</th>
            <th scope="col">Trạng thái</th>
            <th scope="col">Đường dẫn truy xuất</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="label in rows" :key="label.code">
            <td>{{ label.serial }}</td>
            <td class="ef-mono">{{ label.code }}</td>
            <td>
              <SoftBadge
                :variant="label.signed ? 'success' : 'warning'"
                :label="label.signed ? 'Đã ký' : 'Chưa ký'"
              />
            </td>
            <td class="text-truncate" style="max-width: 16rem">
              <a :href="label.traceUrl" target="_blank" rel="noopener">{{ label.traceUrl }}</a>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </BModal>
</template>
