<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import EfFilterPanel from '@/components/common/EfFilterPanel.vue'
import EfSelect from '@/components/common/EfSelect.vue'
import EfDatePicker from '@/components/common/EfDatePicker.vue'
import EfPagination from '@/components/common/EfPagination.vue'
import EfFocusStrip from '@/components/common/EfFocusStrip.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import Modal from '@/components/common/Modal.vue'
import { auditService } from '@/api/services/audit.service'
import { describeProblem } from '@/api/problem'
import { useToast } from '@/composables/useToast'
import {
  actionLabel,
  actionTone,
  entityLabel,
  type AuditLogEntry,
  type AuditLogQuery,
} from '@/api/types/admin'

/**
 * Nhật ký hệ thống (chỉ ADMIN): ai · làm gì · trên bản ghi nào · lúc nào · từ IP nào.
 * Backend đã ghi sẵn vào bảng `audit_logs`; trang này chỉ đọc và lọc.
 */
const toast = useToast()

const query = ref<AuditLogQuery>({ page: 0, size: 20 })
const rows = ref<AuditLogEntry[]>([])
const total = ref(0)
const loading = ref(true)
const errorMessage = ref('')

const keyword = ref('')
const actionFilter = ref('')
const entityFilter = ref('')
const fromDate = ref<string | null>(null)
const toDate = ref<string | null>(null)

const actions = ref<string[]>([])
const entities = ref<string[]>([])

const actionOptions = computed(() => [
  { value: '', label: 'Tất cả hành động' },
  ...actions.value.map((action) => ({ value: action, label: actionLabel(action) })),
])

const entityOptions = computed(() => [
  { value: '', label: 'Tất cả đối tượng' },
  ...entities.value.map((entity) => ({ value: entity, label: entityLabel(entity) })),
])

const isFiltering = computed(() =>
  Boolean(keyword.value.trim() || actionFilter.value || entityFilter.value || fromDate.value || toDate.value),
)

/** `YYYY-MM-DD` → mốc đầu ngày / cuối ngày theo giờ máy người dùng. */
const dayStart = (iso: string) => new Date(`${iso}T00:00:00`).getTime()
const dayEnd = (iso: string) => new Date(`${iso}T23:59:59.999`).getTime()

const load = async () => {
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await auditService.list({
      ...query.value,
      keyword: keyword.value.trim() || undefined,
      action: actionFilter.value || undefined,
      entity: entityFilter.value || undefined,
      from: fromDate.value ? dayStart(fromDate.value) : undefined,
      to: toDate.value ? dayEnd(toDate.value) : undefined,
    })
    rows.value = data.content
    total.value = data.totalElements
  } catch (error) {
    errorMessage.value = describeProblem(error, 'Không tải được nhật ký hệ thống.')
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await load()
  try {
    const options = await auditService.filterOptions()
    actions.value = options.actions
    entities.value = options.entities
  } catch {
    // Ô lọc vẫn dùng được nhờ giá trị đang có trong trang; không chặn màn hình.
  }
})

watch([actionFilter, entityFilter, fromDate, toDate], () => {
  query.value.page = 0
  load()
})

let searchTimer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    query.value.page = 0
    load()
  }, 300)
})

const changePage = (page: number) => {
  query.value.page = page
  load()
}

const changeSize = (size: number) => {
  query.value.size = size
  query.value.page = 0
  load()
}

const resetFilters = () => {
  keyword.value = ''
  actionFilter.value = ''
  entityFilter.value = ''
  fromDate.value = null
  toDate.value = null
}

/* -------------------------------------------------------------- định dạng */

