<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { catalogService } from '@/api/services/catalog.service'
import { useCertificateList } from '@/composables/useCertificates'

import { CERT_TYPE_LABELS, type CertificateQuery, type Greenhouse } from '@/api/types/catalog'

const greenhouseFilter = ref('')
const windowDays = ref(30)

const greenhouses = ref<Greenhouse[]>([])

const expiringParams = computed<CertificateQuery>(() => ({
  expiringInDays: windowDays.value,
  greenhouseId: greenhouseFilter.value === '' ? undefined : Number(greenhouseFilter.value),
}))

const {
  items: expiringItems,
  hasMore,
  loading,
  error,
  load,
  loadMore,
} = useCertificateList(expiringParams)

const totalGreenhouses = ref(0)
const totalVarieties = ref(0)
const totalCertificates = ref(0)
const totalExpiring = ref(0)
const statsLoading = ref(false)
const statsError = ref('')

const loadStats = async () => {
  statsLoading.value = true
  statsError.value = ''
  const [gh, va, ce, ex] = await Promise.allSettled([
    catalogService.countGreenhouses({}),
    catalogService.countVarieties({}),
    catalogService.countCertificates({}),
    catalogService.countCertificates(expiringParams.value),
  ])
  if (gh.status === 'fulfilled') totalGreenhouses.value = gh.value
  if (va.status === 'fulfilled') totalVarieties.value = va.value
  if (ce.status === 'fulfilled') totalCertificates.value = ce.value
  if (ex.status === 'fulfilled') totalExpiring.value = ex.value
  if (
    gh.status === 'rejected' &&
    va.status === 'rejected' &&
    ce.status === 'rejected' &&
    ex.status === 'rejected'
  ) {
    statsError.value = 'Không tải được số liệu thống kê tổng quan.'
  }
  statsLoading.value = false
}

const refreshAll = () => {
  load()
  loadStats()
}

onMounted(async () => {
  refreshAll()
  try {
    greenhouses.value = await catalogService.fetchAllGreenhouses()
  } catch {
    // Bỏ qua — danh sách nhà màng để trống, bảng vẫn hiển thị bình thường
  }
})

const daysLeft = (validTo: string | null): number | null => {
  if (!validTo) return null
  const to = new Date(`${validTo}T00:00:00`)
  const now = new Date()
  now.setHours(0, 0, 0, 0)
  return Math.round((to.getTime() - now.getTime()) / 86_400_000)
}

const expiryBadge = (validTo: string | null) => {
  const days = daysLeft(validTo)
  if (days == null) return { variant: 'muted' as const, label: '—' }
  if (days < 0) return { variant: 'danger' as const, label: 'Hết hạn' }
  if (days <= 15) return { variant: 'danger' as const, label: `Còn ${days} ngày` }
  if (days <= 30) return { variant: 'warning' as const, label: `Còn ${days} ngày` }
  return { variant: 'success' as const, label: `Còn ${days} ngày` }
}

const greenhouseLabel = (id: number | null): string => {
  if (id == null) return '—'
  const greenhouse = greenhouses.value.find((item) => item.id === id)
  return greenhouse ? greenhouse.code : `#${id}`
}

const statCards = computed(() => [
  { label: 'Nhà màng', value: totalGreenhouses.value, hint: 'Đang hoạt động' },
  { label: 'Giống dưa', value: totalVarieties.value, hint: 'Mã giống đang quản lý' },
  { label: 'Chứng nhận', value: totalCertificates.value, hint: 'VietGAP · GlobalGAP · Organic' },
  {
    label: 'Sắp hết hạn',
    value: totalExpiring.value,
    hint: `Trong ${windowDays.value} ngày tới`,
    warn: totalExpiring.value > 0,
  },
])

const applyFilter = () => {
  refreshAll()
}

const resetFilter = () => {
  greenhouseFilter.value = ''
  windowDays.value = 30
  refreshAll()
}
</script>

