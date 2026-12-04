<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import EfSelect from '@/components/common/EfSelect.vue'
import { useAmendEventMutation, useEventQuery } from '@/composables/useEventReview'
import { AMEND_REASON_LABELS, EVENT_FIELDS, type AmendReason } from '@/api/types/event'

const props = defineProps<{
  modelValue: boolean
  eventId: number
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const toLocalInput = (value: unknown): string => {
  if (value === null || value === undefined || value === '') return ''
  const text = String(value)
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(text)) return text
  const d = new Date(text)
  if (Number.isNaN(d.getTime())) return text
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const formatRealtime = (d: Date) =>
  d.toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  })

const eventIdRef = computed(() => (props.modelValue ? props.eventId : null))
const { data: event, isLoading } = useEventQuery(eventIdRef)
const mutation = useAmendEventMutation()

const realtimeClock = ref(formatRealtime(new Date()))
let clockTimer: ReturnType<typeof setInterval> | null = null

const stopClock = () => {
  if (clockTimer !== null) {
    clearInterval(clockTimer)
    clockTimer = null
  }
}

const startClock = () => {
  stopClock()
  realtimeClock.value = formatRealtime(new Date())
  clockTimer = setInterval(() => {
    realtimeClock.value = formatRealtime(new Date())
  }, 1000)
}

onUnmounted(stopClock)

const data = ref<Record<string, unknown>>({})
const reasonCode = ref<AmendReason>('TASK_COMPLETED_WELL')
const note = ref('')

const fields = computed(() => (event.value ? EVENT_FIELDS[event.value.eventType] ?? [] : []))
const currentEntries = computed(() =>
  fields.value.map((f) => ({
    key: f.key,
    label: f.label,
    value: event.value?.data?.[f.key] ?? '—',
  })),
)
const formData = computed(() => data.value as Record<string, any>)
const reasonOptions = Object.entries(AMEND_REASON_LABELS) as [AmendReason, string][]
const reasonOptionItems = reasonOptions.map(([value, label]) => ({ value, label }))

/** Danh sách chuỗi trong EVENT_FIELDS → options của EfSelect. */
const asOptions = (options?: string[]) => (options ?? []).map((o) => ({ value: o, label: o }))
const noteRequired = computed(() => reasonCode.value === 'OTHER')
const missingFields = computed(() =>
  fields.value
    .filter((f) => {
      const value = data.value[f.key]
      return value === '' || value === undefined || value === null
    })
    .map((f) => f.label),
)
const canSubmit = computed(
  () =>
    !!event.value &&
    missingFields.value.length === 0 &&
    (!noteRequired.value || note.value.trim().length > 0) &&
    !mutation.isPending.value,
)

const hydrateFromEvent = () => {
  const ev = event.value
  if (!ev) return
  const next: Record<string, unknown> = { ...(ev.data ?? {}) }
  for (const f of EVENT_FIELDS[ev.eventType] ?? []) {
    if (f.type === 'datetime-local' && next[f.key] != null) {
      next[f.key] = toLocalInput(next[f.key])
    }
  }
  data.value = next
}

watch(
  () => props.modelValue,
  (open) => {
    if (!open) {
      stopClock()
      return
    }
    mutation.reset()
    reasonCode.value = 'TASK_COMPLETED_WELL'
    note.value = ''
    data.value = {}
    startClock()
    hydrateFromEvent()
  },
  { immediate: true },
)

watch(
  event,
  (value) => {
    if (!value || !props.modelValue) return
    hydrateFromEvent()
  },
  { immediate: true },
)

const onSubmit = () => {
  if (!canSubmit.value || !event.value) return
  const cleaned: Record<string, unknown> = { ...(event.value.data ?? {}) }
  for (const f of fields.value) {
    const value = data.value[f.key]
    if (value === '' || value === undefined || value === null) {
      delete cleaned[f.key]
      continue
    }
    cleaned[f.key] = f.type === 'number' ? Number(value) : value
  }
  mutation.mutate(
    {
      id: props.eventId,
      input: {
        clientEventId: crypto.randomUUID(),
        data: cleaned,
        reasonCode: reasonCode.value,
        note: note.value.trim() || undefined,
      },
    },
    { onSuccess: () => emit('update:modelValue', false) },
  )
}
</script>

<template>
  <BModal
    :model-value="modelValue"
    title="Đính chính sự kiện"
    ok-title="Gửi đính chính"
    cancel-title="Hủy"
    :ok-loading="mutation.isPending.value"
    :ok-disabled="!canSubmit"
    @ok.prevent="onSubmit"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ef-stack">
      <div v-if="isLoading && !event" class="ef-skeleton" style="height: 72px" />
      <div v-else-if="event" class="ef-ledger">
        <div class="ef-ledger__title mb-2">Giá trị hiện tại</div>
        <dl class="ef-data-list">
          <div v-for="entry in currentEntries" :key="entry.key" class="ef-data-list__row">
            <dt>{{ entry.label }}</dt>
            <dd>{{ String(entry.value) }}</dd>
          </div>
          <div class="ef-data-list__row">
            <dt>Người ghi</dt>
            <dd>{{ event.recordedByName ?? '—' }}</dd>
          </div>
        </dl>
      </div>

      <div>
        <span class="ef-label d-block">Thời điểm đính chính</span>
        <div class="form-control bg-body-tertiary text-body-secondary ef-mono" aria-live="off">
          {{ realtimeClock }}
        </div>
        <p class="ef-help mb-0">Ghi nhận tự động theo thời gian thực của hệ thống.</p>
      </div>

      <div v-for="f in fields" :key="f.key">
        <label :for="`amend-field-${f.key}`" class="ef-label">{{ f.label }}</label>
        <EfSelect
          v-if="f.type === 'select'"
          :id="`amend-field-${f.key}`"
          :model-value="(formData[f.key] ?? null) as string | number | null"
          :label="f.label"
          placeholder="Chọn"
          :options="asOptions(f.options)"
          @update:model-value="(v) => (formData[f.key] = v)"
        />
        <BFormInput
          v-else
          :id="`amend-field-${f.key}`"
          v-model="formData[f.key]"
          :type="f.type"
          :step="f.type === 'number' ? 'any' : undefined"
        />
      </div>

      <div>
        <span class="ef-label d-block">Lý do</span>
        <EfSelect
          id="amend-reason"
          v-model="reasonCode"
          label="Lý do đính chính"
          placeholder="Chọn lý do"
          :options="reasonOptionItems"
        />
      </div>

      <div>
        <label for="amend-note" class="ef-label">
          Ghi chú<span v-if="noteRequired" class="text-danger"> *</span>
        </label>
        <textarea id="amend-note" v-model="note" class="form-control" rows="2" />
      </div>

      <div v-if="mutation.isError.value" class="alert alert-danger mb-0">
        {{ mutation.error.value?.message }}
      </div>
      <p v-else-if="missingFields.length" class="ef-help mb-0">
        Còn thiếu: {{ missingFields.join(', ') }}.
      </p>
    </div>
  </BModal>
</template>
