<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import StageRail from '@/components/common/StageRail.vue'
import PagerBar from '@/components/common/PagerBar.vue'
import SortHeader from '@/components/common/SortHeader.vue'
import { useSortable } from '@/composables/useSortable'
import { useTablePage } from '@/composables/useTablePage'
import { useBatchLookupQuery, useCreateBatchMutation } from '@/composables/useBatches'
import { useBatchFormStore, useBatchListStore, useUserStore } from '@/stores'
import {
  STATUS_META,
  formatDate,
  previewBatchCode,
  type Batch,
  type BatchCreateInput,
  type BatchListParams,
  type BatchStatus,
  type Problem,
} from '@/api/types/batch'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const store = useBatchListStore()
const form = useBatchFormStore()

const roles = computed(() => userStore.user?.role ?? [])
const isEngineer = computed(() => roles.value.includes('ENGINEER'))
const isAdmin = computed(() => roles.value.includes('ADMIN'))
const canManage = computed(() => isEngineer.value || isAdmin.value)

const toNum = (value: unknown): number | undefined => {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed > 0 ? parsed : undefined
}

const searchText = ref(
  store.params.batchCode ?? (typeof route.query.batchCode === 'string' ? route.query.batchCode : ''),
)
const statusFilter = ref<BatchStatus | ''>(
  store.params.status ?? ((route.query.status as BatchStatus) || ''),
)
const greenhouseFilter = ref<number | ''>(
  store.params.greenhouseId ?? toNum(route.query.greenhouseId) ?? '',
)

const currentFilters = (): BatchListParams => ({
  batchCode: searchText.value.trim() || undefined,
  status: statusFilter.value || undefined,
  greenhouseId: greenhouseFilter.value || undefined,
})

const syncUrl = () => {
  const query: Record<string, string> = {}
  if (store.params.status) query.status = store.params.status
  if (store.params.greenhouseId) query.greenhouseId = String(store.params.greenhouseId)
  if (store.params.batchCode) query.batchCode = store.params.batchCode
  router.replace({ query })
}

watch(() => store.params, syncUrl, { deep: true })

const lookups = useBatchLookupQuery()
const createMutation = useCreateBatchMutation()

const rows = computed(() => store.items)

// Sắp xếp 3 trạng thái + phân trang phía client cho trang hiện tại.
const { sortKey, sortDir, toggle: toggleSort, sorted } = useSortable(() => rows.value)
const pager = useTablePage(() => sorted.value, { initialSize: 20 })
const pageRows = pager.rows
const hasFilters = computed(
  () =>
    Boolean(store.params.batchCode) ||
    Boolean(store.params.status) ||
    Boolean(store.params.greenhouseId),
)
const errorMessage = computed(() => (store.error as Problem | null)?.message ?? 'Đã xảy ra lỗi.')
const greenhouseOptions = computed(() => lookups.data.value?.greenhouses ?? [])
const varietyOptions = computed(() => lookups.data.value?.varieties ?? [])
const statuses = Object.entries(STATUS_META) as [BatchStatus, (typeof STATUS_META)[BatchStatus]][]

const badgeTone = (status: BatchStatus) => STATUS_META[status].tone
const statusLabel = (status: BatchStatus) => STATUS_META[status].label

const expectedOf = (row: Batch) => formatDate(row.expectedHarvestDate)

/**
 * Số ngày kể từ khi xuống giống — chỉ số canh tác mà kỹ sư nông học đọc mỗi ngày.
 * Cột "Thu hoạch dự kiến" trước đây trống với gần như mọi lô (backend trả null),
 * nên nó chiếm một cột mà không mang thông tin gì.
 */
const daysInCultivation = (row: Batch) => {
  if (!row.sowDate) return null
  const sown = new Date(row.sowDate)
  if (Number.isNaN(sown.getTime())) return null
  const days = Math.floor((Date.now() - sown.getTime()) / 86_400_000)
  return days >= 0 ? days : null
}

/**
 * Chữ dẫn đầu trang — cách một trang từ điển in mục đầu và mục cuối ngay trên
 * đường kẻ đầu cột, để mắt biết mình đang ở khoảng nào mà không phải dò.
 */
const guideWords = computed(() => {
  const first = rows.value.at(0)
  const last = rows.value.at(-1)
  if (!first || !last) return null
  return { first: first.batchCode, last: last.batchCode }
})

/**
 * Mục lục ngón tay ở lề vai: các trạng thái đang có trong trang này kèm số lượng.
 * Bấm một mục để lọc theo đúng trạng thái đó — đây là lối vào, không phải nhãn
 * trang trí. Đây cũng là chỗ DUY NHẤT trên màn hình được phép có màu.
 */
