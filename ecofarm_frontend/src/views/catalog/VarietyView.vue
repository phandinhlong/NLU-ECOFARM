<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import EfFilterPanel from '@/components/common/EfFilterPanel.vue'
import EfSelect from '@/components/common/EfSelect.vue'
import PageHeader from '@/components/common/PageHeader.vue'
import EfFocusStrip from '@/components/common/EfFocusStrip.vue'
import { useDebounced } from '@/composables/useDebounced'
import PagerBar from '@/components/common/PagerBar.vue'
import SortHeader from '@/components/common/SortHeader.vue'
import { useSortable } from '@/composables/useSortable'
import { useTablePage } from '@/composables/useTablePage'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { useDeleteVarietyMutation, useSaveVarietyMutation, useVarietyList } from '@/composables/useVarieties'
import { useVarietyCountQuery } from '@/composables/useListCounts'
import type { Variety, VarietyInput, VarietyQuery } from '@/api/types/catalog'

const params = ref<VarietyQuery>({})

const { items, hasMore, loading, error, load, loadMore } = useVarietyList(params)

// Sắp xếp 3 trạng thái + phân trang phía client.
/** Lọc theo trạng thái sử dụng — API chỉ hỗ trợ từ khoá nên lọc tại client. */
const activeFilter = ref<'' | 'true' | 'false'>('')

const statusFilterItems = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'true', label: 'Đang sử dụng' },
  { value: 'false', label: 'Đã ẩn' },
]
const activeItems = [
  { value: true, label: 'Đang sử dụng' },
  { value: false, label: 'Đã xóa' },
]

const filteredItems = computed(() => {
  if (!activeFilter.value) return items.value
  const want = activeFilter.value === 'true'
  return items.value.filter((v) => Boolean(v.active) === want)
})

const { sortKey, sortDir, toggle: toggleSort, sorted } = useSortable(() => filteredItems.value)
const pager = useTablePage(() => sorted.value, { initialSize: 10 })
const pageRows = pager.rows
const { save, isSaving, saveError, resetSaveError } = useSaveVarietyMutation()
const { remove, isDeleting, deleteError, resetDeleteError } = useDeleteVarietyMutation()

onMounted(load)

/* Điểm nhắn: bao nhiêu giống đang được dùng thật (có lô tham chiếu). */
/* Số lớn của dải = tổng giống trên toàn hệ thống (đếm ở server); dòng phụ cho biết
   trong trang đang mở có bao nhiêu giống đang được lô sử dụng. */
const { data: varietyTotal } = useVarietyCountQuery()
const focus = computed(() => {
  const list = items.value ?? []
  return {
    total: list.length,
    inUse: list.filter((v) => v.batchCount > 0).length,
    active: list.filter((v) => v.active).length,
    hidden: list.filter((v) => !v.active).length,
  }
})

const showModal = ref(false)
const editing = ref<Variety | null>(null)
const showDeleteModal = ref(false)
const deleteTarget = ref<Variety | null>(null)
const searchText = ref('')
const form = reactive({
  code: '',
  name: '',
  daysPollinationToHarvest: '',
  minBrix: '',
  minIsolationDays: '',
  active: true,
})

const isCodeLocked = computed(() => editing.value != null && editing.value.batchCount > 0)

const resetForm = () => {
  form.code = ''
  form.name = ''
  form.daysPollinationToHarvest = ''
  form.minBrix = ''
  form.minIsolationDays = ''
  form.active = true
}

const openCreate = () => {
  editing.value = null
  resetForm()
  resetSaveError()
  showModal.value = true
}

const openEdit = (row: Variety) => {
  editing.value = row
  form.code = row.code
  form.name = row.name
  form.daysPollinationToHarvest = row.daysPollinationToHarvest?.toString() ?? ''
  form.minBrix = row.minBrix?.toString() ?? ''
  form.minIsolationDays = row.minIsolationDays?.toString() ?? ''
  form.active = row.active
  resetSaveError()
  showModal.value = true
}

const toNumberOrNull = (value: string) => (value === '' ? null : Number(value))

const submit = async () => {
  const payload: VarietyInput = {
    code: form.code.trim(),
    name: form.name.trim(),
    daysPollinationToHarvest: toNumberOrNull(form.daysPollinationToHarvest),
    minBrix: toNumberOrNull(form.minBrix),
    minIsolationDays: toNumberOrNull(form.minIsolationDays),
  }
  if (editing.value) {
    payload.active = form.active
    payload.version = editing.value.version
  }
  try {
    await save({ id: editing.value?.id, data: payload })
    showModal.value = false
    await load()
  } catch {
    // Lỗi đã được gán vào saveError để hiển thị trong modal
  }
}

const applyFilter = () => {
  const next = searchText.value.trim() || undefined
  if (next === params.value.keyword) return
  params.value = { keyword: next }
  load()
}

