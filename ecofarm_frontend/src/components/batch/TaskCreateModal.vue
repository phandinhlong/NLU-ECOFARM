<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import EfSelect from '@/components/common/EfSelect.vue'
import { TASK_TYPE_LABELS, type TaskType } from '@/api/types/task'

const props = defineProps<{
  modelValue: boolean
  workers: { id: number; fullName: string }[]
  isPending?: boolean
  error?: Error | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'confirm', payload: { workerId: number; taskType: TaskType; note?: string }): void
}>()

const workerId = ref<number | null>(null)
const taskType = ref<TaskType | ''>('')
const note = ref('')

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
      note.value = ''
    }
  },
)

const onConfirm = () => {
  if (workerId.value === null || taskType.value === '') return
  emit('confirm', {
    workerId: workerId.value,
    taskType: taskType.value,
    note: note.value.trim() || undefined,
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
        <label for="task-note" class="ef-label">Ghi chú</label>
        <textarea id="task-note" v-model="note" class="form-control" rows="2" />
      </div>
      <div v-if="error" class="alert alert-danger mb-0">{{ error.message }}</div>
    </div>
  </BModal>
</template>