const stateIndex = computed(() => {
  const counts = new Map<BatchStatus, number>()
  for (const row of rows.value) counts.set(row.status, (counts.get(row.status) ?? 0) + 1)
  return [...counts.entries()]
    .map(([status, count]) => ({
      status,
      count,
      label: STATUS_META[status].label,
      tone: STATUS_META[status].tone,
    }))
    .sort((a, b) => b.count - a.count)
})

const filterByStatus = (status: BatchStatus) => {
  statusFilter.value = statusFilter.value === status ? '' : status
  applyFilter()
}

const applyFilter = () => {
  store.setFilters(currentFilters())
  store.load()
}

const resetFilter = () => {
  searchText.value = ''
  statusFilter.value = ''
  greenhouseFilter.value = ''
  store.setFilters({})
  store.load()
}

const showAdvanced = ref(false)
const showCreate = ref(false)
const formErrors = ref<Record<string, string>>({})
const generalError = ref('')

const selectedVariety = computed(() => varietyOptions.value.find((item) => item.id === form.varietyId))
const selectedGreenhouse = computed(() => greenhouseOptions.value.find((item) => item.id === form.greenhouseId))
const codePreview = computed(() => {
  if (!selectedGreenhouse.value || !form.sowDate) return '—'
  return previewBatchCode(
    selectedGreenhouse.value.code,
    form.sowDate,
    rows.value.map((row) => row.batchCode),
  )
})

const openCreate = () => {
  form.reset()
  formErrors.value = {}
  generalError.value = ''
  showCreate.value = true
}

const mapProblem = (err: unknown) => {
  const problem = err as Problem
  generalError.value = problem?.message || 'Đã xảy ra lỗi. Vui lòng thử lại.'
  formErrors.value = { ...(problem?.details ?? {}) }
}

const submitCreate = () => {
  if (createMutation.isPending.value) return
  formErrors.value = {}
  generalError.value = ''
  const input: BatchCreateInput = {
    greenhouseId: Number(form.greenhouseId) || 0,
    varietyId: Number(form.varietyId) || 0,
    sowDate: form.sowDate,
  }
  createMutation.mutate(input, {
    onSuccess: (batch) => {
      form.reset()
      showCreate.value = false
      router.push({ name: 'batch-detail', params: { id: batch.id } })
    },
    onError: (err) => mapProblem(err),
  })
}

onMounted(() => {
  if (store.items.length === 0) {
    store.setFilters(currentFilters())
    store.load()
  }
})
</script>

