<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SoftBadge from '@/components/common/SoftBadge.vue'
import EventTimeline from '@/components/batch/EventTimeline.vue'
import { useBatchQuery } from '@/composables/useBatches'
import { useCreateEventMutation } from '@/composables/useEvents'
import { useEventFormStore, useUserStore } from '@/stores'
import {
  EVENT_FIELDS,
  EVENT_TYPE_ICONS,
  EVENT_TYPE_LABELS,
  LOG_EVENT_TYPES,
  type EventType,
} from '@/api/types/event'
import { STATUS_META, formatDate } from '@/api/types/batch'

const route = useRoute()
const router = useRouter()
const form = useEventFormStore()
const userStore = useUserStore()

const isFarmerOnly = computed(() => {
  const roles = userStore.user?.role ?? []
  return roles.includes('FARMER') && !roles.includes('ENGINEER')
})

const id = computed(() => Number(route.params.id) || 0)
const { data: batch, isLoading, isError, error } = useBatchQuery(id)
const mutation = useCreateEventMutation(id)

const saved = ref(false)
const data = computed(() => form.data as Record<string, any>)

const locked = computed(() => batch.value?.locked ?? false)
const statusMeta = computed(() => (batch.value ? STATUS_META[batch.value.status] : null))
const fields = computed(() => (form.eventType ? EVENT_FIELDS[form.eventType] ?? [] : []))
const canSave = computed(() => !!form.eventType && !locked.value && !mutation.isPending.value)

const pad = (n: number) => String(n).padStart(2, '0')
const toLocalInput = (d: Date) =>
  `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`

const occurredLabel = computed(() =>
  form.occurredAt ? new Date(form.occurredAt).toLocaleString('vi-VN') : '—',
)

const chipIcon = (type: string) => EVENT_TYPE_ICONS[type] ?? 'seedling'
const chipLabel = (type: string) => EVENT_TYPE_LABELS[type as EventType] ?? type

const selectType = (type: EventType) => {
  saved.value = false
  form.setEventType(type)
}

const adjustFlowerCount = (delta: number) => {
  const current = Number(form.data.flowerCount) || 0
  form.data.flowerCount = Math.max(0, current + delta)
}

const save = () => {
  if (!canSave.value || !form.eventType) return
  saved.value = false
  const cleaned: Record<string, unknown> = {}
  for (const f of fields.value) {
    const value = form.data[f.key]
    if (value === '' || value === undefined || value === null) continue
    cleaned[f.key] = f.type === 'number' ? Number(value) : value
  }
  mutation.mutate(
    {
      clientEventId: form.clientEventId,
      eventType: form.eventType,
      schemaVersion: 1,
      occurredAt: new Date(form.occurredAt).toISOString(),
      data: cleaned,
    },
    {
      onSuccess: () => {
        saved.value = true
        router.push(
          isFarmerOnly.value
            ? { name: 'farmer-batch-detail', params: { id: id.value } }
            : { name: 'batch-detail', params: { id: id.value } },
        )
      },
    },
  )
}

onMounted(() => {
  if (!form.clientEventId) form.reset()
  if (!form.occurredAt) form.occurredAt = toLocalInput(new Date())
})
</script>