const formatMoment = (ms: number | null): string => {
  if (!ms) return '—'
  const d = new Date(ms)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const actorText = (row: AuditLogEntry) => row.actorName || row.actorEmail || 'Hệ thống'

/** Chi tiết JSON → danh sách "khoá: giá trị" cho dễ đọc. */
const detailPairs = (row: AuditLogEntry): { key: string; value: string }[] => {
  if (!row.detail) return []
  try {
    const parsed = JSON.parse(row.detail)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return Object.entries(parsed).map(([key, value]) => ({
        key,
        value: typeof value === 'object' ? JSON.stringify(value) : String(value),
      }))
    }
    return [{ key: 'Giá trị', value: String(parsed) }]
  } catch {
    return [{ key: 'Chi tiết', value: row.detail }]
  }
}

const toneVariant = (action: string) => {
  const tone = actionTone(action)
  if (tone === 'create') return 'success'
  if (tone === 'delete') return 'danger'
  if (tone === 'security') return 'warning'
  if (tone === 'chain') return 'brand'
  return 'info'
}

/* ----------------------------------------------------------------- chi tiết */

const detailOpen = ref(false)
const detailRow = ref<AuditLogEntry | null>(null)

const openDetail = (row: AuditLogEntry) => {
  detailRow.value = row
  detailOpen.value = true
}

/* -------------------------------------------------------------- xuất CSV */

const exporting = ref(false)

const toCsvCell = (value: string) => `"${value.replace(/"/g, '""')}"`

/**
 * Xuất tối đa 1000 dòng gần nhất khớp bộ lọc. Dùng chính API đang hiển thị để
 * tệp xuất ra luôn trùng với những gì người dùng đang thấy.
 */
const exportCsv = async () => {
  if (exporting.value) return
  exporting.value = true
  try {
    const pageSize = 100
    const collected: AuditLogEntry[] = []
    for (let page = 0; page < 10 && collected.length < 1000; page += 1) {
      const data = await auditService.list({
        ...query.value,
        page,
        size: pageSize,
        keyword: keyword.value.trim() || undefined,
        action: actionFilter.value || undefined,
        entity: entityFilter.value || undefined,
        from: fromDate.value ? dayStart(fromDate.value) : undefined,
        to: toDate.value ? dayEnd(toDate.value) : undefined,
      })
      collected.push(...data.content)
      if (data.content.length < pageSize) break
    }

    const header = ['Thời điểm', 'Người thao tác', 'Hành động', 'Đối tượng', 'Mã bản ghi', 'IP', 'Chi tiết']
    const lines = collected.map((row) =>
      [
        formatMoment(row.createdAt),
        actorText(row),
        actionLabel(row.action),
        entityLabel(row.entity),
        String(row.entityId),
        row.ipAddr ?? '',
        row.detail ?? '',
      ]
        .map((cell) => toCsvCell(String(cell)))
        .join(','),
    )

    const csv = `\uFEFF${[header.map(toCsvCell).join(','), ...lines].join('\r\n')}`
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `nhat-ky-he-thong-${new Date().toISOString().slice(0, 10)}.csv`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)

    toast.success(`Đã xuất ${collected.length} dòng nhật ký.`)
  } catch (error) {
    toast.error(describeProblem(error, 'Không xuất được tệp CSV.'))
  } finally {
    exporting.value = false
  }
}

const focus = computed(() => {
  const security = rows.value.filter(
    (row) => row.action.startsWith('USER_') || row.action.includes('LOCK'),
  ).length
  const chainProblems = rows.value.filter(
    (row) => row.action === 'OUTBOX_PROCESS_ERROR' || row.action === 'ANCHOR_FAILED',
  ).length
  return {
    leadLabel: 'Bản ghi nhật ký',
    leadValue: String(total.value),
    leadHint: isFiltering.value ? 'khớp bộ lọc hiện tại' : 'toàn hệ thống',
    tone: chainProblems ? ('warn' as const) : ('tech' as const),
    items: [
      { label: 'Tài khoản & bảo mật (trang này)', value: String(security) },
      {
        label: 'Lỗi ghi chuỗi (trang này)',
        value: String(chainProblems),
        tone: chainProblems ? ('danger' as const) : undefined,
      },
    ],
  }
})
</script>

