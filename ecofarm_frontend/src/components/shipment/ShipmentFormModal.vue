<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import EfSelect from '@/components/common/EfSelect.vue'
import type { Batch } from '@/api/types/batch'
import type {
  Shipment,
  ShipmentCreateInput,
  ShipmentUpdateInput,
} from '@/api/types/shipment'

interface FormState {
  batchId: number | ''
  destination: string
  vehiclePlate: string
  note: string
  version: number
}

const props = defineProps<{
  modelValue: boolean
  shipment?: Shipment | null
  batchOptions?: Batch[]
  isPending?: boolean
  error?: Error | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (
    e: 'save',
    payload: { id?: number; input: ShipmentCreateInput | ShipmentUpdateInput },
  ): void
}>()

const form = reactive<FormState>({
  batchId: '',
  destination: '',
  vehiclePlate: '',
  note: '',
  version: 0,
})

const batchOptionItems = computed(() =>
  (props.batchOptions ?? []).map((batch) => ({
    value: batch.id,
    label: batch.batchCode,
    meta: batch.greenhouseName,
  })),
)
const validationError = ref('')

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    form.batchId = props.shipment?.batchId ?? ''
    form.destination = props.shipment?.destination ?? ''
    form.vehiclePlate = props.shipment?.vehiclePlate ?? ''
    form.note = props.shipment?.note ?? ''
    form.version = props.shipment?.version ?? 0
    validationError.value = ''
  },
)

const submit = () => {
  validationError.value = ''
  if (!props.shipment && !form.batchId) {
    validationError.value = 'Vui lòng chọn lô dưa.'
    return
  }
  if (!form.destination.trim()) {
    validationError.value = 'Vui lòng nhập điểm đến.'
    return
  }
  if (!form.vehiclePlate.trim()) {
    validationError.value = 'Vui lòng nhập biển số xe.'
    return
  }

  const note = form.note.trim() || undefined

  if (props.shipment) {
    const input: ShipmentUpdateInput = {
      destination: form.destination.trim(),
      vehiclePlate: form.vehiclePlate.trim(),
      note,
      version: form.version,
    }
    emit('save', { id: props.shipment.id, input })
    return
  }

  const input: ShipmentCreateInput = {
    batchId: Number(form.batchId),
    destination: form.destination.trim(),
    vehiclePlate: form.vehiclePlate.trim(),
    note,
  }
  emit('save', { input })
}
</script>

<template>
  <BModal
    :model-value="modelValue"
    :title="shipment ? 'Sửa phiếu xuất kho' : 'Tạo phiếu xuất kho'"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <BAlert v-if="error" variant="danger">{{ error.message }}</BAlert>
    <BAlert v-else-if="validationError" variant="warning">{{ validationError }}</BAlert>

    <form class="d-flex flex-column gap-3" novalidate @submit.prevent="submit">
      <div v-if="!shipment">
        <span class="form-label d-block" id="shipment-batch-label">Lô dưa</span>
        <!-- Danh sách lô có thể dài: dùng ô chọn Teleport để danh sách không bị
             vẽ tràn ra ngoài dialog trên khung hình nhỏ. -->
        <EfSelect
          id="shipment-batch"
          v-model="form.batchId"
          label="lô dưa"
          placeholder="Chọn lô đã kích hoạt"
          :options="batchOptionItems"
        />
      </div>
      <div v-else>
        <label class="form-label" for="shipment-batch-readonly">Lô dưa</label>
        <BFormInput id="shipment-batch-readonly" :model-value="shipment.batchCode" readonly />
      </div>

      <div>
        <label class="form-label" for="shipment-destination">Điểm đến</label>
        <BFormInput
          id="shipment-destination"
          v-model="form.destination"
          maxlength="255"
          placeholder="VD: Kho phân phối Miền Nam"
          required
        />
      </div>

      <div>
        <label class="form-label" for="shipment-plate">Biển số xe</label>
        <BFormInput
          id="shipment-plate"
          v-model="form.vehiclePlate"
          maxlength="20"
          placeholder="VD: 51B-12345"
          required
        />
      </div>

      <div>
        <label class="form-label" for="shipment-note">Ghi chú</label>
        <BFormTextarea id="shipment-note" v-model="form.note" maxlength="1000" rows="3" />
      </div>
    </form>

    <template #footer>
      <BButton variant="outline-secondary" :disabled="isPending" @click="emit('update:modelValue', false)">
        Hủy
      </BButton>
      <BButton variant="primary" :disabled="isPending" @click="submit">
        {{ isPending ? 'Đang lưu...' : 'Lưu phiếu' }}
      </BButton>
    </template>
  </BModal>
</template>