<template>
  <div>
    <div v-if="isLoading" class="ef-stack">
      <div class="ef-skeleton" style="height: 80px" />
      <div class="ef-skeleton" style="height: 260px" />
    </div>

    <BAlert v-else-if="isError" variant="danger">
      Không tải được lô: {{ error?.message }}
    </BAlert>

    <template v-else-if="batch">
      <div class="row g-4">
        <div class="d-none d-lg-block col-lg-3">
          <section class="ef-panel mb-4">
            <div class="ef-panel__body">
              <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
                <span class="ef-mono fw-semibold">{{ batch.batchCode }}</span>
                <SoftBadge v-if="statusMeta" :variant="statusMeta.tone" :label="statusMeta.label" />
              </div>
              <div class="ef-meta">
                <div>
                  <div class="ef-meta__label">Nhà màng</div>
                  <div class="ef-meta__value">{{ batch.greenhouseCode }}</div>
                </div>
                <div>
                  <div class="ef-meta__label">Giống</div>
                  <div class="ef-meta__value">{{ batch.varietyName }}</div>
                </div>
                <div>
                  <div class="ef-meta__label">Ngày xuống giống</div>
                  <div class="ef-meta__value">{{ formatDate(batch.sowDate) }}</div>
                </div>
              </div>
            </div>
          </section>

          <section class="ef-panel">
            <div class="ef-panel__head">
              <h2 class="ef-panel__title">Nhật ký gần đây</h2>
            </div>
            <div class="ef-panel__body">
              <EventTimeline :batch-id="id" />
            </div>
          </section>
        </div>

        <div class="col-12 col-lg-9">
          <section class="ef-panel mb-4 d-lg-none">
            <div class="ef-panel__body py-3">
              <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
                <span class="ef-mono fw-semibold">{{ batch.batchCode }}</span>
                <SoftBadge v-if="statusMeta" :variant="statusMeta.tone" :label="statusMeta.label" />
              </div>
              <div class="small text-body-secondary">
                {{ batch.varietyName }} · {{ batch.greenhouseCode }} ·
                {{ formatDate(batch.sowDate) }}
              </div>
            </div>
          </section>

          <BAlert v-if="locked" variant="warning" class="mb-4">
            <FontAwesomeIcon icon="lock" aria-hidden="true" />
            <span>Lô đã khóa, không thể ghi nhật ký.</span>
          </BAlert>

          <div class="ef-section-title">
            <h2>Loại công việc</h2>
            <p>Bắt buộc</p>
          </div>

          <div class="ef-chips">
            <button
              v-for="type in LOG_EVENT_TYPES"
              :key="type"
              type="button"
              class="ef-chip-btn"
              :class="{ 'is-active': form.eventType === type }"
              :aria-pressed="form.eventType === type"
              @click="selectType(type)"
            >
              <FontAwesomeIcon :icon="chipIcon(type)" aria-hidden="true" />
              <span>{{ chipLabel(type) }}</span>
            </button>
          </div>

          <section class="ef-panel mt-4 mb-4">
            <div class="ef-panel__head">
              <h2 class="ef-panel__title">Thời điểm ghi nhận</h2>
              <span class="small fw-semibold text-body">{{ occurredLabel }}</span>
            </div>
            <div class="ef-panel__body">
              <div class="mb-3">
                <label for="event-occurred-at" class="ef-label">Thời điểm</label>
                <BFormInput id="event-occurred-at" v-model="form.occurredAt" type="datetime-local" />
              </div>

              <div v-for="f in fields" :key="f.key" class="mb-3">
                <label :for="`event-field-${f.key}`" class="ef-label">{{ f.label }}</label>
                <BFormSelect
                  v-if="f.type === 'select'"
                  :id="`event-field-${f.key}`"
                  v-model="data[f.key]"
                >
                  <option value="">Chọn</option>
                  <option v-for="opt in f.options" :key="opt" :value="opt">{{ opt }}</option>
                </BFormSelect>
                <div
                  v-else-if="form.eventType === 'POLLINATION' && f.key === 'flowerCount'"
                  class="d-flex align-items-center gap-2"
                >
                  <BButton variant="secondary" class="flex-shrink-0" @click="adjustFlowerCount(-50)">−</BButton>
                  <BFormInput
                    :id="`event-field-${f.key}`"
                    v-model="data[f.key]"
                    type="number"
                    step="any"
                    min="0"
                    class="text-center"
                  />
                  <BButton variant="secondary" class="flex-shrink-0" @click="adjustFlowerCount(50)">+</BButton>
                </div>
                <BFormInput
                  v-else
                  :id="`event-field-${f.key}`"
                  v-model="data[f.key]"
                  :type="f.type"
                  :step="f.type === 'number' ? 'any' : undefined"
                />
              </div>
            </div>
          </section>

          <section class="ef-panel mb-4">
            <div class="ef-panel__head">
              <h2 class="ef-panel__title">Hình ảnh thực địa</h2>
            </div>
            <div class="ef-panel__body">
              <BButton variant="outline-secondary" size="sm" disabled>
                <FontAwesomeIcon icon="camera" aria-hidden="true" />
                Đính kèm ảnh (sắp có)
              </BButton>
            </div>
          </section>

          <BAlert v-if="saved" variant="success" class="mb-3">Đã lưu nhật ký canh tác.</BAlert>
          <BAlert v-if="mutation.isError.value" variant="danger" class="mb-3">
            Lưu thất bại: {{ mutation.error.value?.message }}
          </BAlert>

          <BButton
            variant="primary"
            size="lg"
            class="w-100"
            :disabled="!canSave"
            @click="save"
          >
            <FontAwesomeIcon icon="floppy-disk" aria-hidden="true" />
            {{ mutation.isPending.value ? 'Đang lưu...' : 'Lưu nhật ký canh tác' }}
          </BButton>
        </div>
      </div>
    </template>
  </div>
</template>

