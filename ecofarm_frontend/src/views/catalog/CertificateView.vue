<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import PagerBar from '@/components/common/PagerBar.vue'
import SortHeader from '@/components/common/SortHeader.vue'
import { useSortable } from '@/composables/useSortable'
import { useTablePage } from '@/composables/useTablePage'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { catalogService } from '@/api/services/catalog.service'
import { formatDate } from '@/api/types/batch'
import { useCertificateList, useSaveCertificateMutation } from '@/composables/useCertificates'
import {
  CERT_TYPE_LABELS,
  type Certificate,
  type CertificateInput,
  type CertificateQuery,
  type Greenhouse,
} from '@/api/types/catalog'

const params = ref<CertificateQuery>({})

const { items, hasMore, loading, error, load, loadMore } = useCertificateList(params)

// Sắp xếp 3 trạng thái + phân trang phía client.
const { sortKey, sortDir, toggle: toggleSort, sorted } = useSortable(() => items.value)
const pager = useTablePage(() => sorted.value, { initialSize: 20 })
const pageRows = pager.rows
const { save, isSaving, saveError, resetSaveError } = useSaveCertificateMutation()

const greenhouses = ref<Greenhouse[]>([])

onMounted(async () => {
  load()
  try {
    greenhouses.value = await catalogService.fetchAllGreenhouses()
  } catch {
    // Bỏ qua — danh sách nhà màng để trống, bảng vẫn hiển thị bình thường
  }
})

const showModal = ref(false)
const editing = ref<Certificate | null>(null)
const greenhouseFilter = ref('')
const expiringFilter = ref('')
const form = reactive({
  greenhouseId: '',
  certType: 'VIETGAP',
  certNo: '',
  validFrom: '',
  validTo: '',
  fileKey: '',
  active: true,
})

