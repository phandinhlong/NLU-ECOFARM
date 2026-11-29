<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import EventReviewDetail from '@/components/event/EventReviewDetail.vue'
import { useBatchLookupQuery } from '@/composables/useBatches'
import { useReviewCountQuery, useReviewQueueQuery, type ReviewQueueParams } from '@/composables/useEventReview'
import { useEventReviewStore } from '@/stores'
import {
  EVENT_TYPE_LABELS,
  REVIEW_STATUS_LABELS,
  REVIEW_STATUS_TONES,
  formatEventTime,
  type EventReviewStatus,
  type EventType,
} from '@/api/types/event'

const store = useEventReviewStore()

const statusFilter = ref<EventReviewStatus | ''>(store.filterStatus ?? 'UNREVIEWED')
const greenhouseFilter = ref<number | ''>(store.filterGreenhouseId ?? '')

const params = computed<ReviewQueueParams>(() => ({
  reviewStatus: statusFilter.value || null,
  greenhouseId: greenhouseFilter.value || null,
}))

const { data, isLoading, isError, error, fetchNextPage, hasNextPage, isFetchingNextPage } =
  useReviewQueueQuery(params)

const { data: reviewCount } = useReviewCountQuery(params)

const lookups = useBatchLookupQuery()
const greenhouseOptions = computed(() => lookups.data.value?.greenhouses ?? [])

const events = computed(() => data.value?.pages.flatMap((page) => page.content) ?? [])
const selectedId = computed(() => store.selectedEventId)

const typeLabel = (type: string) => EVENT_TYPE_LABELS[type as EventType] ?? type

// Below 992px the queue and the detail cannot sit side by side, so the detail
// replaces the list once the user picks an event.
const mobileDetailOpen = ref(false)

const openEvent = (id: number) => {
  store.select(id)
  mobileDetailOpen.value = true
}
const statusOptions = Object.entries(REVIEW_STATUS_LABELS) as [EventReviewStatus, string][]

watch(events, (list) => {
  if (!list.length) {
    store.select(null)
    return
  }
  if (!list.some((event) => event.id === store.selectedEventId)) {
    store.select(list[0]?.id ?? null)
  }
})

watch(statusFilter, (value) => store.setStatusFilter(value || null))
watch(greenhouseFilter, (value) => store.setGreenhouseFilter(value || null))

onMounted(() => store.reset())
</script>

