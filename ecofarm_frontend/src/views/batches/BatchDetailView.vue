<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SoftBadge from '@/components/common/SoftBadge.vue'
import StageRail from '@/components/common/StageRail.vue'
import TaskList from '@/components/batch/TaskList.vue'
import EventTimeline from '@/components/batch/EventTimeline.vue'
import { useBatchQuery, useDeleteBatchMutation, useUpdateBatchMutation } from '@/composables/useBatches'
import { useBatchShipmentsQuery } from '@/composables/useShipments'
import { useAssignedWorkersStore, useUserStore, useWorkerLookupStore } from '@/stores'
import {
  ALLOWED_NEXT,
  STATUS_META,
  formatDate,
  type BatchStatus,
  type Problem,
  type WorkerSummary,
} from '@/api/types/batch'
import { formatShipmentTime, shipmentStatusMeta } from '@/api/types/shipment'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const assignedStore = useAssignedWorkersStore()
const workerStore = useWorkerLookupStore()

const id = computed(() => Number(route.params.id) || 0)
const { data, isLoading, isError, error, refetch } = useBatchQuery(id)

const assigned = computed(() => assignedStore.workers)

const roles = computed(() => userStore.user?.role ?? [])
const isEngineer = computed(() => roles.value.includes('ENGINEER'))
const isFarmer = computed(() => roles.value.includes('FARMER'))
const isAdmin = computed(() => roles.value.includes('ADMIN'))
const canManage = computed(() => isEngineer.value)
const canViewShipments = computed(
  () =>
    isAdmin.value ||
    isEngineer.value ||
    roles.value.includes('PACKER') ||
    roles.value.includes('QUALITY_CONTROL'),
)
const { data: batchShipments } = useBatchShipmentsQuery(id, () => canViewShipments.value)

const problem = computed(() => error.value as (Error & { status?: number } & Partial<Problem>) | null)
const errorStatus = computed(() => problem.value?.status ?? 0)
const locked = computed(() => data.value?.locked ?? false)
const statusMeta = computed(() => (data.value ? STATUS_META[data.value.status] : null))
const nextStatuses = computed<BatchStatus[]>(() =>
  data.value ? (ALLOWED_NEXT[data.value.status] ?? []) : [],
)

const logOpen = ref(true)
const tasksOpen = ref(true)
const showAdd = ref(false)
const addSelected = ref<number[]>([])
const addError = ref('')
const addPending = ref(false)
const removePending = ref(false)
const workerOptions = computed(() => workerStore.workers)

onMounted(() => {
  if (id.value) assignedStore.load(id.value)
})

watch(id, (value) => {
  if (value) assignedStore.load(value)
})

const openAdd = () => {
  addSelected.value = []
  addError.value = ''
  showAdd.value = true
  workerStore.load()
}

const saveAdd = async () => {
  if (!data.value || addSelected.value.length === 0) return
  addError.value = ''
  addPending.value = true
  try {
    await assignedStore.add(addSelected.value)
    showAdd.value = false
    addSelected.value = []
  } catch (err) {
    addError.value = (err as Problem)?.message || 'Không phân công được. Vui lòng thử lại.'
  } finally {
    addPending.value = false
  }
}

const removeWorker = async (worker: WorkerSummary) => {
  if (!data.value) return
  removePending.value = true
  try {
    await assignedStore.remove(worker.id)
  } finally {
    removePending.value = false
  }
}

const showRemove = ref(false)
const removeTarget = ref<WorkerSummary | null>(null)
const taskListRef = ref<{ openCreate: () => void } | null>(null)

const askRemove = (worker: WorkerSummary) => {
  removeTarget.value = worker
  showRemove.value = true
}

const confirmRemove = async () => {
  if (!removeTarget.value) return
  await removeWorker(removeTarget.value)
  showRemove.value = false
  removeTarget.value = null
}

const showEdit = ref(false)
const editSowDate = ref('')
const editError = ref('')
const showDelete = ref(false)
const deleteError = ref('')
const updateMutation = useUpdateBatchMutation(id)
const deleteMutation = useDeleteBatchMutation()