<template>
  <div>
    <PageHeader
      title="Quản lý lô dưa"
      subtitle="Theo dõi vòng đời từng lô: canh tác, kiểm định, neo chuỗi và kích hoạt tem."
    >
      <template #actions>
        <BButton v-if="canManage" variant="primary" @click="openCreate">
          <FontAwesomeIcon icon="plus" aria-hidden="true" />
          Tạo lô mới
        </BButton>
      </template>
    </PageHeader>

    <div class="ef-toolbar">
      <div class="ef-toolbar__field ef-toolbar__field--grow">
        <label class="ef-label" for="batch-search">Tìm kiếm</label>
        <BFormInput
          id="batch-search"
          v-model="searchText"
          placeholder="Tìm mã lô"
          @keyup.enter="applyFilter"
        />
      </div>

      <div class="ef-toolbar__actions">
        <BButton variant="secondary" @click="applyFilter">Lọc dữ liệu</BButton>
        <BButton variant="outline-secondary" aria-label="Đặt lại" title="Đặt lại" @click="resetFilter">
          <FontAwesomeIcon icon="arrow-rotate-left" aria-hidden="true" />
        </BButton>
        <BButton
          variant="outline-secondary"
          :aria-label="showAdvanced ? 'Ẩn bộ lọc' : 'Bộ lọc nâng cao'"
          :title="showAdvanced ? 'Ẩn bộ lọc' : 'Bộ lọc nâng cao'"
          :aria-expanded="showAdvanced"
          @click="showAdvanced = !showAdvanced"
        >
          <FontAwesomeIcon icon="sliders" aria-hidden="true" />
        </BButton>
      </div>
    </div>

    <div v-show="showAdvanced" class="ef-toolbar">
      <div class="ef-toolbar__field">
        <label class="ef-label" for="batch-greenhouse">Nhà màng</label>
        <BFormSelect id="batch-greenhouse" v-model="greenhouseFilter">
          <option value="">Tất cả nhà màng</option>
          <option v-for="gh in greenhouseOptions" :key="gh.id" :value="gh.id">{{ gh.code }}</option>
        </BFormSelect>
      </div>
      <div class="ef-toolbar__field">
        <label class="ef-label" for="batch-status">Trạng thái</label>
        <BFormSelect id="batch-status" v-model="statusFilter">
          <option value="">Tất cả trạng thái</option>
          <option v-for="[value, meta] in statuses" :key="value" :value="value">{{ meta.label }}</option>
        </BFormSelect>
      </div>
    </div>

    <section class="ef-panel">
      <div class="ef-panel__head">
        <div>
          <h2 class="ef-panel__title">Danh sách lô dưa</h2>
          <p class="ef-panel__sub">{{ rows.length }} lô trong trang này</p>
        </div>
        <SoftBadge variant="muted" :label="`${rows.length} lô`" :dot="false" />
      </div>

      <BAlert v-if="store.error" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được danh sách lô: {{ errorMessage }}</span>
        <BButton size="sm" variant="outline-danger" @click="store.load()">
          <FontAwesomeIcon icon="rotate" aria-hidden="true" /> Thử lại
        </BButton>
      </BAlert>

      <div v-if="store.loading && rows.length === 0" class="ef-panel__body">
        <div v-for="n in 5" :key="n" class="ef-skeleton mb-2" style="height: 38px" />
      </div>

      <div v-else-if="rows.length === 0" class="ef-empty">
        <span class="ef-empty__icon">
          <FontAwesomeIcon :icon="hasFilters ? 'magnifying-glass' : 'inbox'" aria-hidden="true" />
        </span>
        <template v-if="hasFilters">
          <p class="ef-empty__title">Không tìm thấy lô phù hợp</p>
          <p class="ef-empty__text">Thử từ khoá khác hoặc xoá bộ lọc để xem toàn bộ danh sách.</p>
          <BButton size="sm" variant="outline-secondary" @click="resetFilter">Xóa lọc</BButton>
        </template>
        <template v-else>
          <p class="ef-empty__title">Chưa có lô nào</p>
          <p class="ef-empty__text">Tạo lô đầu tiên để bắt đầu ghi nhật ký canh tác.</p>
          <BButton v-if="canManage" size="sm" variant="primary" @click="openCreate">
            <FontAwesomeIcon icon="plus" aria-hidden="true" /> Tạo lô mới
          </BButton>
        </template>
      </div>

      <template v-else>
        <p v-if="guideWords" class="ef-guidewords">
          <span class="ef-guidewords__label">Mục đầu</span>
          <span class="ef-guidewords__code">{{ guideWords.first }}</span>
          <span class="ef-guidewords__rule" aria-hidden="true"></span>
          <span class="ef-guidewords__code">{{ guideWords.last }}</span>
          <span class="ef-guidewords__label">Mục cuối</span>
        </p>

        <div class="ef-workfield">
        <div class="ef-table-wrap d-none d-md-block">
          <table class="table">
            <thead>
              <tr>
                <SortHeader field="batchCode" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Lô</SortHeader>
                <SortHeader field="greenhouseCode" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Nhà màng</SortHeader>
                <SortHeader
                  field="sowDate"
                  :sort-key="sortKey"
                  :sort-dir="sortDir"
                  class="ef-col-wide"
                  @toggle="toggleSort"
                >Xuống giống</SortHeader>
                <th scope="col">Ngày canh tác</th>
                <th scope="col" class="ef-col-wide" style="min-width: 96px">Tiến trình</th>
                <SortHeader field="status" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Trạng thái</SortHeader>
                <SortHeader
                  field="workerCount"
                  :sort-key="sortKey"
                  :sort-dir="sortDir"
                  class="text-end ef-col-wide"
                  numeric
                  @toggle="toggleSort"
                >Công nhân</SortHeader>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in pageRows"
                :key="row.id"
                :class="{ 'ef-row--draft': row.status === 'DRAFT' }"
              >
                <td class="ef-nowrap">
                  <RouterLink
                    :to="{ name: 'batch-detail', params: { id: row.id } }"
                    class="ef-code fw-semibold text-decoration-none"
                  >
                    {{ row.batchCode }}
                  </RouterLink>
                  <div class="small text-body-secondary ef-variety">{{ row.varietyName }}</div>
                </td>
                <td class="ef-nowrap">{{ row.greenhouseCode }}</td>
                <td class="ef-nowrap ef-col-wide">{{ formatDate(row.sowDate) }}</td>
                <td class="ef-nowrap">
                  <span v-if="daysInCultivation(row) !== null" class="ef-daycount">
                    {{ daysInCultivation(row) }} ngày
                  </span>
                  <span v-else class="text-body-secondary">—</span>
                  <div v-if="row.expectedHarvestDate" class="small text-body-secondary">
                    Dự kiến {{ expectedOf(row) }}
                  </div>
                </td>
                <td class="ef-col-wide">
                  <StageRail :status="row.status" />
                </td>
                <td>
                  <SoftBadge :variant="badgeTone(row.status)" :label="statusLabel(row.status)" />
                </td>
                <td class="text-end ef-nowrap ef-col-wide">{{ row.workerCount }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <aside class="ef-shoulder" aria-label="Mục lục theo trạng thái">
          <div class="ef-plate">
            <p class="ef-plate__title">Trạng thái trong trang</p>
            <ul class="ef-plate__list">
              <li v-for="item in stateIndex" :key="item.status">
                <button
                  type="button"
                  class="ef-index"
                  :class="[`ef-index--${item.tone}`, { 'is-current': statusFilter === item.status }]"
                  @click="filterByStatus(item.status)"
                >
                  <span class="ef-index__label">{{ item.label }}</span>
                  <span class="ef-index__count">{{ item.count }}</span>
                </button>
              </li>
            </ul>
            <p class="ef-plate__note">Bấm một mục để lọc theo trạng thái đó.</p>
          </div>
        </aside>
        </div>

        <div class="d-md-none">
          <div v-for="row in pageRows" :key="row.id" class="ef-mcard">
            <div class="ef-mcard__head">
              <div class="ef-mcard__id">
                <RouterLink
                  :to="{ name: 'batch-detail', params: { id: row.id } }"
                  class="ef-mcard__code"
                >
                  {{ row.batchCode }}
                </RouterLink>
                <span class="ef-mcard__sub">{{ row.varietyName }} · {{ row.greenhouseCode }}</span>
              </div>
              <SoftBadge :variant="badgeTone(row.status)" :label="statusLabel(row.status)" />
            </div>

            <StageRail :status="row.status" />

            <dl class="ef-mcard__meta">
              <div>
                <dt>Xuống giống</dt>
                <dd>{{ formatDate(row.sowDate) }}</dd>
              </div>
              <div>
                <dt>Thu hoạch dự kiến</dt>
                <dd>{{ expectedOf(row) }}</dd>
              </div>
              <div>
                <dt>Công nhân</dt>
                <dd>{{ row.workerCount }} người</dd>
              </div>
            </dl>
          </div>
        </div>
      </template>

      <PagerBar
        :page="pager.page.value"
        :size="pager.size.value"
        :total="pager.total.value"
        :has-more="store.hasMore"
        :loading="store.loading"
        unit="lô"
        @update:page="pager.goTo"
        @update:size="(value: number) => (pager.size.value = value)"
        @load-more="store.next()"
      />
    </section>

    <BModal v-model="showCreate" title="Tạo lô dưa mới" centered>
      <BAlert v-if="generalError" variant="danger" dismissible @close="generalError = ''">{{ generalError }}</BAlert>
      <form class="d-flex flex-column gap-3" novalidate @submit.prevent="submitCreate">
        <div>
          <label class="form-label" for="new-gh">Nhà màng</label>
          <BFormSelect id="new-gh" v-model="form.greenhouseId">
            <option value="">Chọn nhà màng</option>
            <option v-for="gh in greenhouseOptions" :key="gh.id" :value="gh.id">{{ gh.code }} · {{ gh.name }}</option>
          </BFormSelect>
          <p v-if="formErrors.greenhouseId" class="ef-error">{{ formErrors.greenhouseId }}</p>
        </div>
        <div>
          <label class="form-label" for="new-variety">Giống dưa</label>
          <BFormSelect id="new-variety" v-model="form.varietyId">
            <option value="">Chọn giống dưa</option>
            <option v-for="v in varietyOptions" :key="v.id" :value="v.id">{{ v.name }}</option>
          </BFormSelect>
          <p v-if="selectedVariety" class="ef-help">
            Thu hoạch sau thụ phấn: {{ selectedVariety.daysPollinationToHarvest }} ngày
          </p>
          <p v-if="formErrors.varietyId" class="ef-error">{{ formErrors.varietyId }}</p>
        </div>
        <div>
          <label class="form-label" for="new-sow">Ngày xuống giống</label>
          <BFormInput id="new-sow" v-model="form.sowDate" type="date" />
          <p v-if="formErrors.sowDate" class="ef-error">{{ formErrors.sowDate }}</p>
        </div>
        <div>
          <label class="form-label" for="new-code">Mã lô (dự kiến)</label>
          <BFormInput id="new-code" :model-value="codePreview" readonly />
          <p class="ef-help">Mã chính thức do hệ thống cấp sau khi lưu.</p>
        </div>
      </form>
      <template #footer>
        <BButton variant="outline-secondary" :disabled="createMutation.isPending.value" @click="showCreate = false">
          Hủy
        </BButton>
        <BButton variant="primary" :disabled="createMutation.isPending.value" @click="submitCreate">
          {{ createMutation.isPending.value ? 'Đang lưu...' : 'Lưu' }}
        </BButton>
      </template>
    </BModal>
  </div>
</template>