<template>
  <div>
    <PageHeader
      title="Duyệt nhật ký"
      subtitle="Xác nhận hoặc từ chối từng sự kiện canh tác trước khi nhật ký được neo chuỗi."
    >
      <template #actions>
        <SoftBadge
          v-if="reviewCount !== undefined"
          variant="warning"
          :label="`${reviewCount} sự kiện chờ duyệt`"
          :dot="false"
        />
      </template>
    </PageHeader>

    <div class="ef-toolbar">
      <div class="ef-toolbar__field">
        <label class="ef-label" for="review-status">Trạng thái</label>
        <BFormSelect id="review-status" v-model="statusFilter">
          <option value="">Tất cả trạng thái</option>
          <option v-for="[value, label] in statusOptions" :key="value" :value="value">{{ label }}</option>
        </BFormSelect>
      </div>
      <div class="ef-toolbar__field">
        <label class="ef-label" for="review-greenhouse">Nhà màng</label>
        <BFormSelect id="review-greenhouse" v-model="greenhouseFilter">
          <option value="">Tất cả nhà màng</option>
          <option v-for="gh in greenhouseOptions" :key="gh.id" :value="gh.id">{{ gh.code }}</option>
        </BFormSelect>
      </div>
    </div>

    <div v-if="isLoading" class="ef-stack">
      <div class="ef-skeleton" style="height: 96px" />
      <div class="ef-skeleton" style="height: 96px" />
      <div class="ef-skeleton" style="height: 96px" />
    </div>

    <BAlert v-else-if="isError" variant="danger">
      Không tải được danh sách duyệt: {{ error?.message }}
    </BAlert>

    <div v-else class="row g-4">
      <div class="col-12 col-lg-5 col-xl-4" :class="{ 'd-none d-lg-block': mobileDetailOpen }">
        <section class="ef-panel">
          <div class="ef-panel__head">
            <div>
              <h2 class="ef-panel__title">
                {{ statusFilter === 'UNREVIEWED' ? 'Chờ duyệt' : 'Sự kiện' }}
              </h2>
              <p class="ef-panel__sub">{{ events.length }} sự kiện trong danh sách</p>
            </div>
          </div>

          <div v-if="events.length === 0" class="ef-empty">
            <span class="ef-empty__icon">
              <FontAwesomeIcon icon="list-check" aria-hidden="true" />
            </span>
            <p class="ef-empty__title">Không có sự kiện nào cần duyệt.</p>
            <p class="ef-empty__text">Mọi nhật ký trong bộ lọc này đã được xử lý.</p>
          </div>

          <div v-else class="review-scroll ef-queue">
            <button
              v-for="event in events"
              :key="event.id"
              type="button"
              class="ef-queue__item"
              :class="{ 'is-active': event.id === selectedId }"
              :aria-current="event.id === selectedId ? 'true' : undefined"
              @click="openEvent(event.id)"
            >
              <span class="ef-queue__top">
                <span class="ef-mono fw-semibold">{{ event.batchCode ?? `#${event.batchId}` }}</span>
                <SoftBadge
                  :label="REVIEW_STATUS_LABELS[event.reviewStatus]"
                  :variant="REVIEW_STATUS_TONES[event.reviewStatus]"
                />
              </span>
              <span class="ef-queue__title">{{ typeLabel(event.eventType) }}</span>
              <span class="ef-queue__meta">
                {{ event.recordedByName ?? '—' }} · {{ formatEventTime(event.occurredAt ?? event.recordedAt) }}
              </span>
              <span v-if="event.greenhouseName" class="ef-queue__meta">{{ event.greenhouseName }}</span>
            </button>
          </div>

          <div v-if="hasNextPage" class="ef-panel__foot justify-content-center">
            <BButton
              size="sm"
              variant="outline-secondary"
              :disabled="isFetchingNextPage"
              @click="fetchNextPage()"
            >
              {{ isFetchingNextPage ? 'Đang tải...' : 'Tải thêm' }}
            </BButton>
          </div>
        </section>
      </div>

      <div class="col-12 col-lg-7 col-xl-8" :class="{ 'd-none d-lg-block': !mobileDetailOpen }">
        <section class="ef-panel ef-detail-panel">
          <BButton
            v-if="mobileDetailOpen"
            variant="outline-secondary"
            size="sm"
            class="d-lg-none mb-3"
            @click="mobileDetailOpen = false"
          >
            <FontAwesomeIcon icon="arrow-left" aria-hidden="true" /> Danh sách sự kiện
          </BButton>
          <EventReviewDetail v-if="selectedId" :key="selectedId" :event-id="selectedId" />
          <div v-else class="ef-empty">
            <span class="ef-empty__icon">
              <FontAwesomeIcon icon="clipboard-check" aria-hidden="true" />
            </span>
            <p class="ef-empty__title">Chọn một sự kiện để xem chi tiết.</p>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
@media (min-width: 992px) {
  .review-scroll {
    max-height: 66vh;
    overflow-y: auto;
  }
}

.ef-queue {
  display: flex;
  flex-direction: column;
}

.ef-queue__item {
  font: inherit;
  display: flex;
  flex-direction: column;
  gap: 3px;
  width: 100%;
  padding: 12px 16px;
  border: 0;
  border-bottom: 1px solid var(--line);
  background: transparent;
  text-align: left;
  transition: background-color 0.12s var(--ease-out);
}

.ef-queue__item:last-child {
  border-bottom: 0;
}

.ef-queue__item:hover {
  background: var(--surface-2);
}

.ef-queue__item.is-active {
  background: var(--brand-050);
  box-shadow: inset 3px 0 0 var(--brand-600);
}

.ef-queue__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.ef-queue__title {
  font-size: 0.875rem;
  font-weight: 600;
  color: var(--ink-900);
}

.ef-queue__meta {
  font-size: 0.75rem;
  color: var(--ink-500);
}

.ef-detail-panel {
  padding: 20px;
}

@media (min-width: 992px) {
  .ef-detail-panel {
    min-height: 66vh;
  }
}
</style>