const certTypes = Object.entries(CERT_TYPE_LABELS)
const missingGreenhouseId = computed(() => {
  const id = editing.value?.greenhouseId
  return id != null && !greenhouses.value.some((item) => item.id === id) ? id : null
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
  if (days <= 30) return { variant: 'warning' as const, label: `Còn ${days} ngày` }
  return { variant: 'success' as const, label: `Còn ${days} ngày` }
}

const greenhouseLabel = (id: number | null): string => {
  if (id == null) return '—'
  const greenhouse = greenhouses.value.find((item) => item.id === id)
  return greenhouse ? `${greenhouse.code} — ${greenhouse.name}` : `#${id}`
}

const openCreate = () => {
  editing.value = null
  form.greenhouseId = ''
  form.certType = 'VIETGAP'
  form.certNo = ''
  form.validFrom = ''
  form.validTo = ''
  form.fileKey = ''
  form.active = true
  resetSaveError()
  showModal.value = true
}

const openEdit = (row: Certificate) => {
  editing.value = row
  form.greenhouseId = row.greenhouseId?.toString() ?? ''
  form.certType = row.certType
  form.certNo = row.certNo
  form.validFrom = row.validFrom ?? ''
  form.validTo = row.validTo ?? ''
  form.fileKey = row.fileKey ?? ''
  form.active = row.active
  resetSaveError()
  showModal.value = true
}

const submit = async () => {
  const payload: CertificateInput = {
    greenhouseId: form.greenhouseId === '' ? null : Number(form.greenhouseId),
    certType: form.certType,
    certNo: form.certNo.trim(),
    validFrom: form.validFrom,
    validTo: form.validTo,
    fileKey: form.fileKey.trim() || undefined,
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

watch(greenhouseFilter, () => {
  params.value = {
    ...params.value,
    greenhouseId: greenhouseFilter.value === '' ? undefined : Number(greenhouseFilter.value),
  }
  load()
})

watch(expiringFilter, () => {
  params.value = {
    ...params.value,
    expiringInDays: expiringFilter.value === '' ? undefined : Number(expiringFilter.value),
  }
  load()
})

const resetFilter = () => {
  greenhouseFilter.value = ''
  expiringFilter.value = ''
  params.value = {}
  load()
}
</script>

<template>
  <div>
    <PageHeader
      title="Quản lý chứng nhận"
      subtitle="VietGAP, GlobalGAP và Organic — theo dõi hiệu lực và cảnh báo gia hạn."
    >
      <template #actions>
        <BButton variant="primary" aria-label="+ Thêm chứng nhận" @click="openCreate">
          <FontAwesomeIcon icon="plus" aria-hidden="true" /> Thêm chứng nhận
        </BButton>
      </template>
    </PageHeader>

    <div class="ef-toolbar">
      <div class="ef-toolbar__field ef-toolbar__field--grow">
        <label class="ef-label" for="c-greenhouse">Nhà màng</label>
        <BFormSelect id="c-greenhouse" v-model="greenhouseFilter">
          <option value="">Tất cả nhà màng</option>
          <option v-for="item in greenhouses" :key="item.id" :value="String(item.id)">
            {{ item.code }} — {{ item.name }}
          </option>
        </BFormSelect>
      </div>
      <div class="ef-toolbar__field">
        <label class="ef-label" for="c-expiring">Thời hạn</label>
        <BFormSelect id="c-expiring" v-model="expiringFilter">
          <option value="">Tất cả thời hạn</option>
          <option value="30">Sắp hết hạn (30 ngày tới)</option>
          <option value="90">Sắp hết hạn (90 ngày tới)</option>
        </BFormSelect>
      </div>
      <div class="ef-toolbar__actions">
        <BButton variant="outline-secondary" @click="resetFilter">Đặt lại</BButton>
      </div>
    </div>

    <section class="ef-panel">
      <div class="ef-panel__head">
        <div>
          <h2 class="ef-panel__title">Hạn hiệu lực</h2>
          <p class="ef-panel__sub">Hệ thống cảnh báo khi chứng nhận còn dưới 30 ngày hiệu lực.</p>
        </div>
        <SoftBadge variant="muted" :label="`${items.length}${hasMore ? '+' : ''} chứng nhận`" :dot="false" />
      </div>

      <BAlert v-if="error" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được danh sách chứng nhận: {{ error }}</span>
        <BButton size="sm" variant="outline-danger" @click="load()">Thử lại</BButton>
      </BAlert>

      <div v-if="loading && items.length === 0" class="ef-panel__body">
        <div v-for="n in 4" :key="n" class="ef-skeleton mb-2" style="height: 38px" />
      </div>

      <div v-else-if="!error" class="ef-table-wrap">
        <table class="table">
          <thead>
            <tr>
              <SortHeader field="certificateNumber" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Số chứng nhận</SortHeader>
              <SortHeader field="certType" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Loại</SortHeader>
              <SortHeader field="greenhouseCode" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Nhà màng</SortHeader>
              <SortHeader field="validTo" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Hiệu lực</SortHeader>
              <th scope="col">Còn lại</th>
              <th scope="col">Tệp</th>
              <th scope="col" class="text-end">Thao tác</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="items.length === 0">
              <td colspan="7">
                <div class="ef-empty">
                  <span class="ef-empty__icon">
                    <FontAwesomeIcon icon="shield-halved" aria-hidden="true" />
                  </span>
                  <template v-if="greenhouseFilter || expiringFilter">
                    <p class="ef-empty__title">Không tìm thấy chứng nhận phù hợp</p>
                    <p class="ef-empty__text">Thử bộ lọc khác hoặc xoá bộ lọc.</p>
                    <BButton size="sm" variant="outline-secondary" @click="resetFilter">Xóa lọc</BButton>
                  </template>
                  <template v-else>
                    <p class="ef-empty__title">Chưa có chứng nhận nào</p>
                    <p class="ef-empty__text">Thêm chứng nhận VietGAP đầu tiên cho nhà màng.</p>
                  </template>
                </div>
              </td>
            </tr>
            <tr v-for="row in pageRows" :key="row.id">
              <td class="ef-cell-strong">{{ row.certNo }}</td>
              <td>
                <SoftBadge
                  variant="brand"
                  :label="CERT_TYPE_LABELS[row.certType] ?? row.certType"
                  :dot="false"
                />
              </td>
              <td>{{ greenhouseLabel(row.greenhouseId) }}</td>
              <td class="ef-nowrap text-body-secondary">
                {{ formatDate(row.validFrom) }} → {{ formatDate(row.validTo) }}
              </td>
              <td>
                <SoftBadge
                  :variant="expiryBadge(row.validTo).variant"
                  :label="expiryBadge(row.validTo).label"
                />
              </td>
              <td>
                <a
                  v-if="row.downloadUrl"
                  :href="row.downloadUrl"
                  target="_blank"
                  rel="noopener"
                  class="small fw-semibold text-decoration-none"
                >
                  Tải PDF
                </a>
                <span v-else class="small text-body-secondary text-break">
                  {{ row.fileKey ?? '—' }}
                </span>
              </td>
              <td class="ef-cell-actions">
                <BButton size="sm" variant="outline-primary" @click="openEdit(row)">Sửa</BButton>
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
        unit="chứng nhận"
        @update:page="pager.goTo"
        @update:size="(value: number) => (pager.size.value = value)"
        @load-more="loadMore"
      />
    </section>

    <BModal v-model="showModal" :title="editing ? 'Sửa chứng nhận' : 'Thêm chứng nhận'" centered>
      <BAlert v-if="saveError" :model-value="true" variant="danger" dismissible>
        {{ saveError }}
      </BAlert>
      <form class="d-flex flex-column gap-3" novalidate @submit.prevent="submit">
        <div>
          <label class="form-label" for="cert-greenhouse">Nhà màng</label>
          <BFormSelect id="cert-greenhouse" v-model="form.greenhouseId" required>
            <option value="" disabled>Chọn nhà màng</option>
            <option v-if="missingGreenhouseId != null" :value="String(missingGreenhouseId)">
              #{{ missingGreenhouseId }} — Nhà màng hiện tại (không có trong danh sách đang sử dụng)
            </option>
            <option v-for="item in greenhouses" :key="item.id" :value="String(item.id)">
              {{ item.code }} — {{ item.name }}
            </option>
          </BFormSelect>
        </div>
        <div>
          <label class="form-label" for="cert-type">Loại chứng nhận</label>
          <BFormSelect id="cert-type" v-model="form.certType">
            <option v-for="[value, label] in certTypes" :key="value" :value="value">{{ label }}</option>
          </BFormSelect>
        </div>
        <div>
          <label class="form-label" for="cert-no">Số chứng nhận</label>
          <BFormInput id="cert-no" v-model="form.certNo" required maxlength="64" placeholder="VD: VG-DL-2026-001" />
        </div>
        <div class="row g-3">
          <div class="col-6">
            <label class="form-label" for="cert-from">Ngày hiệu lực</label>
            <BFormInput id="cert-from" v-model="form.validFrom" type="date" required />
          </div>
          <div class="col-6">
            <label class="form-label" for="cert-to">Ngày hết hạn</label>
            <BFormInput id="cert-to" v-model="form.validTo" type="date" required />
          </div>
        </div>
        <div>
          <label class="form-label" for="cert-file">Tệp PDF</label>
          <BFormInput
            id="cert-file"
            v-model="form.fileKey"
            maxlength="255"
            placeholder="Khóa tệp PDF đã tải lên MinIO (nếu có)"
          />
          <p class="ef-help">Tải tệp lên MinIO trước, sau đó nhập khoá tệp (fileKey) vào đây.</p>
        </div>
        <div v-if="editing">
          <label class="form-label" for="cert-active">Trạng thái dữ liệu (is_active)</label>
          <BFormSelect id="cert-active" v-model="form.active" aria-describedby="cert-active-warning">
            <option :value="true">Đang sử dụng (true)</option>
            <option :value="false">Xóa mềm (false)</option>
          </BFormSelect>
          <p id="cert-active-warning" class="ef-help text-warning" role="note">
            Chọn Xóa mềm (false) sẽ ẩn chứng nhận khỏi danh sách đang sử dụng nhưng vẫn giữ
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
  </div>
</template>
