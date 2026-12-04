<script setup lang="ts">
import { computed, ref } from 'vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import RejectEventModal from '@/components/event/RejectEventModal.vue'
import AmendEventModal from '@/components/event/AmendEventModal.vue'
import ReassignApproverModal from '@/components/event/ReassignApproverModal.vue'
import { useApproveEventMutation, useEventQuery } from '@/composables/useEventReview'
import { useEventReviewStore, useUserStore } from '@/stores'
import {
  AMENDABLE_EVENT_TYPES,
  AMEND_REASON_LABELS,
  CHAIN_STATUS_LABELS,
  CHAIN_STATUS_TONES,
  EVENT_FIELDS,
  EVENT_TYPE_LABELS,
  REVIEW_STATUS_LABELS,
  REVIEW_STATUS_TONES,
  formatEventTime,
  type EventType,
} from '@/api/types/event'

const props = defineProps<{ eventId: number }>()

const store = useEventReviewStore()
const userStore = useUserStore()
const isAdmin = computed(() => (userStore.user?.role ?? []).includes('ADMIN'))
const eventIdRef = computed(() => props.eventId)
const { data: event, isLoading, isError, error } = useEventQuery(eventIdRef)
const approveMutation = useApproveEventMutation()

const typeLabel = (type: string) => EVENT_TYPE_LABELS[type as EventType] ?? type

const fields = computed(() => (event.value ? EVENT_FIELDS[event.value.eventType] ?? [] : []))

const entries = computed(() => {
  const data = event.value?.data ?? {}
  return Object.entries(data).map(([key, value]) => ({
    key,
    label: fields.value.find((f) => f.key === key)?.label ?? key,
    value: value === null || value === undefined ? '—' : String(value),
  }))
})

const amendLabel = computed(() => {
  const reason = event.value?.amendReason
  return reason ? AMEND_REASON_LABELS[reason as keyof typeof AMEND_REASON_LABELS] ?? reason : null
})

const showApproveConfirm = ref(false)
const approved = ref(false)
const showTech = ref(false)

const confirmApprove = () => {
  approved.value = false
  approveMutation.mutate(props.eventId, {
    onSuccess: () => {
      showApproveConfirm.value = false
      approved.value = true
    },
  })
}

const rejectOpen = computed({
  get: () => store.rejectTargetId === props.eventId,
  set: (open) => (open ? store.openReject(props.eventId) : store.closeReject()),
})

const amendOpen = computed({
  get: () => store.amendTargetId === props.eventId,
  set: (open) => (open ? store.openAmend(props.eventId) : store.closeAmend()),
})

const reassignOpen = ref(false)
const reassigned = ref(false)
</script>