<template>
  <div class="ef-page">
    <PageHeader
      title="Nhật ký hệ thống"
      subtitle="Mọi thao tác quan trọng: ai làm, làm gì, trên bản ghi nào và lúc nào."
      :breadcrumb="['Quản trị', 'Nhật ký hệ thống']"
    >
      <template #actions>
        <button
          type="button"
          class="btn btn-outline-secondary"
          :disabled="exporting || loading"
          @click="exportCsv"
        >
          {{ exporting ? 'Đang xuất…' : 'Xuất CSV' }}
        </button>
      </template>
    </PageHeader>

    <EfFocusStrip
      :lead-label="focus.leadLabel"
      :lead-value="focus.leadValue"
      :lead-hint="focus.leadHint"
      :items="focus.items"
      :tone="focus.tone"
    />

    <EfFilterPanel :active="isFiltering" @reset="resetFilters">
      <div class="logs-filters">
        <div class="logs-filters__field">
          <label class="ef-label" for="logs-keyword">Tìm trong nội dung</label>
          <input
            id="logs-keyword"
            v-model="keyword"
            class="ef-input"
            type="search"
            placeholder="vd: DL-GHMWZ"
          />
        </div>
        <div class="logs-filters__field">
          <span class="ef-label">Hành động</span>
          <EfSelect v-model="actionFilter" :options="actionOptions" placeholder="Tất cả hành động" />
        </div>
        <div class="logs-filters__field">
          <span class="ef-label">Đối tượng</span>
          <EfSelect v-model="entityFilter" :options="entityOptions" placeholder="Tất cả đối tượng" />
        </div>
        <div class="logs-filters__field">
          <span class="ef-label">Từ ngày</span>
          <EfDatePicker v-model="fromDate" label="ngày bắt đầu" clearable />
        </div>
        <div class="logs-filters__field">
          <span class="ef-label">Đến ngày</span>
          <EfDatePicker v-model="toDate" label="ngày kết thúc" clearable />
        </div>
      </div>
    </EfFilterPanel>

    <div v-if="errorMessage" class="ef-alert ef-alert--danger" role="alert">
      {{ errorMessage }}
      <button type="button" class="btn btn-sm btn-outline-secondary ms-2" @click="load">
        Thử lại
      </button>
    </div>

    <div v-if="loading" class="ef-skeleton-stack" aria-hidden="true">
      <div v-for="n in 5" :key="n" class="ef-skeleton" style="height: 72px"></div>
    </div>

    <div v-else-if="!rows.length" class="ef-empty">
      <div class="ef-empty__icon"><FontAwesomeIcon icon="file-lines" aria-hidden="true" /></div>
      <p class="ef-empty__title">Chưa có bản ghi nào khớp</p>
      <p class="ef-empty__text">Thử mở rộng khoảng ngày hoặc xoá bộ lọc.</p>
    </div>

    <template v-else>
      <ol class="logs">
        <li v-for="row in rows" :key="row.id" class="logs__item" :data-tone="actionTone(row.action)">
          <div class="logs__head">
            <span class="logs__action">{{ actionLabel(row.action) }}</span>
            <SoftBadge :variant="toneVariant(row.action)" :label="entityLabel(row.entity)" />
          </div>
          <div class="logs__meta">
            <span class="logs__actor">{{ actorText(row) }}</span>
            <span class="logs__dot" aria-hidden="true">·</span>
            <span>{{ formatMoment(row.createdAt) }}</span>
            <span v-if="row.ipAddr" class="logs__dot" aria-hidden="true">·</span>
            <span v-if="row.ipAddr">IP {{ row.ipAddr }}</span>
          </div>
          <div v-if="detailPairs(row).length" class="logs__detail">
            <span v-for="pair in detailPairs(row).slice(0, 2)" :key="pair.key" class="logs__pair">
              {{ pair.key }}: {{ pair.value }}
            </span>
          </div>
          <button type="button" class="logs__more" @click="openDetail(row)">
            Xem chi tiết
          </button>
        </li>
      </ol>

      <EfPagination
        :page="query.page ?? 0"
        :size="query.size ?? 20"
        :total="total"
        unit="bản ghi"
        :loading="loading"
        @update:page="changePage"
        @update:size="changeSize"
      />
    </template>

    <Modal v-model="detailOpen" title="Chi tiết nhật ký" max-width="560px">
      <div v-if="detailRow" class="logdetail">
        <dl class="logdetail__grid">
          <div><dt>Hành động</dt><dd>{{ actionLabel(detailRow.action) }}</dd></div>
          <div><dt>Đối tượng</dt><dd>{{ entityLabel(detailRow.entity) }} #{{ detailRow.entityId }}</dd></div>
          <div><dt>Người thao tác</dt><dd>{{ actorText(detailRow) }}</dd></div>
          <div><dt>Thời điểm</dt><dd>{{ formatMoment(detailRow.createdAt) }}</dd></div>
          <div v-if="detailRow.ipAddr"><dt>Địa chỉ IP</dt><dd>{{ detailRow.ipAddr }}</dd></div>
        </dl>

        <template v-if="detailPairs(detailRow).length">
          <h3 class="logdetail__title">Nội dung thay đổi</h3>
          <dl class="logdetail__pairs">
            <div v-for="pair in detailPairs(detailRow)" :key="pair.key">
              <dt>{{ pair.key }}</dt>
              <dd>{{ pair.value }}</dd>
            </div>
          </dl>
        </template>
      </div>
    </Modal>
  </div>
