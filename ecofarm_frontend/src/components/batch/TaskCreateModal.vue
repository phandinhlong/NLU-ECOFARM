<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import EfDatePicker from '@/components/common/EfDatePicker.vue'
import EfSelect from '@/components/common/EfSelect.vue'
import { dateInputToEpochMs } from '@/api/types/batch'
import { TASK_TYPE_LABELS, type CreateTaskInput, type TaskType } from '@/api/types/task'

const props = defineProps<{
  modelValue: boolean
  workers: { id: number; fullName: string }[]
  isPending?: boolean
  error?: Error | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'confirm', payload: CreateTaskInput): void
}>()

const workerId = ref<number | null>(null)
const taskType = ref<TaskType | ''>('')
const dueDate = ref('')
const description = ref('')

const typeOptions = Object.entries(TASK_TYPE_LABELS) as [TaskType, string][]
const workerOptionItems = computed(() =>
  props.workers.map((w) => ({ value: w.id, label: w.fullName })),
)
const typeOptionItems = computed(() => typeOptions.map(([value, label]) => ({ value, label })))
const canConfirm = computed(() => workerId.value !== null && taskType.value !== '')

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      workerId.value = null
      taskType.value = ''
      dueDate.value = ''
      description.value = ''
    }
  },
)

const onConfirm = () => {
  if (workerId.value === null || taskType.value === '') return
  emit('confirm', {
    workerId: workerId.value,
    taskType: taskType.value,
    dueDate: dateInputToEpochMs(dueDate.value),
    description: description.value.trim() || undefined,
  })
}
</script>

<template>
  <BModal
    :model-value="modelValue"
    title="Giao việc"
    ok-title="Giao việc"
    cancel-title="Hủy"
    :ok-loading="isPending"
    :ok-disabled="!canConfirm"
    @ok.prevent="onConfirm"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ef-stack">
      <div>
        <span class="ef-label d-block">Công nhân</span>
        <EfSelect
          id="task-worker"
          v-model="workerId"
          label="công nhân"
          placeholder="Chọn công nhân"
          :options="workerOptionItems"
        />
      </div>
      <div>
        <span class="ef-label d-block">Loại công việc</span>
        <EfSelect
          id="task-type"
          v-model="taskType"
          label="loại công việc"
          placeholder="Chọn loại công việc"
          :options="typeOptionItems"
        />
      </div>
      <div>
        <span class="ef-label d-block">Hạn hoàn thành (tuỳ chọn)</span>
        <EfDatePicker id="task-due-date" v-model="dueDate" label="hạn hoàn thành" />
      </div>
      <div>
        <label for="task-note" class="ef-label">Mô tả / Ghi chú</label>
        <textarea id="task-note" v-model="description" class="form-control" rows="2" />
      </div>
      <div v-if="error" class="alert alert-danger mb-0">{{ error.message }}</div>
    </div>
  </BModal>
</template>
