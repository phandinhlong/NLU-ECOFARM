<script setup lang="ts">
import { computed, ref } from 'vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import TaskCreateModal from '@/components/batch/TaskCreateModal.vue'
import TaskCompleteModal from '@/components/batch/TaskCompleteModal.vue'
import {
  useCancelTaskMutation,
  useCompleteTaskMutation,
  useCreateTaskMutation,
  useTasksQuery,
} from '@/composables/useTasks'
import {
  TASK_STATUS_LABELS,
  TASK_STATUS_TONES,
  TASK_TYPE_LABELS,
  type BatchTask,
  type CompleteTaskInput,
  type CreateTaskInput,
} from '@/api/types/task'

const props = defineProps<{
  batchId: number
  isEngineer: boolean
  isFarmer: boolean
  locked: boolean
  workers: { id: number; fullName: string }[]
}>()

const batchIdRef = computed(() => props.batchId)
const { data, isLoading, isError, error } = useTasksQuery(batchIdRef)
const createMutation = useCreateTaskMutation(batchIdRef)
const completeMutation = useCompleteTaskMutation(batchIdRef)
const cancelMutation = useCancelTaskMutation(batchIdRef)

const tasks = computed(() => data.value?.content ?? [])

const createPending = computed(() => createMutation.isPending.value)
const createError = computed(() => createMutation.error.value)
const completePending = computed(() => completeMutation.isPending.value)
const completeError = computed(() => completeMutation.error.value)
const cancelPending = computed(() => cancelMutation.isPending.value)
const cancelError = computed(() => cancelMutation.error.value)

const showCreate = ref(false)
const showComplete = ref(false)
const activeTask = ref<BatchTask | null>(null)

const typeLabel = (type: string) => TASK_TYPE_LABELS[type] ?? type
const formatTime = (value: number | null) => (value ? new Date(value).toLocaleString('vi-VN') : '—')

const openCreate = () => {
  showCreate.value = true
}

const onCreate = (payload: CreateTaskInput) => {
  createMutation.mutate(payload, { onSuccess: () => (showCreate.value = false) })
}

const openComplete = (task: BatchTask) => {
  activeTask.value = task
  showComplete.value = true
}

const onComplete = (input: CompleteTaskInput) => {
  if (!activeTask.value) return
  completeMutation.mutate(
    { taskId: activeTask.value.id, input },
    { onSuccess: () => (showComplete.value = false) },
  )
}

const cancelTarget = ref<BatchTask | null>(null)
const cancelReason = ref('')
const cancelOpen = computed({
  get: () => cancelTarget.value !== null,
  set: (open) => {
    if (!open) cancelTarget.value = null
  },
})

const openCancel = (task: BatchTask) => {
  cancelReason.value = ''
  cancelTarget.value = task
}

const confirmCancel = () => {
  const reason = cancelReason.value.trim()
  if (!cancelTarget.value || !reason) return
  cancelMutation.mutate(
    { taskId: cancelTarget.value.id, reason },
    { onSuccess: () => (cancelTarget.value = null) },
  )
}

defineExpose({ openCreate })
</script>

<template>
  <div>
    <div v-if="isLoading" class="d-flex flex-column gap-2">
      <div v-for="n in 2" :key="n" class="ef-skeleton" style="height: 52px" />
    </div>

    <BAlert v-else-if="isError" variant="danger" class="small mb-0">
      Không tải được công việc: {{ error?.message }}
    </BAlert>

    <p v-else-if="tasks.length === 0" class="small text-body-secondary mb-0">
      Chưa có công việc nào
    </p>

    <ul v-else class="ef-tasks">
      <li v-for="task in tasks" :key="task.id" class="ef-tasks__item">
        <div class="ef-tasks__main">
          <div class="d-flex flex-wrap align-items-center gap-2">
            <span class="ef-tasks__title">{{ typeLabel(task.taskType) }}</span>
            <SoftBadge :label="TASK_STATUS_LABELS[task.status]" :variant="TASK_STATUS_TONES[task.status]" />
          </div>
          <span class="ef-tasks__meta">
            {{ task.workerName ?? 'Chưa phân công' }} · Giao lúc {{ formatTime(task.assignedAt) }}
            <template v-if="task.dueDate"> · Hạn {{ formatTime(task.dueDate) }}</template>
          </span>
          <span v-if="task.description" class="ef-tasks__meta">{{ task.description }}</span>
        </div>
        <div v-if="task.status === 'ASSIGNED' || (task.status === 'COMPLETED' && task.completionEventId && isEngineer && !locked)" class="d-flex gap-2">
          <BButton v-if="task.status === 'ASSIGNED' && isFarmer" size="sm" variant="primary" @click="openComplete(task)">
            Hoàn thành
          </BButton>
          <BButton
            v-if="task.status === 'ASSIGNED' && isEngineer && !locked"
            size="sm"
            variant="outline-secondary"
            :disabled="cancelPending"
            @click="openCancel(task)"
          >
            Hủy
          </BButton>
        </div>
      </li>
    </ul>

    <BAlert v-if="createError" variant="danger" class="small mt-3 mb-0">
      Giao việc thất bại: {{ createError?.message }}
    </BAlert>
    <BAlert v-if="completeError" variant="danger" class="small mt-3 mb-0">
      Hoàn thành thất bại: {{ completeError?.message }}
    </BAlert>
    <BAlert v-if="cancelError" variant="danger" class="small mt-3 mb-0">
      Hủy thất bại: {{ cancelError?.message }}
    </BAlert>

    <TaskCreateModal
      v-model="showCreate"
      :workers="workers"
      :is-pending="createPending"
      :error="createError"
      @confirm="onCreate"
    />
    <TaskCompleteModal
      v-model="showComplete"
      :task="activeTask"
      :is-pending="completePending"
      :error="completeError"
      @confirm="onComplete"
    />

    <BModal
      v-model="cancelOpen"
      title="Hủy công việc"
      ok-title="Xác nhận hủy"
      cancel-title="Đóng"
      ok-variant="danger"
      :ok-loading="cancelPending"
      :ok-disabled="!cancelReason.trim()"
      centered
      @ok.prevent="confirmCancel"
    >
      <p class="small mb-2">
        Công việc: <strong>{{ cancelTarget ? typeLabel(cancelTarget.taskType) : '' }}</strong>
      </p>
      <label for="cancel-reason" class="ef-label">Lý do hủy (bắt buộc)</label>
      <textarea
        id="cancel-reason"
        v-model="cancelReason"
        class="form-control"
        rows="3"
        placeholder="Nhập lý do hủy công việc"
      />
    </BModal>
  </div>
</template>

<style scoped>
.ef-tasks {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 500px;
  overflow-y: auto;
  overflow-x: hidden;
}

.ef-tasks__item {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.ef-tasks__item:last-child {
  border-bottom: 0;
}

.ef-tasks__main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.ef-tasks__title {
  font-size: var(--fs-xs);
  font-weight: 600;
  color: var(--ink-900);
}

.ef-tasks__meta {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}
</style>

