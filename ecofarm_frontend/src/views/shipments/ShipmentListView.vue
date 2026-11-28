<script setup lang="ts">
import { computed, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import PagerBar from '@/components/common/PagerBar.vue'
import SortHeader from '@/components/common/SortHeader.vue'
import { useSortable } from '@/composables/useSortable'
import { useTablePage } from '@/composables/useTablePage'
import ShipmentFormModal from '@/components/shipment/ShipmentFormModal.vue'
import { useUserStore } from '@/stores'
import {
  useCreateShipmentMutation,
  useShipmentBatchOptionsQuery,
  useShipmentTransitionMutation,
  useShipmentsQuery,
  useUpdateShipmentMutation,
} from '@/composables/useShipments'
import {
  formatShipmentTime,
  shipmentStatusMeta,
  SHIPMENT_STATUS_META,
  type Shipment,
  type ShipmentCreateInput,
  type ShipmentListParams,
  type ShipmentStatus,
  type ShipmentUpdateInput,
} from '@/api/types/shipment'

const userStore = useUserStore()
const roles = computed(() => userStore.user?.role ?? [])
const canCreate = computed(() =>
  roles.value.some((role) => ['ADMIN', 'ENGINEER', 'PACKER'].includes(role)),
)
const canCancel = computed(() =>
  roles.value.some((role) => ['ADMIN', 'ENGINEER'].includes(role)),
)

const batchFilter = ref<number | ''>('')
const statusFilter = ref<ShipmentStatus | ''>('')
const params = ref<ShipmentListParams>({})

const {
  data,
  isPending,
  isError,
  error,
  refetch,
  fetchNextPage,
  hasNextPage,
  isFetchingNextPage,
} = useShipmentsQuery(params)
const batchOptionsQuery = useShipmentBatchOptionsQuery()

const rows = computed<Shipment[]>(() => data.value?.pages.flatMap((page) => page.content) ?? [])

// Sắp xếp 3 trạng thái + phân trang phía client.
const { sortKey, sortDir, toggle: toggleSort, sorted } = useSortable(() => rows.value)
const pager = useTablePage(() => sorted.value, { initialSize: 20 })
const pageRows = pager.rows
const batchOptions = computed(() => batchOptionsQuery.data.value ?? [])
const statuses = Object.entries(SHIPMENT_STATUS_META) as [ShipmentStatus, { label: string }][]
const hasFilters = computed(() => Boolean(batchFilter.value || statusFilter.value))
const queryError = computed(() => (error.value as Error | null)?.message ?? 'Đã xảy ra lỗi.')

const applyFilter = () => {
  params.value = {
    batchId: batchFilter.value || undefined,
    status: statusFilter.value || undefined,
  }
}

const resetFilter = () => {
  batchFilter.value = ''
  statusFilter.value = ''
  applyFilter()
}

const createMutation = useCreateShipmentMutation()
const updateMutation = useUpdateShipmentMutation()
const transitionMutation = useShipmentTransitionMutation()

const showForm = ref(false)
const editing = ref<Shipment | null>(null)
const formError = ref<Error | null>(null)
const actionError = ref('')
const isFormPending = computed(
  () => createMutation.isPending.value || updateMutation.isPending.value,
)

const openCreate = () => {
  editing.value = null
  formError.value = null
  showForm.value = true
}

const openEdit = (row: Shipment) => {
  editing.value = row
  formError.value = null
  showForm.value = true
}

const saveShipment = (payload: {
  id?: number
  input: ShipmentCreateInput | ShipmentUpdateInput
}) => {
  formError.value = null
  const onSuccess = () => {
    showForm.value = false
  }
  if (payload.id) {
    updateMutation.mutate(
      { id: payload.id, input: payload.input as ShipmentUpdateInput },
      { onSuccess, onError: (err) => (formError.value = err) },
    )
    return
  }
  createMutation.mutate(payload.input as ShipmentCreateInput, {
    onSuccess,
    onError: (err) => (formError.value = err),
  })
}

const transition = (id: number, action: 'dispatch' | 'receive') => {
  actionError.value = ''
  transitionMutation.mutate(
    { id, action },
    { onError: (err) => (actionError.value = err.message) },
  )
}

const showCancelConfirm = ref(false)
const cancelTarget = ref<Shipment | null>(null)
const cancelError = ref('')

const askCancel = (row: Shipment) => {
  cancelTarget.value = row
  cancelError.value = ''
  showCancelConfirm.value = true
}

const confirmCancel = () => {
  if (!cancelTarget.value) return
  cancelError.value = ''
  transitionMutation.mutate(
    { id: cancelTarget.value.id, action: 'cancel' },
    {
      onSuccess: () => {
        showCancelConfirm.value = false
        cancelTarget.value = null
      },
      onError: (err) => (cancelError.value = err.message),
    },
  )
}
</script>

<template>
  <div>
    <PageHeader
      title="Quản lý phiếu xuất kho"
      subtitle="Lập phiếu, xuất kho và xác nhận hàng đi đến nơi tiêu thụ."
    >
      <template #actions>
        <BButton v-if="canCreate" variant="primary" @click="openCreate">
          <FontAwesomeIcon icon="plus" aria-hidden="true" />
          Tạo phiếu xuất kho
        </BButton>
      </template>
    </PageHeader>

    <div class="ef-toolbar">
      <div class="ef-toolbar__field">
        <label class="ef-label" for="shipment-batch-filter">Lô dưa</label>
        <BFormSelect id="shipment-batch-filter" v-model="batchFilter">
          <option value="">Tất cả lô</option>
          <option v-for="batch in batchOptions" :key="batch.id" :value="batch.id">
            {{ batch.batchCode }}
          </option>
        </BFormSelect>
      </div>
      <div class="ef-toolbar__field">
        <label class="ef-label" for="shipment-status-filter">Trạng thái</label>
        <BFormSelect id="shipment-status-filter" v-model="statusFilter">
          <option value="">Tất cả trạng thái</option>
          <option v-for="[value, meta] in statuses" :key="value" :value="value">
            {{ meta.label }}
          </option>
        </BFormSelect>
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
          <h2 class="ef-panel__title">Danh sách phiếu xuất kho</h2>
          <p class="ef-panel__sub">{{ rows.length }} phiếu đã tải</p>
        </div>
        <SoftBadge variant="muted" :label="`${rows.length} phiếu`" :dot="false" />
      </div>

      <BAlert v-if="actionError" variant="danger" dismissible @close="actionError = ''">
        {{ actionError }}
      </BAlert>

      <BAlert v-if="isError" variant="danger" class="m-4 mb-0">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được phiếu xuất kho: {{ queryError }}</span>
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
          {{ hasFilters ? 'Không tìm thấy phiếu phù hợp' : 'Chưa có phiếu xuất kho' }}
        </p>
        <p class="ef-empty__text">
          {{ hasFilters ? 'Thử đổi bộ lọc để xem các phiếu khác.' : 'Tạo phiếu đầu tiên cho lô đã kích hoạt.' }}
        </p>
      </div>

      <template v-else>
        <div class="ef-table-wrap d-none d-md-block">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Phiếu</th>
                <SortHeader field="batchCode" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Lô</SortHeader>
                <SortHeader field="destination" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Điểm đến</SortHeader>
                <SortHeader field="vehiclePlate" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Biển số xe</SortHeader>
                <SortHeader field="status" :sort-key="sortKey" :sort-dir="sortDir" @toggle="toggleSort">Trạng thái</SortHeader>
                <SortHeader field="exportedAt" :sort-key="sortKey" :sort-dir="sortDir" numeric @toggle="toggleSort">Ngày xuất</SortHeader>
                <th scope="col" class="text-end">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in pageRows" :key="row.id">
                <td class="fw-semibold">#{{ row.id }}</td>
                <td>
                  {{ row.batchCode }}
                  <div class="small text-body-secondary">{{ row.greenhouseName }}</div>
                </td>
                <td>{{ row.destination }}</td>
                <td class="ef-nowrap">{{ row.vehiclePlate }}</td>
                <td>
                  <SoftBadge
                    :variant="shipmentStatusMeta(row.status).tone"
                    :label="shipmentStatusMeta(row.status).label"
                  />
                </td>
                <td class="ef-nowrap">{{ formatShipmentTime(row.shippedAt) }}</td>
                <td>
                  <div class="d-flex justify-content-end gap-1 flex-wrap">
                    <BButton
                      v-if="canCreate && row.status === 'PENDING'"
                      size="sm"
                      variant="outline-secondary"
                      @click="openEdit(row)"
                    >
                      Sửa
                    </BButton>
                    <BButton
                      v-if="canCreate && row.status === 'PENDING'"
                      size="sm"
                      variant="outline-primary"
                      :disabled="transitionMutation.isPending.value"
                      @click="transition(row.id, 'dispatch')"
                    >
                      Xuất kho
                    </BButton>
                    <BButton
                      v-if="canCreate && row.status === 'SHIPPED'"
                      size="sm"
                      variant="outline-success"
                      :disabled="transitionMutation.isPending.value"
                      @click="transition(row.id, 'receive')"
                    >
                      Xác nhận nhận hàng
                    </BButton>
                    <BButton
                      v-if="canCancel && (row.status === 'PENDING' || row.status === 'SHIPPED')"
                      size="sm"
                      variant="outline-danger"
                      :disabled="transitionMutation.isPending.value"
                      @click="askCancel(row)"
                    >
                      Huỷ
                    </BButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="d-md-none">
          <div v-for="row in pageRows" :key="row.id" class="ef-mcard">
            <div class="ef-mcard__head">
              <div class="ef-mcard__id">
                <span class="ef-mcard__code">Phiếu #{{ row.id }}</span>
                <span class="ef-mcard__sub">{{ row.batchCode }} · {{ row.destination }}</span>
              </div>
              <SoftBadge
                :variant="shipmentStatusMeta(row.status).tone"
                :label="shipmentStatusMeta(row.status).label"
              />
            </div>
            <dl class="ef-mcard__meta">
              <div>
                <dt>Biển số xe</dt>
                <dd>{{ row.vehiclePlate }}</dd>
              </div>
              <div>
                <dt>Ngày xuất</dt>
                <dd>{{ formatShipmentTime(row.shippedAt) }}</dd>
              </div>
            </dl>
            <div class="d-flex gap-2 flex-wrap">
              <BButton
                v-if="canCreate && row.status === 'PENDING'"
                size="sm"
                variant="outline-primary"
                @click="transition(row.id, 'dispatch')"
              >
                Xuất kho
              </BButton>
              <BButton
                v-if="canCreate && row.status === 'SHIPPED'"
                size="sm"
                variant="outline-success"
                @click="transition(row.id, 'receive')"
              >
                Xác nhận nhận hàng
              </BButton>
              <BButton
                v-if="canCancel && (row.status === 'PENDING' || row.status === 'SHIPPED')"
                size="sm"
                variant="outline-danger"
                @click="askCancel(row)"
              >
                Huỷ
              </BButton>
            </div>
          </div>
        </div>
      </template>

      <PagerBar
        :page="pager.page.value"
        :size="pager.size.value"
        :total="pager.total.value"
        :has-more="hasNextPage"
        :loading="isFetchingNextPage"
        unit="phiếu xuất"
        @update:page="pager.goTo"
        @update:size="(value: number) => (pager.size.value = value)"
        @load-more="fetchNextPage()"
      />
    </section>

    <ShipmentFormModal
      v-model="showForm"
      :shipment="editing"
      :batch-options="batchOptions"
      :is-pending="isFormPending"
      :error="formError"
      @save="saveShipment"
    />

    <BModal v-model="showCancelConfirm" title="Huỷ phiếu xuất kho" centered>
      <BAlert v-if="cancelError" variant="danger">{{ cancelError }}</BAlert>

      <p class="mb-2">
        Huỷ phiếu <strong>#{{ cancelTarget?.id }}</strong> của lô
        <strong>{{ cancelTarget?.batchCode }}</strong>?
      </p>
      <p class="ef-help mb-0">
        Điểm đến: {{ cancelTarget?.destination }} · Xe: {{ cancelTarget?.vehiclePlate }}.
        Nếu đây là phiếu cuối của lô đã xuất, lô sẽ trở về trạng thái ACTIVE.
      </p>

      <template #footer>
        <BButton
          variant="outline-secondary"
          :disabled="transitionMutation.isPending.value"
          @click="showCancelConfirm = false"
        >
          Không huỷ
        </BButton>
        <BButton
          variant="danger"
          :disabled="transitionMutation.isPending.value"
          @click="confirmCancel"
        >
          {{ transitionMutation.isPending.value ? 'Đang huỷ...' : 'Huỷ phiếu' }}
        </BButton>
      </template>
    </BModal>
  </div>
</template>
