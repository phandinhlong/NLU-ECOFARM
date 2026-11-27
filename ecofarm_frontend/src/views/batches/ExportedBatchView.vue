<script setup lang="ts">
import { computed, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import QrCodeListModal from '@/components/batch/QrCodeListModal.vue'
import QrExportHistoryModal from '@/components/batch/QrExportHistoryModal.vue'
import { useExportedBatchesQuery } from '@/composables/useExportedBatches'
import {
  anchorStatusLabel,
  formatDate,
  type ExportedBatch,
  type ExportedBatchParams,
} from '@/api/types/batch'

const keyword = ref('')
const params = ref<ExportedBatchParams>({})

const {
  data,
  isPending,
  isError,
  error,
  refetch,
  fetchNextPage,
  hasNextPage,
  isFetchingNextPage,
} = useExportedBatchesQuery(params)

const rows = computed<ExportedBatch[]>(
  () => data.value?.pages.flatMap((page) => page.content) ?? [],
)
const hasFilters = computed(() => Boolean(keyword.value.trim()))
const errorMessage = computed(() => (error.value as Error | null)?.message ?? 'Đã xảy ra lỗi.')

const applyFilter = () => {
  params.value = { batchCode: keyword.value.trim() || undefined }
}

const resetFilter = () => {
  keyword.value = ''
  applyFilter()
}

const anchorTone = (status: string | null) => {
  if (status === 'CONFIRMED' || status === 'SUCCESS') return 'success' as const
  if (status === 'FAILED') return 'danger' as const
  if (status === 'SUBMITTED') return 'info' as const
  return 'warning' as const
}

const showCodes = ref(false)
const showHistory = ref(false)
const selected = ref<ExportedBatch | null>(null)

const openCodes = (row: ExportedBatch) => {
  selected.value = row
  showCodes.value = true
}

const openHistory = (row: ExportedBatch) => {
  selected.value = row
  showHistory.value = true
}
</script>

<template>
  <div>
    <PageHeader
      title="Lô đã xuất"
      subtitle="Tình trạng tem QR và blockchain của các lô đã kích hoạt, đưa ra thị trường."
    />

    <div class="ef-toolbar">
      <div class="ef-toolbar__field ef-toolbar__field--grow">
        <label class="ef-label" for="exported-search">Mã lô</label>
        <BFormInput
          id="exported-search"
          v-model="keyword"
          placeholder="Tìm mã lô"
          @keyup.enter="applyFilter"
        />
      </div>
      <div class="ef-toolbar__actions">
        <BButton variant="secondary" @click="applyFilter">Lọc dữ liệu</BButton>
        <BButton variant="outline-secondary" aria-label="Đặt lại" @click="resetFilter">
          <FontAwesomeIcon icon="arrow-rotate-left" aria-hidden="true" />
        </BButton>
      </div>
    </div>

    <section class="ef-panel">
      <div class="ef-panel__head">
        <div>
          <h2 class="ef-panel__title">Danh sách lô đã xuất</h2>
          <p class="ef-panel__sub">{{ rows.length }} lô đã tải</p>
        </div>
        <SoftBadge variant="muted" :label="`${rows.length} lô`" :dot="false" />
      </div>

      <BAlert v-if="isError" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được danh sách: {{ errorMessage }}</span>
        <BButton size="sm" variant="outline-danger" @click="refetch()">
          <FontAwesomeIcon icon="rotate" aria-hidden="true" /> Thử lại
        </BButton>
      </BAlert>

      <div v-if="isPending" class="ef-panel__body">
        <div v-for="n in 4" :key="n" class="ef-skeleton mb-2" style="height: 38px" />
      </div>

      <div v-else-if="rows.length === 0" class="ef-empty">
        <span class="ef-empty__icon">
          <FontAwesomeIcon :icon="hasFilters ? 'magnifying-glass' : 'inbox'" aria-hidden="true" />
        </span>
        <p class="ef-empty__title">
          {{ hasFilters ? 'Không tìm thấy lô phù hợp' : 'Chưa có lô nào xuất kho' }}
        </p>
        <p class="ef-empty__text">
          {{ hasFilters ? 'Thử mã lô khác hoặc xoá bộ lọc.' : 'Lô sẽ xuất hiện sau khi kích hoạt và in tem QR.' }}
        </p>
      </div>

      <template v-else>
        <div class="ef-table-wrap d-none d-md-block">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Mã lô</th>
                <th scope="col">Nhà màng / Giống</th>
                <th scope="col">Tem QR</th>
                <th scope="col">In lại</th>
                <th scope="col">Neo blockchain</th>
                <th scope="col" class="text-end">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in rows" :key="row.batchId">
                <td>
                  <RouterLink
                    :to="{ name: 'batch-activation-detail', params: { id: row.batchId } }"
                    class="fw-semibold text-decoration-none"
                  >
                    {{ row.batchCode }}
                  </RouterLink>
                  <div class="small text-body-secondary">{{ formatDate(row.harvestDate) }}</div>
                </td>
                <td>
                  {{ row.greenhouseName }}
                  <div class="small text-body-secondary">{{ row.varietyName }}</div>
                </td>
                <td class="ef-nowrap">
                  {{ row.qrPrinted }}/{{ row.qrTotal }} đã in
                  <div class="small text-body-secondary">{{ row.qrGenerated }} chưa in</div>
                </td>
                <td class="text-end">{{ row.reprintTotal }}</td>
                <td>
                  <SoftBadge
                    :variant="anchorTone(row.anchorStatus)"
                    :label="anchorStatusLabel(row.anchorStatus)"
                  />
                </td>
                <td>
                  <div class="d-flex justify-content-end gap-1">
                    <BButton size="sm" variant="outline-secondary" @click="openCodes(row)">
                      <FontAwesomeIcon icon="qrcode" aria-hidden="true" /> Tem
                    </BButton>
                    <BButton size="sm" variant="outline-secondary" @click="openHistory(row)">
                      <FontAwesomeIcon icon="clock-rotate-left" aria-hidden="true" /> Lịch sử
                    </BButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="d-md-none">
          <div v-for="row in rows" :key="row.batchId" class="ef-mcard">
            <div class="ef-mcard__head">
              <div class="ef-mcard__id">
                <RouterLink
                  :to="{ name: 'batch-activation-detail', params: { id: row.batchId } }"
                  class="ef-mcard__code"
                >
                  {{ row.batchCode }}
                </RouterLink>
                <span class="ef-mcard__sub">{{ row.greenhouseName }} · {{ row.varietyName }}</span>
              </div>
              <SoftBadge
                :variant="anchorTone(row.anchorStatus)"
                :label="anchorStatusLabel(row.anchorStatus)"
              />
            </div>
            <dl class="ef-mcard__meta">
              <div>
                <dt>Tem đã in</dt>
                <dd>{{ row.qrPrinted }}/{{ row.qrTotal }}</dd>
              </div>
              <div>
                <dt>In lại</dt>
                <dd>{{ row.reprintTotal }} lần</dd>
              </div>
            </dl>
            <div class="d-flex gap-2">
              <BButton size="sm" variant="outline-secondary" @click="openCodes(row)">Tem QR</BButton>
              <BButton size="sm" variant="outline-secondary" @click="openHistory(row)">
                Lịch sử
              </BButton>
            </div>
          </div>
        </div>
      </template>

      <div v-if="hasNextPage" class="ef-panel__foot">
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

    <QrCodeListModal
      v-model="showCodes"
      :batch-id="selected?.batchId ?? 0"
      :batch-code="selected?.batchCode"
    />
    <QrExportHistoryModal
      v-model="showHistory"
      :batch-id="selected?.batchId ?? 0"
      :batch-code="selected?.batchCode"
    />
  </div>
</template>