const openEdit = () => {
  editSowDate.value = data.value?.sowDate?.slice(0, 10) ?? ''
  editError.value = ''
  showEdit.value = true
}

const submitEdit = () => {
  if (!data.value) return
  editError.value = ''
  updateMutation.mutate(
    { sowDate: editSowDate.value, version: data.value.version },
    {
      onSuccess: () => (showEdit.value = false),
      onError: (err) => (editError.value = (err as Problem)?.message || 'Cập nhật thất bại.'),
    },
  )
}

const confirmDelete = () => {
  if (!data.value) return
  deleteError.value = ''
  deleteMutation.mutate(data.value.id, {
    onSuccess: () => router.push({ name: 'batches' }),
    onError: (err) => (deleteError.value = (err as Problem)?.message || 'Xóa thất bại.'),
  })
}
</script>

<template>
  <div>
    <RouterLink :to="{ name: 'batches' }" class="ef-breadcrumb text-decoration-none">
      <FontAwesomeIcon icon="arrow-left" aria-hidden="true" />
      <span>Danh sách lô</span>
    </RouterLink>

    <div v-if="isLoading" class="ef-stack">
      <div class="ef-skeleton" style="height: 28px; width: 240px" />
      <div class="ef-skeleton" style="height: 120px" />
      <div class="ef-skeleton" style="height: 240px" />
    </div>

    <template v-else-if="isError">
      <div v-if="errorStatus === 403" class="ef-empty">
        <span class="ef-empty__icon"><FontAwesomeIcon icon="lock" aria-hidden="true" /></span>
        <p class="ef-empty__title">Bạn không có quyền xem lô này</p>
        <RouterLink :to="{ name: 'batches' }" class="small">Quay lại danh sách lô</RouterLink>
      </div>
      <div v-else-if="errorStatus === 404" class="ef-empty">
        <span class="ef-empty__icon"><FontAwesomeIcon icon="inbox" aria-hidden="true" /></span>
        <p class="ef-empty__title">Không tìm thấy lô</p>
        <RouterLink :to="{ name: 'batches' }" class="small">Quay lại danh sách lô</RouterLink>
      </div>
      <BAlert v-else variant="danger">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span class="flex-grow-1">Không tải được lô: {{ problem?.message }}</span>
        <BButton size="sm" variant="outline-danger" @click="refetch()">Thử lại</BButton>
      </BAlert>
    </template>

    <template v-else-if="data">
      <header class="ef-page-head align-items-start">
        <div class="ef-page-head__text">
          <div class="d-flex flex-wrap align-items-center gap-2">
            <h1 class="ef-page-title">{{ data.batchCode }}</h1>
            <SoftBadge v-if="statusMeta" :variant="statusMeta.tone" :label="statusMeta.label" />
          </div>
          <p class="ef-page-sub">
            {{ data.varietyName }} · {{ data.greenhouseCode }} — {{ data.greenhouseName }}
          </p>
        </div>

        <div v-if="isEngineer" class="ef-page-actions">
          <BButton v-if="!locked" size="sm" variant="outline-secondary" @click="openEdit">
            <FontAwesomeIcon icon="pen-to-square" aria-hidden="true" /> Sửa lô
          </BButton>
          <BButton
            v-if="data.status === 'DRAFT'"
            size="sm"
            variant="outline-danger"
            @click="showDelete = true"
          >
            <FontAwesomeIcon icon="trash-can" aria-hidden="true" /> Xóa lô
          </BButton>
        </div>
      </header>

      <div class="ef-panel mb-4">
        <div class="ef-panel__body py-4">
          <StageRail :status="data.status" labels size="lg" />
        </div>
      </div>

      <BAlert v-if="data.status === 'ANCHOR_FAILED'" variant="danger" class="mb-3">
        <FontAwesomeIcon icon="triangle-exclamation" aria-hidden="true" />
        <span class="fw-semibold">Neo blockchain lỗi.</span>
        <span class="flex-grow-1">Dữ liệu lô chưa được ghi nhận trên chuỗi.</span>
        <BButton v-if="isAdmin" size="sm" variant="outline-danger" disabled>Thử lại</BButton>
      </BAlert>
      <BAlert v-else-if="data.status === 'RECALLED'" variant="danger" class="mb-3">
        <FontAwesomeIcon icon="ban" aria-hidden="true" />
        <span class="fw-semibold">Lô đã bị thu hồi.</span>
      </BAlert>
      <BAlert v-else-if="locked" variant="warning" class="mb-3">
        <FontAwesomeIcon icon="lock" aria-hidden="true" />
        <span class="flex-grow-1">
          Lô đã khóa dữ liệu. Không thể thêm hoặc sửa nhật ký canh tác.
        </span>
      </BAlert>

      <section class="ef-panel mb-4">
        <div class="ef-panel__head">
          <h2 class="ef-panel__title">Thông tin lô</h2>
          <SoftBadge
            v-if="locked"
            variant="muted"
            label="Đã khóa"
            :dot="false"
          />
        </div>
        <div class="ef-panel__body">
          <div class="ef-meta">
            <div>
              <div class="ef-meta__label">Nhà màng</div>
              <div class="ef-meta__value">{{ data.greenhouseCode }}</div>
            </div>
            <div>
              <div class="ef-meta__label">Giống dưa</div>
              <div class="ef-meta__value">{{ data.varietyName }}</div>
            </div>
            <div>
              <div class="ef-meta__label">Ngày xuống giống</div>
              <div class="ef-meta__value">{{ formatDate(data.sowDate) }}</div>
            </div>
            <div>
              <div class="ef-meta__label">Ngày thụ phấn</div>
              <div class="ef-meta__value">{{ formatDate(data.pollinationDate) }}</div>
            </div>
            <div>
              <div class="ef-meta__label">Thu hoạch dự kiến</div>
              <div class="ef-meta__value">{{ formatDate(data.expectedHarvestDate) }}</div>
            </div>
            <div>
              <div class="ef-meta__label">Thu hoạch thực tế</div>
              <div class="ef-meta__value">{{ formatDate(data.harvestDate) }}</div>
            </div>
            <div>
              <div class="ef-meta__label">Số sự kiện</div>
              <div class="ef-meta__value">{{ data.eventCount }}</div>
            </div>
          </div>
        </div>
      </section>

      <div class="row g-4 mb-4">
        <div class="col-12 col-lg-8">
          <section class="ef-panel h-100">
            <div class="ef-panel__head">
              <div>
                <h2 class="ef-panel__title">Nhật ký canh tác</h2>
                <p class="ef-panel__sub">Sự kiện đã ghi, kèm trạng thái duyệt và neo chuỗi.</p>
              </div>
              <div class="d-flex align-items-center gap-2">
                <BButton
                  size="sm"
                  variant="outline-secondary"
                  :aria-label="logOpen ? 'Thu gọn nhật ký' : 'Mở rộng nhật ký'"
                  @click="logOpen = !logOpen"
                >
                  <FontAwesomeIcon :icon="logOpen ? 'chevron-up' : 'chevron-down'" aria-hidden="true" />
                </BButton>
                <BButton
                  v-if="(isEngineer || isFarmer) && !locked"
                  size="sm"
                  variant="primary"
                  @click="router.push({ name: 'batch-log', params: { id } })"
                >
                  <FontAwesomeIcon icon="plus" aria-hidden="true" /> Ghi nhật ký
                </BButton>
                <BButton v-else-if="locked" size="sm" variant="outline-secondary" disabled>
                  <FontAwesomeIcon icon="plus" aria-hidden="true" /> Ghi nhật ký
                </BButton>
              </div>
            </div>
            <div v-show="logOpen" class="ef-panel__body log-scroll">
              <EventTimeline :batch-id="id" />
            </div>
          </section>
        </div>

        <div class="col-12 col-lg-4">
          <section class="ef-panel mb-4">
            <div class="ef-panel__head">
              <h2 class="ef-panel__title">Công nhân phụ trách</h2>
              <BButton
                v-if="canManage && !locked"
                size="sm"
                variant="outline-secondary"
                @click="openAdd"
              >
                <FontAwesomeIcon icon="plus" aria-hidden="true" /> Thêm công nhân
              </BButton>
            </div>
            <div class="ef-panel__body worker-scroll">
              <p v-if="assigned.length === 0" class="small text-body-secondary mb-0">
                Chưa phân công công nhân.
              </p>
              <ul v-else class="ef-people">
                <li v-for="u in assigned" :key="u.id" class="ef-people__item">
                  <span class="ef-avatar" aria-hidden="true">
                    {{ u.fullName.slice(0, 2).toUpperCase() }}
                  </span>
                  <span class="ef-people__name">{{ u.fullName }}</span>
                  <BButton
                    v-if="canManage && !locked"
                    size="sm"
                    variant="link"
                    class="text-body-secondary"
                    :disabled="removePending"
                    :aria-label="`Gỡ ${u.fullName}`"
                    @click="askRemove(u)"
                  >
                    <FontAwesomeIcon icon="xmark" aria-hidden="true" />
                  </BButton>
                </li>
              </ul>
              <BButton
                v-if="assignedStore.hasMore"
                size="sm"
                variant="outline-secondary"
                class="mt-3"
                :disabled="assignedStore.loading"
                @click="assignedStore.loadMore()"
              >
                {{ assignedStore.loading ? 'Đang tải...' : 'Tải thêm' }}
              </BButton>
            </div>
          </section>

          <section class="ef-panel">
            <div class="ef-panel__head">
              <h2 class="ef-panel__title">Hành động</h2>
            </div>
            <div class="ef-panel__body">
              <div class="d-flex flex-wrap gap-2">
                <span v-for="status in nextStatuses" :key="status" :title="'Thuộc module khác'">
                  <BButton size="sm" variant="outline-secondary" disabled>
                    {{ STATUS_META[status].label }}
                  </BButton>
                </span>
                <span v-if="nextStatuses.length === 0" class="small text-body-secondary">
                  Không có hành động khả dụng
                </span>
              </div>
            </div>
          </section>
        </div>
      </div>

      <section class="ef-panel">
        <div class="ef-panel__head">
          <div>
            <h2 class="ef-panel__title">Công việc</h2>
            <p class="ef-panel__sub">Việc được giao cho công nhân của lô.</p>
          </div>
          <div class="d-flex align-items-center gap-2">
            <BButton
              size="sm"
              variant="outline-secondary"
              :aria-label="tasksOpen ? 'Thu gọn công việc' : 'Mở rộng công việc'"
              @click="tasksOpen = !tasksOpen"
            >
              <FontAwesomeIcon :icon="tasksOpen ? 'chevron-up' : 'chevron-down'" aria-hidden="true" />
            </BButton>
            <BButton v-if="isEngineer && !locked" size="sm" variant="outline-primary" @click="taskListRef?.openCreate()">
              <FontAwesomeIcon icon="plus" aria-hidden="true" /> Giao việc
            </BButton>
          </div>
        </div>
        <div v-show="tasksOpen" class="ef-panel__body">
          <TaskList
            ref="taskListRef"
            :batch-id="id"
            :is-engineer="isEngineer"
            :is-farmer="isFarmer"
            :locked="locked"
            :workers="assigned"
          />
        </div>
      </section>

      <section v-if="canViewShipments" class="ef-panel mb-4">
        <div class="ef-panel__head">
          <h2 class="ef-panel__title">Phiếu xuất kho</h2>
          <p class="ef-panel__sub">Các phiếu đã lập cho lô {{ data?.batchCode }}.</p>
        </div>
        <div class="ef-panel__body">
          <p v-if="!batchShipments?.length" class="ef-help mb-0">
            Chưa có phiếu xuất kho nào cho lô này.
          </p>
          <ul v-else class="ef-people">
            <li v-for="shipment in batchShipments" :key="shipment.id" class="ef-people__item">
              <span class="ef-people__name">#{{ shipment.id }} · {{ shipment.destination }}</span>
              <span class="small text-body-secondary">{{ shipment.vehiclePlate }}</span>
              <SoftBadge
                :variant="shipmentStatusMeta(shipment.status).tone"
                :label="shipmentStatusMeta(shipment.status).label"
              />
              <span class="small text-body-secondary ef-nowrap">
                {{ formatShipmentTime(shipment.shippedAt) }}
              </span>
            </li>
          </ul>
        </div>
      </section>
    </template>

    <BModal v-model="showEdit" title="Sửa lô" centered>
      <BAlert v-if="editError" variant="danger">{{ editError }}</BAlert>
      <label class="form-label" for="edit-sow">Ngày xuống giống</label>
      <BFormInput id="edit-sow" v-model="editSowDate" type="date" />
      <template #footer>
        <BButton variant="outline-secondary" @click="showEdit = false">Hủy</BButton>
        <BButton variant="primary" :disabled="updateMutation.isPending.value" @click="submitEdit">
          {{ updateMutation.isPending.value ? 'Đang lưu...' : 'Lưu' }}
        </BButton>
      </template>
    </BModal>

    <BModal v-model="showDelete" title="Xóa lô" centered>
      <BAlert v-if="deleteError" variant="danger">{{ deleteError }}</BAlert>
      <p class="mb-0">
        Xóa lô <strong>{{ data?.batchCode }}</strong>? Hành động này không thể hoàn tác.
      </p>
      <template #footer>
        <BButton variant="outline-secondary" @click="showDelete = false">Hủy</BButton>
        <BButton variant="danger" :disabled="deleteMutation.isPending.value" @click="confirmDelete">Xóa</BButton>
      </template>
    </BModal>

    <BModal v-model="showRemove" title="Gỡ công nhân" centered>
      <p class="mb-0">Gỡ {{ removeTarget?.fullName }} khỏi lô?</p>
      <template #footer>
        <BButton variant="outline-secondary" @click="showRemove = false">Hủy</BButton>
        <BButton variant="danger" :disabled="removePending" @click="confirmRemove">Gỡ</BButton>
      </template>
    </BModal>

    <BModal v-model="showAdd" title="Thêm công nhân" centered>
      <BAlert v-if="addError" variant="danger">{{ addError }}</BAlert>
      <label class="form-label" for="add-workers">Công nhân phụ trách</label>
      <select id="add-workers" v-model="addSelected" class="form-select" multiple size="6">
        <option v-for="w in workerOptions" :key="w.id" :value="w.id">{{ w.fullName }}</option>
      </select>
      <p class="ef-help">Giữ Ctrl/Cmd để chọn nhiều người.</p>
      <BButton
        v-if="workerStore.hasMore"
        size="sm"
        variant="outline-secondary"
        class="mt-2"
        :disabled="workerStore.loading"
        @click="workerStore.loadMore()"
      >
        {{ workerStore.loading ? 'Đang tải...' : 'Tải thêm' }}
      </BButton>
      <template #footer>
        <BButton variant="outline-secondary" :disabled="addPending" @click="showAdd = false">
          Hủy
        </BButton>
        <BButton variant="primary" :disabled="addPending" @click="saveAdd">
          {{ addPending ? 'Đang lưu...' : 'Thêm' }}
        </BButton>
      </template>
    </BModal>
  </div>
</template>

<style scoped>
@media (min-width: 992px) {
  .log-scroll {
    max-height: 62vh;
    overflow-y: auto;
  }

  .worker-scroll {
    max-height: 18rem;
    overflow-y: auto;
  }
}

.ef-people {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.ef-people__item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  border-bottom: 1px solid var(--line);
}

.ef-people__item:last-child {
  border-bottom: 0;
}

.ef-people__name {
  flex: 1 1 auto;
  min-width: 0;
  font-size: 0.8125rem;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ef-people__item .ef-avatar {
  width: 26px;
  height: 26px;
  font-size: 0.625rem;
}
</style>