/** Lọc tự động khi ngừng gõ — bỏ nút "Lọc dữ liệu". */
const debouncedSearch = useDebounced(searchText, 300)
watch(debouncedSearch, applyFilter)

const hasFilters = computed(() => Boolean(searchText.value.trim() || activeFilter.value))

/** Giống đã có lô tham chiếu không xóa được — cho ngừng dùng (active = false). */
const stopTarget = ref<Variety | null>(null)
const showStopModal = ref(false)
const stopError = ref<string | null>(null)

const openStop = (row: Variety) => {
  stopTarget.value = row
  stopError.value = null
  showStopModal.value = true
}

const confirmStop = async () => {
  const row = stopTarget.value
  if (!row) return
  try {
    await save({
      id: row.id,
      data: {
        code: row.code,
        name: row.name,
        daysPollinationToHarvest: row.daysPollinationToHarvest,
        minBrix: row.minBrix,
        minIsolationDays: row.minIsolationDays,
        active: false,
        version: row.version,
      },
    })
    showStopModal.value = false
    stopTarget.value = null
    await load()
  } catch (err) {
    stopError.value = err instanceof Error ? err.message : 'Không ngừng dùng được giống này.'
  }
}

const openDelete = (row: Variety) => {
  deleteTarget.value = row
  resetDeleteError()
  showDeleteModal.value = true
}

const confirmRemove = async () => {
  if (!deleteTarget.value) return
  try {
    await remove(deleteTarget.value.id)
    showDeleteModal.value = false
    deleteTarget.value = null
    await load()
  } catch {
    // Lỗi đã được gán vào deleteError để hiển thị trong modal
  }
}

const resetFilter = () => {
  searchText.value = ''
  activeFilter.value = ''
  params.value = {}
  load()
}

const formatDays = (value: number | null) => (value == null ? '—' : `${value} ngày`)
const formatBrix = (value: number | null) => (value == null ? '—' : `${value} °Bx`)

const brixVariant = (value: number | null): 'success' | 'warning' | 'muted' => {
  if (value == null) return 'muted'
  if (value >= 10) return 'success'
  return 'warning'
}
</script>

