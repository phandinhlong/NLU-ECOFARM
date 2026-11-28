<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import PagerBar from '@/components/common/PagerBar.vue'
import SortHeader from '@/components/common/SortHeader.vue'
import { useSortable } from '@/composables/useSortable'
import { useTablePage } from '@/composables/useTablePage'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { useDeleteVarietyMutation, useSaveVarietyMutation, useVarietyList } from '@/composables/useVarieties'
import type { Variety, VarietyInput, VarietyQuery } from '@/api/types/catalog'

const params = ref<VarietyQuery>({})

const { items, hasMore, loading, error, load, loadMore } = useVarietyList(params)

// Sắp xếp 3 trạng thái + phân trang phía client.
const { sortKey, sortDir, toggle: toggleSort, sorted } = useSortable(() => items.value)
const pager = useTablePage(() => sorted.value, { initialSize: 20 })
const pageRows = pager.rows
const { save, isSaving, saveError, resetSaveError } = useSaveVarietyMutation()
const { remove, isDeleting, deleteError, resetDeleteError } = useDeleteVarietyMutation()

onMounted(load)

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
  params.value = { keyword: searchText.value.trim() || undefined }
  load()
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

    <div class="ef-toolbar">
      <div class="ef-toolbar__field ef-toolbar__field--grow">
        <label class="ef-label" for="v-search">Tìm kiếm</label>
        <BFormInput
          id="v-search"
          v-model="searchText"
          placeholder="Nhập mã hoặc tên giống"
          @keyup.enter="applyFilter"
        />
      </div>
      <div class="ef-toolbar__actions">
        <BButton variant="secondary" @click="applyFilter">Lọc dữ liệu</BButton>
        <BButton variant="outline-secondary" @click="resetFilter">Đặt lại</BButton>
      </div>
    </div>

    <section class="ef-panel">
      <div class="ef-panel__head">
        <div>
          <h2 class="ef-panel__title">Thông số kỹ thuật</h2>
          <p class="ef-panel__sub">Mã giống không thể đổi khi đã có lô tham chiếu.</p>
        </div>
        <SoftBadge variant="muted" :label="`${items.length}${hasMore ? '+' : ''} giống`" :dot="false" />
      </div>

      <BAlert v-if="error" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được danh sách giống: {{ error }}</span>
        <BButton size="sm" variant="outline-danger" @click="load()">Thử lại</BButton>
      </BAlert>

      <div v-if="loading && items.length === 0" class="ef-panel__body">
        <div v-for="n in 4" :key="n" class="ef-skeleton mb-2" style="height: 38px" />
      </div>

      <div v-else-if="!error" class="ef-table-wrap">
        <table class="table">
          <thead>
            <tr>
              <SortHeader field="code" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Mã</SortHeader>
              <SortHeader field="name" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Giống dưa</SortHeader>
              <SortHeader field="daysPollinationToHarvest" :sort-key="sortKey" :sort-dir="sortDir" class="text-end" numeric @toggle="toggleSort">Thụ phấn → thu hoạch</SortHeader>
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
                <div class="small text-body-secondary">ID #{{ row.id }} · phiên bản {{ row.version }}</div>
              </td>
              <td class="ef-cell-num">{{ formatDays(row.daysPollinationToHarvest) }}</td>
              <td class="ef-cell-num">
                <SoftBadge :variant="brixVariant(row.minBrix)" :label="formatBrix(row.minBrix)" />
              </td>
              <td class="ef-cell-num">{{ formatDays(row.minIsolationDays) }}</td>
              <td class="ef-cell-num">{{ row.batchCount ?? 0 }}</td>
              <td class="ef-cell-actions">
                <BButton size="sm" variant="outline-primary" @click="openEdit(row)">Sửa</BButton>
                <BButton
                  size="sm"
                  variant="outline-danger"
                  class="ms-1"
                  :disabled="row.batchCount > 0"
                  @click="openDelete(row)"
                >
                  Xóa
                </BButton>
              </td>
            </tr>
          </tbody>
        </table>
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
          <label class="form-label" for="v-active">Trạng thái dữ liệu (is_active)</label>
          <BFormSelect id="v-active" v-model="form.active" aria-describedby="v-active-warning">
            <option :value="true">Đang sử dụng (true)</option>
            <option :value="false">Xóa mềm (false)</option>
          </BFormSelect>
          <p id="v-active-warning" class="ef-help text-warning" role="note">
            Chọn Xóa mềm (false) sẽ ẩn giống dưa khỏi danh sách đang sử dụng nhưng vẫn giữ
            dữ liệu lịch sử đã liên kết.
          </p>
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
  </div>
</template>