<template>
  <div>
    <div v-if="isLoading" class="ef-skeleton-stack" aria-hidden="true">
      <div class="ef-skeleton" style="width: 45%"></div>
      <div class="ef-skeleton" style="width: 70%"></div>
      <div class="ef-skeleton" style="width: 100%"></div>
    </div>

    <BAlert v-else-if="isError" variant="danger" class="mb-0">
      Không tải được sự kiện: {{ error?.message }}
    </BAlert>

    <div v-else-if="event" class="ef-stack">
      <header class="ef-detail-head">
        <div class="ef-detail-head__row">
          <span class="ef-detail-head__code">{{ event.batchCode ?? `#${event.batchId}` }}</span>
          <SoftBadge
            :label="REVIEW_STATUS_LABELS[event.reviewStatus]"
            :variant="REVIEW_STATUS_TONES[event.reviewStatus]"
          />
          <SoftBadge
            v-if="event.status"
            :label="CHAIN_STATUS_LABELS[event.status]"
            :variant="CHAIN_STATUS_TONES[event.status]"
          />
        </div>
        <h2 class="ef-detail-head__title">{{ typeLabel(event.eventType) }}</h2>
        <p v-if="event.greenhouseName" class="ef-detail-head__sub">{{ event.greenhouseName }}</p>
      </header>

      <div class="ef-meta">
        <div>
          <div class="ef-meta__label">Người ghi</div>
          <div class="ef-meta__value">{{ event.recordedByName ?? '—' }}</div>
        </div>
        <div>
          <div class="ef-meta__label">Ghi lúc</div>
          <div class="ef-meta__value">{{ formatEventTime(event.recordedAt) }}</div>
        </div>
        <div>
          <div class="ef-meta__label">Thời điểm</div>
          <div class="ef-meta__value">{{ formatEventTime(event.occurredAt) }}</div>
        </div>
      </div>

      <section class="ef-panel">
        <div class="ef-panel__head">
          <h3 class="ef-panel__title">Dữ liệu</h3>
        </div>
        <div class="ef-panel__body">
          <p v-if="entries.length === 0" class="ef-muted mb-0">Không có dữ liệu</p>
          <dl v-else class="ef-data-list">
            <div v-for="entry in entries" :key="entry.key" class="ef-data-list__row">
              <dt>{{ entry.label }}</dt>
              <dd>{{ entry.value }}</dd>
            </div>
          </dl>
        </div>
      </section>

      <div>
        <BButton
          size="sm"
          variant="outline-secondary"
          :aria-expanded="showTech"
          @click="showTech = !showTech"
        >
          <FontAwesomeIcon :icon="showTech ? 'chevron-up' : 'chevron-down'" aria-hidden="true" />
          {{ showTech ? 'Ẩn thông tin kỹ thuật' : 'Thông tin kỹ thuật' }}
        </BButton>

        <div v-if="showTech" class="ef-panel mt-2">
          <div class="ef-panel__body ef-panel__body--tight">
            <div class="ef-kv">
              <span>Hash:</span>
              <span v-if="event.eventHash" class="ef-mono" :title="event.eventHash">
                {{ event.eventHash }}
              </span>
              <span v-else>—</span>
            </div>
            <div class="ef-kv">
              <span>Chuỗi:</span>
              <span>{{ event.status ? CHAIN_STATUS_LABELS[event.status] : '—' }}</span>
            </div>
            <div class="ef-kv">
              <span>Duyệt:</span>
              <span>{{ REVIEW_STATUS_LABELS[event.reviewStatus] }}</span>
            </div>
            <div class="ef-kv">
              <span>Ghi lúc:</span>
              <span>{{ formatEventTime(event.recordedAt) }}</span>
            </div>
            <div class="ef-kv">
              <span>Client event ID:</span>
              <span class="ef-mono" :title="event.clientEventId ?? undefined">
                {{ event.clientEventId ?? '—' }}
              </span>
            </div>
          </div>
        </div>
      </div>

      <p v-if="event.pendingApproverId" class="ef-help mb-0">
        Người duyệt được chỉ định: #{{ event.pendingApproverId }}
      </p>

      <BAlert v-if="approved" variant="success" class="mb-0">Đã duyệt sự kiện.</BAlert>
      <BAlert v-if="reassigned" variant="success" class="mb-0">Đã chuyển người duyệt.</BAlert>
      <BAlert v-if="approveMutation.isError.value" variant="danger" class="mb-0">
        Duyệt thất bại: {{ approveMutation.error.value?.message }}
      </BAlert>

      <BAlert
        v-if="event.reviewStatus === 'REJECTED' && event.rejectReason"
        variant="danger"
        class="mb-0"
      >
        Lý do từ chối: {{ event.rejectReason }}
      </BAlert>

      <BAlert v-if="amendLabel" variant="warning" class="mb-0">
        Đính chính: {{ amendLabel }}<span v-if="event.amendNote"> — {{ event.amendNote }}</span>
      </BAlert>

      <div v-if="event.reviewStatus === 'UNREVIEWED' && event.status !== 'SUPERSEDED'" class="ef-action-row">
        <BButton variant="primary" @click="showApproveConfirm = true">
          <FontAwesomeIcon icon="check" aria-hidden="true" /> Duyệt
        </BButton>
        <BButton variant="outline-danger" @click="rejectOpen = true">
          <FontAwesomeIcon icon="xmark" aria-hidden="true" /> Từ chối
        </BButton>
        <BButton
          v-if="AMENDABLE_EVENT_TYPES.has(event.eventType)"
          variant="outline-secondary"
          @click="amendOpen = true"
        >
          <FontAwesomeIcon icon="pen-to-square" aria-hidden="true" /> Đính chính
        </BButton>
        <BButton
          v-if="isAdmin && (event.assignerId === null || event.assignerActive === false)"
          variant="outline-primary"
          @click="reassignOpen = true"
        >
          <FontAwesomeIcon icon="user-group" aria-hidden="true" /> Chuyển người duyệt
        </BButton>
      </div>
    </div>

    <BModal v-model="showApproveConfirm" title="Duyệt sự kiện" centered>
      <p class="mb-0">Xác nhận duyệt sự kiện này?</p>
      <template #footer>
        <BButton variant="outline-secondary" @click="showApproveConfirm = false">Hủy</BButton>
        <BButton variant="primary" :disabled="approveMutation.isPending.value" @click="confirmApprove">
          {{ approveMutation.isPending.value ? 'Đang duyệt...' : 'Duyệt' }}
        </BButton>
      </template>
    </BModal>

    <RejectEventModal v-model="rejectOpen" :event-id="eventId" />
    <AmendEventModal v-model="amendOpen" :event-id="eventId" />
    <ReassignApproverModal
      v-model="reassignOpen"
      :event-id="eventId"
      @success="reassigned = true"
    />
  </div>
</template>
