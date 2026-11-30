<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import EfDatePicker from '@/components/common/EfDatePicker.vue'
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

// occurredAt có thể là epoch ms (number) hoặc chuỗi ISO tuỳ nguồn dữ liệu.
const toLocalInput = (iso: string | number | null | undefined) => {
  const d = iso ? new Date(iso) : new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const eventIdRef = computed(() => (props.modelValue ? props.eventId : null))
const { data: event } = useEventQuery(eventIdRef)
const mutation = useAmendEventMutation()

const occurredAt = ref('')
const data = ref<Record<string, unknown>>({})
const reasonCode = ref<AmendReason>('WRONG_QUANTITY')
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
const canSubmit = computed(
  () =>
    !!occurredAt.value &&
    (!noteRequired.value || note.value.trim().length > 0) &&
    !mutation.isPending.value,
)

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    mutation.reset()
    occurredAt.value = ''
    data.value = {}
    reasonCode.value = 'WRONG_QUANTITY'
    note.value = ''
  },
)

watch(event, (value) => {
  if (!value || !props.modelValue) return
  occurredAt.value = toLocalInput(value.occurredAt)
  data.value = { ...(value.data ?? {}) }
})

const onSubmit = () => {
  if (!canSubmit.value) return
  const cleaned: Record<string, unknown> = {}
  for (const f of fields.value) {
    const value = data.value[f.key]
    if (value === '' || value === undefined || value === null) continue
    cleaned[f.key] = f.type === 'number' ? Number(value) : value
  }
  mutation.mutate(
    {
      id: props.eventId,
      input: {
        clientEventId: crypto.randomUUID(),
        occurredAt: new Date(occurredAt.value).toISOString(),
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
      <div v-if="event" class="ef-ledger">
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
        <span class="ef-label d-block">Thời điểm</span>
        <EfDatePicker
          id="amend-occurred-at"
          v-model="occurredAt"
          mode="datetime"
          label="Thời điểm"
          placeholder="dd/mm/yyyy hh:mm"
        />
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
    </div>
  </BModal>
</template>
