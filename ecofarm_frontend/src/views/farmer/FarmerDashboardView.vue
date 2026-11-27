<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import SoftBadge from '@/components/common/SoftBadge.vue'
import StageRail from '@/components/common/StageRail.vue'
import { useMyBatchesQuery } from '@/composables/useBatches'
import { STATUS_META, formatDate, type Batch } from '@/api/types/batch'

const router = useRouter()
const { data, isLoading, isError, error, refetch } = useMyBatchesQuery()

const batches = computed<Batch[]>(() => data.value?.content ?? [])
const statusOf = (batch: Batch) => STATUS_META[batch.status]

const openBatch = (batch: Batch) => {
  router.push({ name: 'farmer-batch-detail', params: { id: batch.id } })
}
</script>

<template>
  <div class="ef-page">
    <header class="ef-page-head">
      <div>
        <h1 class="ef-page-title">Lô của tôi</h1>
        <p class="ef-page-sub">Các lô dưa bạn được phân công phụ trách.</p>
      </div>
      <div class="ef-page-actions">
        <SoftBadge variant="muted" :dot="false" :label="`${batches.length} lô`" />
      </div>
    </header>

    <div v-if="isLoading" class="ef-batch-grid" aria-hidden="true">
      <div v-for="n in 3" :key="n" class="ef-skeleton" style="height: 176px"></div>
    </div>

    <BAlert v-else-if="isError" variant="danger" class="d-flex flex-wrap gap-2 align-items-center">
      <span class="flex-grow-1">Không tải được danh sách lô: {{ error?.message }}</span>
      <BButton size="sm" variant="outline-danger" @click="refetch()">Thử lại</BButton>
    </BAlert>

    <div v-else-if="batches.length === 0" class="ef-empty">
      <div class="ef-empty__icon">
        <FontAwesomeIcon icon="inbox" aria-hidden="true" />
      </div>
      <p class="ef-empty__title">Bạn chưa được phân công lô nào</p>
      <p class="ef-empty__text">Kỹ sư sẽ gán lô cho bạn khi công việc được giao.</p>
    </div>

    <div v-else class="ef-batch-grid">
      <button
        v-for="batch in batches"
        :key="batch.id"
        type="button"
        class="ef-batch-card"
        @click="openBatch(batch)"
      >
        <div class="ef-batch-card__head">
          <span class="ef-batch-card__code" :title="batch.batchCode">{{ batch.batchCode }}</span>
          <SoftBadge :variant="statusOf(batch).tone" :label="statusOf(batch).label" />
        </div>

        <StageRail :status="batch.status" />

        <dl class="ef-batch-card__meta">
          <div>
            <dt>Nhà màng</dt>
            <dd :title="`${batch.greenhouseCode} · ${batch.greenhouseName}`">
              {{ batch.greenhouseName }}
            </dd>
          </div>
          <div>
            <dt>Giống</dt>
            <dd>{{ batch.varietyName }}</dd>
          </div>
          <div>
            <dt>Xuống giống</dt>
            <dd>{{ formatDate(batch.sowDate) }}</dd>
          </div>
          <div v-if="batch.expectedHarvestDate">
            <dt>Thu hoạch dự kiến</dt>
            <dd>{{ formatDate(batch.expectedHarvestDate) }}</dd>
          </div>
        </dl>

        <span class="ef-batch-card__cta">
          Xem chi tiết
          <FontAwesomeIcon icon="arrow-right" aria-hidden="true" />
        </span>
      </button>
    </div>
  </div>
</template>