<template>
  <div>
    <PageHeader
      title="Tổng quan hệ thống EcoFarm"
      subtitle="Tình trạng danh mục và chứng nhận của nông trại."
    >
      <template #actions>
        <BButton variant="outline-secondary" :disabled="statsLoading" @click="refreshAll">
          <FontAwesomeIcon icon="rotate" aria-hidden="true" />
          Làm mới số liệu
        </BButton>
      </template>
    </PageHeader>

    <BAlert v-if="statsError" variant="warning" class="mb-4">
      <FontAwesomeIcon icon="triangle-exclamation" aria-hidden="true" />
      <span class="flex-grow-1">{{ statsError }}</span>
      <BButton size="sm" variant="outline-warning" @click="refreshAll">Thử lại</BButton>
    </BAlert>

    <div class="ef-kpi-row">
      <div v-for="card in statCards" :key="card.label" class="ef-kpi">
        <div class="ef-kpi__label">{{ card.label }}</div>
        <div v-if="statsLoading" class="ef-skeleton mt-2" style="height: 30px; width: 56px" />
        <div v-else class="ef-kpi__value">{{ card.value }}</div>
        <div class="ef-kpi__note" :class="{ 'ef-kpi__note--warn': card.warn }">{{ card.hint }}</div>
      </div>
    </div>

    <section class="ef-panel">
      <div class="ef-panel__head">
        <div>
          <h2 class="ef-panel__title">Chứng nhận sắp hết hạn</h2>
          <p class="ef-panel__sub">
            Chứng nhận hết hạn trong {{ windowDays }} ngày tới cần gia hạn.
          </p>
        </div>

        <div class="d-flex flex-wrap align-items-center gap-2">
          <label class="visually-hidden" for="dash-greenhouse">Nhà màng</label>
          <BFormSelect
            id="dash-greenhouse"
            v-model="greenhouseFilter"
            class="form-select-sm"
            style="width: auto; min-width: 168px"
            @change="applyFilter"
          >
            <option value="">Tất cả nhà màng</option>
            <option v-for="item in greenhouses" :key="item.id" :value="String(item.id)">
              {{ item.code }} — {{ item.name }}
            </option>
          </BFormSelect>

          <label class="visually-hidden" for="dash-window">Khoảng thời gian</label>
          <BFormSelect
            id="dash-window"
            v-model.number="windowDays"
            class="form-select-sm"
            style="width: auto"
            @change="applyFilter"
          >
            <option :value="30">30 ngày tới</option>
            <option :value="60">60 ngày tới</option>
            <option :value="90">90 ngày tới</option>
          </BFormSelect>

          <BButton size="sm" variant="secondary" @click="applyFilter">Lọc dữ liệu</BButton>
          <BButton size="sm" variant="outline-secondary" @click="resetFilter">Đặt lại</BButton>
        </div>
      </div>

      <BAlert v-if="error" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được dữ liệu: {{ error }}</span>
        <BButton size="sm" variant="outline-danger" @click="load()">Thử lại</BButton>
      </BAlert>

      <div v-if="loading && expiringItems.length === 0" class="ef-panel__body">
        <div class="ef-skeleton mb-2" v-for="n in 4" :key="n" style="height: 36px" />
      </div>

      <div v-else class="ef-table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Nhà màng</th>
              <th scope="col">Số chứng nhận</th>
              <th scope="col">Loại</th>
              <th scope="col">Hiệu lực</th>
              <th scope="col" class="text-end">Còn lại</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="expiringItems.length === 0">
              <td colspan="5">
                <div class="ef-empty">
                  <span class="ef-empty__icon">
                    <FontAwesomeIcon icon="shield-halved" aria-hidden="true" />
                  </span>
                  <p class="ef-empty__title">Không có chứng nhận nào sắp hết hạn</p>
                  <p class="ef-empty__text">
                    Trong {{ windowDays }} ngày tới mọi chứng nhận đều còn hiệu lực.
                  </p>
                </div>
              </td>
            </tr>
            <tr v-for="row in expiringItems" :key="row.id">
              <td class="ef-cell-strong">{{ greenhouseLabel(row.greenhouseId) }}</td>
              <td>{{ row.certNo }}</td>
              <td>{{ CERT_TYPE_LABELS[row.certType] ?? row.certType }}</td>
              <td class="ef-nowrap text-body-secondary">
                {{ row.validFrom ?? '—' }} → {{ row.validTo ?? '—' }}
              </td>
              <td class="text-end">
                <SoftBadge
                  :variant="expiryBadge(row.validTo).variant"
                  :label="expiryBadge(row.validTo).label"
                />
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="hasMore" class="ef-panel__foot justify-content-center">
        <BButton variant="outline-secondary" size="sm" :disabled="loading" @click="loadMore">
          {{ loading ? 'Đang tải…' : 'Tải thêm' }}
        </BButton>
      </div>
    </section>
  </div>
</template>