<template>
  <div>
    <PageHeader
      title="Quản lý giống dưa"
      subtitle="Thời gian sinh trưởng, ngưỡng Brix và thời gian cách ly của từng giống."
    >
      <template #actions>
        <BButton variant="primary" aria-label="+ Thêm giống" @click="openCreate">
          <FontAwesomeIcon icon="plus" aria-hidden="true" /> Thêm giống
        </BButton>
      </template>
    </PageHeader>

    <EfFocusStrip
      lead-label="Giống dưa (toàn hệ thống)"
      :lead-value="varietyTotal ?? focus.total"
      :lead-hint="typeof varietyTotal === 'number'
        ? `Trong trang này: ${focus.inUse}/${focus.total} giống đang có lô canh tác.`
        : `${focus.inUse}/${focus.total} giống đã tải đang có lô canh tác.`"
      tone="agri"
      :items="[
        { label: 'Đang sử dụng', value: focus.active, tone: 'ok' },
        { label: 'Đã ẩn', value: focus.hidden, tone: 'muted' },
        { label: 'Tổng đã tải', value: focus.total },
      ]"
    />

    <EfFilterPanel :active="hasFilters" @reset="resetFilter">
      <div class="ef-toolbar">
        <div class="ef-toolbar__field ef-toolbar__field--grow">
          <label class="ef-label" for="v-search">Tìm kiếm</label>
          <BFormInput
            id="v-search"
            v-model="searchText"
            placeholder="Nhập mã hoặc tên giống"
          />
        </div>
        <div class="ef-toolbar__field">
          <span class="ef-label d-block">Trạng thái</span>
          <EfSelect
            id="v-status-filter"
            v-model="activeFilter"
            label="trạng thái"
            placeholder="Tất cả trạng thái"
            :searchable="false"
            :options="statusFilterItems"
          />
        </div>
        <div v-if="hasFilters" class="ef-toolbar__actions">
          <BButton variant="outline-secondary" @click="resetFilter">
            <FontAwesomeIcon icon="arrow-rotate-left" aria-hidden="true" /> Đặt lại
          </BButton>
        </div>
      </div>
    </EfFilterPanel>

    <section class="ef-panel">
      <BAlert v-if="error" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được danh sách giống: {{ error }}</span>
        <BButton size="sm" variant="outline-secondary" @click="load()">Thử lại</BButton>
      </BAlert>

      <div v-if="loading && items.length === 0" class="ef-panel__body">
        <div v-for="n in 4" :key="n" class="ef-skeleton mb-2" style="height: 38px" />
      </div>

      <div v-else-if="!error" class="ef-table-wrap d-none d-xl-block">
        <table class="table">
          <thead>
            <tr>
              <SortHeader
                field="code"
                :sort-key="sortKey"
                :sort-dir="sortDir"
                hint="Mã giống không thể đổi khi đã có lô tham chiếu."
                @toggle="toggleSort"
              >Mã</SortHeader>
              <SortHeader field="name" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Giống dưa</SortHeader>
              <SortHeader field="daysPollinationToHarvest" :sort-key="sortKey" :sort-dir="sortDir" class="text-end ef-nowrap" numeric @toggle="toggleSort">Thu hoạch sau thụ phấn</SortHeader>
              <SortHeader field="minBrix" :sort-key="sortKey" :sort-dir="sortDir" class="text-end" numeric @toggle="toggleSort">Brix tối thiểu</SortHeader>
              <SortHeader field="minIsolationDays" :sort-key="sortKey" :sort-dir="sortDir" class="text-end" numeric @toggle="toggleSort">Cách ly</SortHeader>
              <SortHeader field="batchCount" :sort-key="sortKey" :sort-dir="sortDir" class="text-end" numeric @toggle="toggleSort">Số lô</SortHeader>
              <th scope="col" class="text-end">Thao tác</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="items.length === 0">
              <td colspan="7">
                <div class="ef-empty">
                  <span class="ef-empty__icon">
                    <FontAwesomeIcon icon="seedling" aria-hidden="true" />
                  </span>
                  <template v-if="params.keyword">
                    <p class="ef-empty__title">Không tìm thấy giống dưa phù hợp</p>
                    <p class="ef-empty__text">Thử từ khoá khác hoặc xoá bộ lọc.</p>
                    <BButton size="sm" variant="outline-secondary" @click="resetFilter">Xóa lọc</BButton>
                  </template>
                  <template v-else>
                    <p class="ef-empty__title">Chưa có giống dưa nào</p>
                    <p class="ef-empty__text">Thêm giống đầu tiên để tạo lô canh tác.</p>
                  </template>
                </div>
              </td>
            </tr>
            <tr v-for="row in pageRows" :key="row.id">
              <td class="ef-cell-strong">{{ row.code }}</td>
              <td>
                <div class="fw-semibold">{{ row.name }}</div>
              </td>
              <td class="ef-cell-num">{{ formatDays(row.daysPollinationToHarvest) }}</td>
              <td class="ef-cell-num">
                <SoftBadge :variant="brixVariant(row.minBrix)" :label="formatBrix(row.minBrix)" />
              </td>
              <td class="ef-cell-num">{{ formatDays(row.minIsolationDays) }}</td>
              <td class="ef-cell-num">{{ row.batchCount ?? 0 }}</td>
              <td class="ef-cell-actions">
                <BButton size="sm" variant="outline-primary" @click="openEdit(row)">Sửa</BButton>
                <!-- Giống đang được lô dùng thì không xóa cứng được, nhưng vẫn phải có
                     một thao tác mạnh MÀU ĐỎ để ngừng dùng; trước đây nút Xóa bị disable
                     nên bảng trông như không có thao tác xóa nào. -->
                <BButton
                  v-if="row.batchCount > 0"
                  size="sm"
                  variant="outline-danger"
                  class="ms-1"
                  :title="`Đang có ${row.batchCount} lô dùng giống này — chỉ có thể ngừng dùng`"
                  @click="openStop(row)"
                >
                  Ngừng dùng
                </BButton>
                <BButton
                  v-else
                  size="sm"
                  variant="outline-danger"
                  class="ms-1"
                  title="Xóa giống dưa này"
                  @click="openDelete(row)"
                >
                  Xóa
                </BButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- Điện thoại: bảng 7 cột rộng 602px, không nhét vừa màn 360–390px. -->
      <div v-if="!error && pageRows.length" class="d-xl-none">
        <article v-for="row in pageRows" :key="`m-${row.id}`" class="ef-mcard">
          <div class="ef-mcard__head">
            <div class="ef-mcard__id">
              <span class="ef-mcard__code">{{ row.code }}</span>
              <span class="ef-mcard__sub">{{ row.name }}</span>
            </div>
            <SoftBadge :variant="brixVariant(row.minBrix)" :label="formatBrix(row.minBrix)" />
          </div>

          <dl class="ef-mcard__meta">
            <div>
              <dt>Thu hoạch sau thụ phấn</dt>
              <dd>{{ formatDays(row.daysPollinationToHarvest) }}</dd>
            </div>
            <div>
              <dt>Cách ly</dt>
              <dd>{{ formatDays(row.minIsolationDays) }}</dd>
            </div>
            <div>
              <dt>Số lô đang dùng</dt>
              <dd>{{ row.batchCount ?? 0 }}</dd>
            </div>
          </dl>

          <div class="ef-mcard__actions">
            <BButton size="sm" variant="outline-primary" @click="openEdit(row)">Sửa</BButton>
            <BButton
              v-if="row.batchCount > 0"
              size="sm"
              variant="outline-danger"
              @click="openStop(row)"
            >
              Ngừng dùng
            </BButton>
            <BButton v-else size="sm" variant="outline-danger" @click="openDelete(row)">Xóa</BButton>
          </div>
        </article>
      </div>

      <PagerBar
        :page="pager.page.value"
        :size="pager.size.value"
        :total="pager.total.value"
        :has-more="hasMore"
        :loading="loading"
        unit="giống"
        @update:page="pager.goTo"
        @update:size="(value: number) => (pager.size.value = value)"
        @load-more="loadMore"
      />
    </section>

    <BModal v-model="showModal" :title="editing ? 'Sửa giống dưa' : 'Thêm giống dưa'" centered>
      <BAlert v-if="saveError" :model-value="true" variant="danger" dismissible>
        {{ saveError }}
      </BAlert>
      <form class="d-flex flex-column gap-3" novalidate @submit.prevent="submit">
        <div>
          <label class="form-label" for="v-code">Mã giống</label>
          <BFormInput id="v-code" v-model="form.code" required maxlength="32" :disabled="isCodeLocked" />
          <p v-if="isCodeLocked" class="ef-help">
            Không thể đổi mã khi giống đã có lô tham chiếu.
          </p>
        </div>
        <div>
          <label class="form-label" for="v-name">Tên giống</label>
          <BFormInput id="v-name" v-model="form.name" required maxlength="128" />
        </div>
        <div class="row g-3">
          <div class="col-6">
            <label class="form-label" for="v-days">Ngày thụ phấn → thu hoạch</label>
            <BFormInput id="v-days" v-model="form.daysPollinationToHarvest" type="number" min="1" max="365" />
          </div>
          <div class="col-6">
            <label class="form-label" for="v-isolation">Ngày cách ly tối thiểu</label>
            <BFormInput id="v-isolation" v-model="form.minIsolationDays" type="number" min="0" max="365" />
          </div>
        </div>
        <div>
          <label class="form-label" for="v-brix">Ngưỡng Brix tối thiểu (°Bx)</label>
          <BFormInput id="v-brix" v-model="form.minBrix" type="number" step="0.1" min="0" max="30" />
        </div>
        <div v-if="editing">
          <span class="form-label d-block">Trạng thái</span>
          <EfSelect
            id="v-active"
            v-model="form.active"
            label="trạng thái"
            :searchable="false"
            :options="activeItems"
          />
        </div>
      </form>
      <template #footer>
        <BButton variant="outline-secondary" :disabled="isSaving" @click="showModal = false">
          Hủy
        </BButton>
        <BButton variant="primary" :disabled="isSaving" @click="submit">
          {{ isSaving ? 'Đang lưu...' : 'Lưu' }}
        </BButton>
      </template>
    </BModal>

    <BModal v-model="showDeleteModal" title="Xóa giống dưa" centered>
      <BAlert v-if="deleteError" variant="danger" dismissible>
        {{ deleteError }}
      </BAlert>
      <p class="mb-0">
        Bạn có chắc muốn xóa giống <strong>{{ deleteTarget?.code }}</strong> —
        {{ deleteTarget?.name }}?
      </p>
      <template #footer>
        <BButton variant="outline-secondary" :disabled="isDeleting" @click="showDeleteModal = false">
          Hủy
        </BButton>
        <BButton variant="danger" :disabled="isDeleting" @click="confirmRemove">
          {{ isDeleting ? 'Đang xóa...' : 'Xóa' }}
        </BButton>
      </template>
    </BModal>

    <BModal v-model="showStopModal" title="Ngừng dùng giống dưa" centered>
      <BAlert v-if="stopError" variant="danger" dismissible>{{ stopError }}</BAlert>
      <p class="mb-2">
        Giống <strong>{{ stopTarget?.code }}</strong> — {{ stopTarget?.name }} đang được
        <strong>{{ stopTarget?.batchCount }}</strong> lô sử dụng nên không thể xóa.
      </p>
      <p class="mb-0 text-body-secondary">
        Chuyển sang <strong>ngừng dùng</strong> để giống không còn xuất hiện khi tạo lô mới.
        Các lô đã có vẫn giữ nguyên lịch sử.
      </p>
      <template #footer>
        <BButton variant="outline-secondary" :disabled="isSaving" @click="showStopModal = false">
          Hủy
        </BButton>
        <BButton variant="danger" :disabled="isSaving" @click="confirmStop">
          {{ isSaving ? 'Đang lưu...' : 'Ngừng dùng' }}
        </BButton>
      </template>
    </BModal>
  </div>
</template>