</template>

<style scoped>
.logs-filters {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) repeat(4, minmax(0, 1fr));
  gap: 12px;
  width: 100%;
}

@media (max-width: 1199.98px) {
  .logs-filters {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 575.98px) {
  .logs-filters {
    grid-template-columns: 1fr;
  }
}

.logs-filters__field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.logs {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.logs__item {
  position: relative;
  padding: 14px 16px 12px 18px;
  border: 1px solid var(--line);
  border-radius: var(--r-lg);
  background: var(--surface);
}

/* Vạch màu bên trái cho biết nhóm hành động — chỉ để phân loại nhanh. */
.logs__item::before {
  content: '';
  position: absolute;
  left: 0;
  top: 12px;
  bottom: 12px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--ink-300, var(--line-strong));
}

.logs__item[data-tone='create']::before {
  background: var(--brand-500);
}

.logs__item[data-tone='delete']::before {
  background: var(--bad-600);
}

.logs__item[data-tone='security']::before {
  background: var(--warn-600);
}

.logs__item[data-tone='chain']::before {
  background: var(--tech-600, var(--brand-700));
}

.logs__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.logs__action {
  font-weight: 600;
  color: var(--ink-900);
}

.logs__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
  font-size: var(--fs-xs);
  color: var(--ink-600);
}

.logs__actor {
  color: var(--ink-700);
  font-weight: 500;
}

.logs__dot {
  color: var(--ink-400);
}

.logs__detail {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 6px;
  font-size: var(--fs-xs);
  color: var(--ink-600);
  overflow-wrap: anywhere;
}

.logs__pair {
  display: block;
}

.logs__more {
  margin-top: 8px;
  min-height: 36px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--brand-700);
  font-size: var(--fs-sm);
  font-weight: 600;
  text-decoration: underline;
}

@media (pointer: coarse) {
  .logs__more {
    min-height: 44px;
  }
}

.logdetail__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 12px;
  margin: 0 0 16px;
}

.logdetail__grid dt,
.logdetail__pairs dt {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.logdetail__grid dd,
.logdetail__pairs dd {
  margin: 2px 0 0;
  font-weight: 500;
  overflow-wrap: anywhere;
}

.logdetail__title {
  margin: 0 0 8px;
  font-size: var(--fs-base);
  font-weight: 600;
}

.logdetail__pairs {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 12px;
  border: 1px solid var(--line);
  border-radius: var(--r-md);
  background: var(--surface-2, var(--surface));
}
</style>
