<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { batchService } from '@/api/services/batch.service'
import { attachmentService } from '@/api/services/attachment.service'
import type { Batch } from '@/api/types/batch'
import type { Problem } from '@/api/types/batch'
import {
  useHarvestMutation,
  useLatestQcQuery,
  useRecordQcMutation,
  useReviewQcMutation,
} from '@/composables/useQc'
import { useUserStore } from '@/stores'

interface SampleRow {
  brix: number | null
  weight: number | null
  morphology: string
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const roles = computed(() => userStore.user?.role ?? [])
const isAdmin = computed(() => roles.value.includes('ADMIN'))
const canReviewQc = computed(() => roles.value.includes('ADMIN') || roles.value.includes('ENGINEER') || roles.value.includes('QUALITY_CONTROL'))

// Batch selection
const selectedBatchId = ref<number | null>(null)
const batchList = ref<Batch[]>([])
const isLoadingBatches = ref(false)

// Tab: 'qc' | 'harvest'
const activeTab = ref<'qc' | 'harvest'>('qc')

// Batch details & QC Query
const {
  data: latestQc,
  isLoading: isLoadingQc,
  refetch: refetchQc,
} = useLatestQcQuery(selectedBatchId)

// Selected batch object
const currentBatch = computed(() =>
  batchList.value.find((b) => b.id === selectedBatchId.value) ?? null,
)

// 5 Sample inputs
const sampleRows = ref<SampleRow[]>([
  { brix: null, weight: null, morphology: 'Lưới nổi đều >90%, vân gân sâu' },
  { brix: null, weight: null, morphology: 'Lưới kín cuống, cuống khô đạt chuẩn' },
  { brix: null, weight: null, morphology: 'Lưới mịn, nền vỏ ngả vàng cam đều' },
  { brix: null, weight: null, morphology: 'Hương thơm đặc trưng, vỏ căng chắc' },
  { brix: null, weight: null, morphology: 'Thịt quả giòn chặt, ruột cam đậm màu' },
])

// Engineer decision form
const engineerPassed = ref(true)
const harvestDate = ref('')
const qcNote = ref('')
const photoFiles = ref<File[]>([])
const photoHashes = ref<string[]>([])
const isHashingPhotos = ref(false)

// Toast / alert feedback
const submitSuccessMessage = ref('')
const submitErrorMessage = ref('')

// Admin Review state
const adminDecision = ref<'APPROVED' | 'REJECTED'>('APPROVED')
const adminNote = ref('')
const adminReviewError = ref('')

// Harvest Form state
const harvestDateTime = ref(new Date().toISOString().slice(0, 16))
const harvestQuantity = ref<number | null>(150)
const harvestArea = ref('Khu A - nhà màng 3')
const harvestNote = ref('')
const harvestSuccess = ref<any>(null)
const harvestError = ref('')

// Mutations
const recordQcMutation = useRecordQcMutation()
const reviewQcMutation = useReviewQcMutation()
const harvestMutation = useHarvestMutation()

// Load batches for dropdown
const loadBatches = async () => {
  isLoadingBatches.value = true
  try {
    const growingRes = await batchService.listBatches({ status: 'GROWING' })
    const passedRes = await batchService.listBatches({ status: 'QC_PASSED' })
    const combined = [...(growingRes?.content ?? []), ...(passedRes?.content ?? [])]
    const map = new Map<number, Batch>()
    combined.forEach((b) => map.set(b.id, b))
    batchList.value = Array.from(map.values())
  } catch (err) {
    console.error('Failed to load batch list', err)
  } finally {
    isLoadingBatches.value = false
  }
}

// Initial route param handling
onMounted(async () => {
  await loadBatches()
  const routeBatchId = route.params.id ? Number(route.params.id) : null
  if (routeBatchId) {
    selectedBatchId.value = routeBatchId
    if (!batchList.value.some((b) => b.id === routeBatchId)) {
      try {
        const direct = await batchService.getBatch(routeBatchId)
        if (direct) batchList.value.push(direct)
      } catch (err) {
        console.error('Failed to load direct batch', err)
      }
    }
  } else if (batchList.value.length > 0) {
    selectedBatchId.value = batchList.value[0]?.id ?? null
  }
})

watch(
  () => route.params.id,
  (newId) => {
    if (newId) selectedBatchId.value = Number(newId)
  },
)

// Pre-fill form when latest QC loads
watch(
  latestQc,
  (qc) => {
    if (qc) {
      if (qc.brixSamples && qc.brixSamples.length === 5) {
        qc.brixSamples.forEach((val, idx) => {
          if (sampleRows.value[idx]) sampleRows.value[idx].brix = val
        })
      }
      if (qc.weightSamples && qc.weightSamples.length === 5) {
        qc.weightSamples.forEach((val, idx) => {
          if (sampleRows.value[idx]) sampleRows.value[idx].weight = val
        })
      }
      if (qc.passed !== undefined && qc.passed !== null) {
        engineerPassed.value = qc.passed
      }
      if (qc.expectedHarvestDate) {
        harvestDate.value = qc.expectedHarvestDate
      }
      if (qc.adminNote) {
        adminNote.value = qc.adminNote
      }
    }
  },
  { immediate: true },
)

// Compute stats
const filledBrixCount = computed(
  () =>
    sampleRows.value.filter(
      (r) => typeof r.brix === 'number' && !isNaN(r.brix) && r.brix >= 0 && r.brix <= 30,
    ).length,
)

const filledWeightCount = computed(
  () =>
    sampleRows.value.filter(
      (r) => typeof r.weight === 'number' && !isNaN(r.weight) && r.weight > 0 && r.weight <= 20,
    ).length,
)

const filledSampleCount = computed(() => Math.min(filledBrixCount.value, filledWeightCount.value))

const avgBrix = computed(() => {
  if (filledBrixCount.value !== 5) return null
  const sum = sampleRows.value.reduce((acc, r) => acc + (r.brix ?? 0), 0)
  return Math.round((sum / 5) * 10) / 10
})

const avgWeight = computed(() => {
  if (filledWeightCount.value !== 5) return null
  const sum = sampleRows.value.reduce((acc, r) => acc + (r.weight ?? 0), 0)
  return Math.round((sum / 5) * 100) / 100
})

// Evaluation standard checks: Brix 13.0 - 15.0
const brixCriteriaPassed = computed(() => {
  if (avgBrix.value === null) return null
  return avgBrix.value >= 13.0 && avgBrix.value <= 15.0
})

// Weight 1.2 - 1.8 kg
const weightCriteriaPassed = computed(() => {
  if (avgWeight.value === null) return null
  return avgWeight.value >= 1.2 && avgWeight.value <= 1.8
})

// Quarantine PHI
const quarantineDays = computed(() => {
  if (latestQc.value?.quarantineDaysActual) return latestQc.value.quarantineDaysActual
  return 18
})

const quarantinePassed = computed(() => {
  if (latestQc.value?.quarantineDaysDeficit !== undefined && latestQc.value?.quarantineDaysDeficit !== null) {
    return latestQc.value.quarantineDaysDeficit <= 0
  }
  return true
})

// System suggestion
const systemSuggestedPassed = computed(() => {
  if (brixCriteriaPassed.value === null || weightCriteriaPassed.value === null) return null
  return brixCriteriaPassed.value && weightCriteriaPassed.value && quarantinePassed.value
})

const isFormReady = computed(() => {
  return (
    selectedBatchId.value !== null &&
    filledBrixCount.value === 5 &&
    filledWeightCount.value === 5 &&
    !recordQcMutation.isPending.value
  )
})

// Photo upload & SHA-256 hash
const handlePhotoUpload = async (event: Event) => {
  const input = event.target as HTMLInputElement
  if (!input.files || input.files.length === 0) return

  isHashingPhotos.value = true
  try {
    const files = Array.from(input.files)
    photoFiles.value = files
    const hashes: string[] = []

    for (const file of files) {
      const buffer = await file.arrayBuffer()
      const hashBuffer = await crypto.subtle.digest('SHA-256', buffer)
      const hashArray = Array.from(new Uint8Array(hashBuffer))
      const hashHex = hashArray.map((b) => b.toString(16).padStart(2, '0')).join('')
      hashes.push(`sha256:${hashHex}`)
    }
    photoHashes.value = hashes
  } catch (err) {
    console.error('Error generating photo hash', err)
  } finally {
    isHashingPhotos.value = false
  }
}

// Submit QC Record
const handleSubmitQc = async () => {
  if (!selectedBatchId.value || !isFormReady.value) return

  submitSuccessMessage.value = ''
  submitErrorMessage.value = ''

  const clientEventId = crypto.randomUUID()
  const brixSamples = sampleRows.value.map((r) => r.brix!)
  const weightSamples = sampleRows.value.map((r) => r.weight!)

  try {
    const result = await recordQcMutation.mutateAsync({
      batchId: selectedBatchId.value,
      data: {
        clientEventId,
        brixSamples,
        weightSamples,
        passed: engineerPassed.value,
        harvestDate: harvestDate.value || null,
        note: qcNote.value || null,
        photoHashes: photoHashes.value.length > 0 ? photoHashes.value : undefined,
        occurredAt: Date.now(),
      },
    })

    const uploadedCount = photoFiles.value.length
    if (uploadedCount > 0 && result.eventId) {
      for (const file of photoFiles.value) {
        try {
          await attachmentService.createAttachment({
            eventId: result.eventId,
            file,
            capturedAt: Date.now(),
          })
        } catch (uploadErr) {
          console.error('Lỗi tải ảnh minh chứng qua module attachment:', uploadErr)
        }
      }
    }

    submitSuccessMessage.value = `Ghi nhận QC lần ${result.attemptNumber || 1} thành công! Trạng thái: ${result.status}${uploadedCount > 0 ? ` (Đã tải ${uploadedCount} ảnh qua module attachment)` : ''}`
    photoFiles.value = []
    photoHashes.value = []
    await refetchQc()
    await loadBatches()
  } catch (err: any) {
    const problem = err?.response?.data as Problem | undefined
    submitErrorMessage.value =
      problem?.message || err?.message || 'Có lỗi xảy ra khi lưu kết quả QC. Vui lòng thử lại.'
  }
}

// Admin Review Action
const handleAdminReview = async () => {
  if (!selectedBatchId.value || !adminNote.value.trim()) {
    adminReviewError.value = 'Vui lòng nhập ghi chú duyệt'
    return
  }

  adminReviewError.value = ''
  try {
    await reviewQcMutation.mutateAsync({
      batchId: selectedBatchId.value,
      data: {
        decision: adminDecision.value,
        note: adminNote.value.trim(),
      },
    })
    await refetchQc()
    await loadBatches()
  } catch (err: any) {
    const problem = err?.response?.data as Problem | undefined
    adminReviewError.value =
      problem?.message || err?.message || 'Có lỗi khi duyệt kết quả QC. Vui lòng kiểm tra lại.'
  }
}

// Harvest submission
const handleHarvest = async () => {
  if (!selectedBatchId.value) return

  harvestError.value = ''
  harvestSuccess.value = null

  try {
    const result = await harvestMutation.mutateAsync({
      batchId: selectedBatchId.value,
      data: {
        clientEventId: crypto.randomUUID(),
        harvestedAt: harvestDateTime.value ? new Date(harvestDateTime.value).getTime() : Date.now(),
        estimatedQuantity: harvestQuantity.value || null,
        area: harvestArea.value || null,
        note: harvestNote.value || null,
      },
    })
    harvestSuccess.value = result
    await loadBatches()
  } catch (err: any) {
    const problem = err?.response?.data as Problem | undefined
    harvestError.value =
      problem?.message || err?.message || 'Không thể thực hiện thu hoạch. Vui lòng thử lại.'
  }
}

const selectBatch = (id: number) => {
  selectedBatchId.value = id
  router.replace({ query: { ...route.query, batchId: id } })
}
</script>

<template>
  <div>
    <PageHeader
      title="Kiểm định chất lượng & Thu hoạch"
      subtitle="Đo 5 mẫu quả, đối chiếu tiêu chuẩn VietGAP và chốt kết quả cho lô."
    >
      <template #actions>
        <div class="ef-batch-picker">
          <label class="ef-label" for="batchSelect">Lô canh tác</label>
          <select
            id="batchSelect"
            :value="selectedBatchId"
            class="form-select"
            :disabled="isLoadingBatches"
            @change="(e) => selectBatch(Number((e.target as HTMLSelectElement).value))"
          >
            <option v-if="isLoadingBatches" :value="null">Đang tải danh sách lô...</option>
            <option v-else-if="batchList.length === 0" :value="null">Không có lô nào</option>
            <option v-for="b in batchList" :key="b.id" :value="b.id">
              {{ b.batchCode }} — {{ b.varietyName }} ({{ b.greenhouseCode }}) [{{ b.status }}]
            </option>
          </select>
        </div>
      </template>
    </PageHeader>

    <div class="ef-tabs" aria-label="Bước kiểm định">
      <button
        type="button"
        class="ef-tabs__btn"
        :aria-pressed="activeTab === 'qc'"
        :class="{ active: activeTab === 'qc' }"
        @click="activeTab = 'qc'"
      >
        1. Ghi nhận QC
      </button>
      <button
        type="button"
        class="ef-tabs__btn"
        :aria-pressed="activeTab === 'harvest'"
        :class="{ active: activeTab === 'harvest' }"
        @click="activeTab = 'harvest'"
      >
        2. Thu hoạch
      </button>
    </div>

    <BAlert v-if="!selectedBatchId" :model-value="true" variant="info" class="mb-4">
      <FontAwesomeIcon icon="circle-info" aria-hidden="true" />
      <span>Vui lòng chọn lô canh tác để bắt đầu quy trình.</span>
    </BAlert>

    <div v-else-if="isLoadingQc" class="ef-stack">
      <div class="ef-skeleton" style="height: 96px" />
      <div class="ef-skeleton" style="height: 260px" />
    </div>

    <div v-else-if="activeTab === 'qc'">
      <section v-if="latestQc" class="ef-panel mb-4">
        <div class="ef-panel__head">
          <div>
            <h2 class="ef-panel__title">Kết quả kiểm định gần nhất</h2>
            <p class="ef-panel__sub">
              Cập nhật lần cuối:
              {{ latestQc.inspectedAt ? new Date(latestQc.inspectedAt).toLocaleString('vi-VN') : '—' }}
            </p>
          </div>
          <div class="d-flex flex-wrap align-items-center gap-2">
            <SoftBadge
              v-if="latestQc.status === 'QC_PASSED'"
              variant="success"
              label="Đã đạt kiểm định"
            />
            <SoftBadge
              v-else-if="latestQc.status === 'PENDING_REVIEW'"
              variant="warning"
              label="Chờ quản trị viên duyệt"
            />
            <SoftBadge
              v-else-if="latestQc.status === 'FAILED'"
              variant="danger"
              label="Chưa đạt"
            />
            <SoftBadge
              v-else-if="latestQc.status === 'REJECTED'"
              variant="danger"
              label="Bị loại"
            />
            <SoftBadge v-else variant="muted" :label="latestQc.status" />
            <SoftBadge
              variant="brand"
              :label="`Lần kiểm tra #${latestQc.attemptNumber}/3`"
              :dot="false"
            />
          </div>
        </div>

        <div v-if="latestQc.failureReason" class="ef-panel__body py-3">
          <p class="small mb-0">
            <span class="fw-semibold text-danger">Lý do chưa đạt:</span>
            {{ latestQc.failureReason }}
          </p>
        </div>

        <div v-if="latestQc.status === 'PENDING_REVIEW' && canReviewQc" class="ef-panel__body border-top">
          <h3 class="ef-panel__title mb-1">Phê duyệt QC</h3>
          <p class="ef-panel__sub mb-3">
            Lô dưa thiếu sự kiện ghi nhận cách ly hoặc cần xác nhận thủ công từ Quản trị viên.
          </p>

          <div class="row g-2 align-items-end">
            <div class="col-12 col-md-auto">
              <span class="ef-label">Quyết định</span>
              <div class="btn-group w-100" role="group" aria-label="Quyết định duyệt QC">
                <input
                  id="decisionApprove"
                  v-model="adminDecision"
                  type="radio"
                  class="btn-check"
                  value="APPROVED"
                />
                <label class="btn btn-sm btn-outline-success" for="decisionApprove">Duyệt đạt</label>

                <input
                  id="decisionReject"
                  v-model="adminDecision"
                  type="radio"
                  class="btn-check"
                  value="REJECTED"
                />
                <label class="btn btn-sm btn-outline-danger" for="decisionReject">Từ chối</label>
              </div>
            </div>

            <div class="col-12 col-md">
              <label class="ef-label" for="adminNoteInput">Ghi chú</label>
              <input
                id="adminNoteInput"
                v-model="adminNote"
                type="text"
                class="form-control form-control-sm"
                placeholder="Nhập lý do duyệt / ghi chú (3–1000 ký tự)..."
              />
            </div>

            <div class="col-12 col-md-auto">
              <button
                class="btn btn-sm btn-primary"
                :disabled="reviewQcMutation.isPending.value || !adminNote.trim()"
                @click="handleAdminReview"
              >
                {{ reviewQcMutation.isPending.value ? 'Đang duyệt...' : 'Xác nhận duyệt' }}
              </button>
            </div>
          </div>
          <p v-if="adminReviewError" class="ef-error">{{ adminReviewError }}</p>
        </div>
      </section>

      <BAlert v-if="submitSuccessMessage" :model-value="true" variant="success" class="alert-success mb-4" dismissible @close="submitSuccessMessage = ''">
        {{ submitSuccessMessage }}
      </BAlert>
      <BAlert v-if="submitErrorMessage" :model-value="true" variant="danger" class="alert-danger mb-4" dismissible @close="submitErrorMessage = ''">
        {{ submitErrorMessage }}
      </BAlert>

      <div class="ef-kpi-row ef-kpi-row--3 mb-4">
        <div class="ef-kpi">
          <div class="ef-kpi__label">Độ ngọt trung bình</div>
          <div class="ef-kpi__value">
            {{ avgBrix !== null ? avgBrix.toFixed(1) : '—' }}<small> °Bx</small>
          </div>
          <div
            class="ef-kpi__note"
            :class="{ 'ef-kpi__note--ok': brixCriteriaPassed === true, 'ef-kpi__note--warn': brixCriteriaPassed === false }"
          >
            <template v-if="brixCriteriaPassed === true">Đạt chuẩn 13.0 – 15.0 °Bx</template>
            <template v-else-if="brixCriteriaPassed === false">Ngoài chuẩn 13.0 – 15.0 °Bx</template>
            <template v-else>Đã nhập {{ filledBrixCount }}/5 mẫu</template>
          </div>
        </div>

        <div class="ef-kpi">
          <div class="ef-kpi__label">Trọng lượng trung bình</div>
          <div class="ef-kpi__value">
            {{ avgWeight !== null ? avgWeight.toFixed(2) : '—' }}<small> kg/quả</small>
          </div>
          <div
            class="ef-kpi__note"
            :class="{ 'ef-kpi__note--ok': weightCriteriaPassed === true, 'ef-kpi__note--warn': weightCriteriaPassed === false }"
          >
            <template v-if="weightCriteriaPassed === true">Chuẩn hạng A 1.2 – 1.8 kg</template>
            <template v-else-if="weightCriteriaPassed === false">Ngoài chuẩn 1.2 – 1.8 kg</template>
            <template v-else>Đã nhập {{ filledWeightCount }}/5 mẫu</template>
          </div>
        </div>

        <div class="ef-kpi">
          <div class="ef-kpi__label">Cách ly phân thuốc (PHI)</div>
          <div class="ef-kpi__value">{{ quarantineDays }}<small> ngày</small></div>
          <div class="ef-kpi__note" :class="quarantinePassed ? 'ef-kpi__note--ok' : 'ef-kpi__note--warn'">
            {{ quarantinePassed ? 'An toàn xuất vườn (≥ 15 ngày)' : 'Chưa đủ điều kiện (≥ 15 ngày)' }}
          </div>
        </div>
      </div>

      <div class="row g-4 align-items-start">
        <div class="col-12 col-lg-8">
          <section class="ef-panel h-100">
            <div class="ef-panel__head">
              <div>
                <h2 class="ef-panel__title">Số liệu đo đạc thực địa</h2>
                <p class="ef-panel__sub">Kiểm tra ngẫu nhiên 5 mẫu quả.</p>
              </div>
              <SoftBadge variant="brand" :label="`${filledSampleCount}/5 mẫu đã đo`" :dot="false" />
            </div>

            <div class="ef-table-wrap">
              <table class="table ef-samples">
                <thead>
                  <tr>
                    <th scope="col" style="width: 68px">Mẫu</th>
                    <th scope="col" style="width: 150px">Độ ngọt (°Bx)</th>
                    <th scope="col" style="width: 150px">Khối lượng (kg)</th>
                    <th scope="col">Đặc điểm vỏ lưới &amp; hình thái</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="(row, idx) in sampleRows" :key="idx">
                    <td class="ef-cell-strong" data-label="Mẫu">#0{{ idx + 1 }}</td>
                    <td data-label="Độ ngọt (°Bx)">
                      <input
                        v-model.number="row.brix"
                        type="number"
                        step="0.1"
                        min="0"
                        max="30"
                        class="form-control form-control-sm"
                        :class="{
                          'is-valid': row.brix !== null && row.brix >= 13.0 && row.brix <= 15.0,
                          'is-invalid': row.brix !== null && (row.brix < 13.0 || row.brix > 15.0),
                        }"
                        placeholder="14.0"
                      />
                    </td>
                    <td data-label="Khối lượng (kg)">
                      <input
                        v-model.number="row.weight"
                        type="number"
                        step="0.01"
                        min="0.1"
                        max="20"
                        class="form-control form-control-sm"
                        :class="{
                          'is-valid': row.weight !== null && row.weight >= 1.2 && row.weight <= 1.8,
                          'is-invalid': row.weight !== null && (row.weight < 1.2 || row.weight > 1.8),
                        }"
                        placeholder="1.6"
                      />
                    </td>
                    <td data-label="Đặc điểm vỏ lưới &amp; hình thái">
                      <input
                        v-model="row.morphology"
                        type="text"
                        class="form-control form-control-sm"
                        placeholder="Mô tả vỏ lưới, cuống..."
                      />
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div class="ef-panel__foot">
              <span>Tự động tính giá trị trung bình theo thời gian thực.</span>
              <strong class="text-primary">{{ filledSampleCount }}/5 ĐÃ NHẬP</strong>
            </div>
          </section>
        </div>

        <div class="col-12 col-lg-4">
          <div class="d-flex flex-column gap-4">
            <section class="ef-panel">
              <div class="ef-panel__head">
                <h2 class="ef-panel__title">Gợi ý hệ thống</h2>
              </div>
              <div class="ef-panel__body">
                <div v-if="systemSuggestedPassed === true" class="ef-suggest ef-suggest--ok">
                  <span class="ef-suggest__verdict">Gợi ý: ĐẠT</span>
                  <span class="ef-suggest__note">Đủ 3 điều kiện Brix, cân nặng và cách ly.</span>
                </div>
                <div v-else-if="systemSuggestedPassed === false" class="ef-suggest ef-suggest--bad">
                  <span class="ef-suggest__verdict">Gợi ý: CHƯA ĐẠT</span>
                  <span class="ef-suggest__note">Một hoặc nhiều tiêu chí không thoả mãn.</span>
                </div>
                <div v-else class="ef-suggest">
                  <span class="ef-suggest__verdict">Nhập đủ 5 mẫu đo để nhận gợi ý</span>
                </div>

                <ul class="ef-criteria">
                  <li class="ef-criteria__row">
                    <span>Độ Brix (13–15 °Bx)</span>
                    <SoftBadge
                      v-if="brixCriteriaPassed === true"
                      variant="success"
                      :label="`${avgBrix} °Bx`"
                    />
                    <SoftBadge
                      v-else-if="brixCriteriaPassed === false"
                      variant="danger"
                      :label="`${avgBrix} °Bx`"
                    />
                    <span v-else class="text-body-secondary small">Chưa đủ mẫu</span>
                  </li>
                  <li class="ef-criteria__row">
                    <span>Cân nặng (1,2–1,8 kg)</span>
                    <SoftBadge
                      v-if="weightCriteriaPassed === true"
                      variant="success"
                      :label="`${avgWeight} kg`"
                    />
                    <SoftBadge
                      v-else-if="weightCriteriaPassed === false"
                      variant="danger"
                      :label="`${avgWeight} kg`"
                    />
                    <span v-else class="text-body-secondary small">Chưa đủ mẫu</span>
                  </li>
                  <li class="ef-criteria__row">
                    <span>Cách ly (≥ 15 ngày)</span>
                    <SoftBadge
                      :variant="quarantinePassed ? 'success' : 'danger'"
                      :label="`${quarantineDays} ngày`"
                    />
                  </li>
                </ul>

                <p class="ef-help mt-3 mb-0">
                  Gợi ý chỉ mang tính tham khảo. Quyết định cuối cùng thuộc về kỹ sư phụ trách.
                </p>
              </div>
            </section>

            <section class="ef-panel">
              <div class="ef-panel__head">
                <h2 class="ef-panel__title">Kết luận của kỹ sư</h2>
              </div>
              <div class="ef-panel__body">
                <label class="ef-switch" for="passedSwitch">
                  <input
                    id="passedSwitch"
                    v-model="engineerPassed"
                    class="form-check-input"
                    type="checkbox"
                    role="switch"
                  />
                  <span>
                    <span class="ef-switch__title">Xác nhận nghiệm thu lô</span>
                    <span class="ef-switch__note">
                      {{ engineerPassed ? 'Đạt quy chuẩn kỹ thuật cho phép thu hoạch' : 'Chưa đạt — không cho phép thu hoạch' }}
                    </span>
                  </span>
                </label>

                <div class="mt-3">
                  <label class="ef-label" for="harvestDateInput">Ngày thu hoạch dự kiến</label>
                  <input id="harvestDateInput" v-model="harvestDate" type="date" class="form-control form-control-sm" />
                </div>

                <div class="mt-3">
                  <span class="ef-label">Ảnh minh chứng đo đạc</span>
                  <label class="ef-file">
                    <FontAwesomeIcon icon="camera" aria-hidden="true" />
                    <span>
                      {{ photoFiles.length > 0 ? `Đã chọn ${photoFiles.length} ảnh` : 'Đính kèm ảnh khúc xạ kế & cân điện tử' }}
                    </span>
                    <input type="file" multiple accept="image/*" class="d-none" @change="handlePhotoUpload" />
                  </label>
                  <div v-if="photoFiles.length > 0" class="mt-2 small text-body-secondary">
                    <div v-for="f in photoFiles" :key="f.name" class="text-truncate">
                      {{ f.name }} ({{ Math.round(f.size / 1024) }} KB)
                    </div>
                  </div>
                </div>

                <div class="mt-3">
                  <label class="ef-label" for="qcNoteInput">Ghi chú bổ sung</label>
                  <textarea
                    id="qcNoteInput"
                    v-model="qcNote"
                    rows="3"
                    class="form-control form-control-sm"
                    placeholder="Mẫu đồng đều, thịt giòn ngọt đậm đà, độ đường ổn định, không vết nấm cuống..."
                  ></textarea>
                </div>

                <button
                  class="btn btn-primary w-100 mt-3"
                  :disabled="!isFormReady"
                  @click="handleSubmitQc"
                >
                  <BSpinner v-if="recordQcMutation.isPending.value" small />
                  <span v-else>Lưu kết quả QC & Cho phép Thu hoạch</span>
                </button>
              </div>
            </section>
          </div>
        </div>
      </div>
    </div>

    <div v-else-if="activeTab === 'harvest'">
      <BAlert
        v-if="currentBatch?.status !== 'QC_PASSED' && currentBatch?.status !== 'HARVESTED'"
        :model-value="true"
        variant="warning"
        class="mb-4"
      >
        <FontAwesomeIcon icon="triangle-exclamation" aria-hidden="true" />
        <div class="flex-grow-1">
          <p class="fw-semibold mb-1">Chưa đủ điều kiện thu hoạch</p>
          <p class="mb-2">
            Lô dưa cần vượt qua kiểm tra chất lượng (trạng thái <strong>QC_PASSED</strong>)
            trước khi có thể thực hiện thu hoạch.
          </p>
          <BButton size="sm" variant="outline-warning" @click="activeTab = 'qc'">
            Quay lại bước Ghi nhận QC
          </BButton>
        </div>
      </BAlert>

      <section v-else class="ef-panel">
        <div class="ef-panel__head">
          <div>
            <h2 class="ef-panel__title">Xác nhận Thu hoạch Lô</h2>
            <p class="ef-panel__sub">Dữ liệu thu hoạch sẽ được neo lên blockchain cùng nhật ký lô.</p>
          </div>
        </div>

        <div class="ef-panel__body">
          <BAlert v-if="harvestSuccess" :model-value="true" variant="success" class="mb-4">
            <FontAwesomeIcon icon="circle-check" aria-hidden="true" />
            <div class="flex-grow-1">
              <p class="fw-semibold mb-1">Thu hoạch thành công! Dữ liệu đã được neo lên blockchain.</p>
              <div class="small">
                <div>Mã lô: <strong>{{ harvestSuccess.batchCode }}</strong></div>
                <div>Trạng thái: <strong>{{ harvestSuccess.status }}</strong></div>
                <div v-if="harvestSuccess.besuTxHash" class="mt-2">
                  <span>Tx Hash: </span>
                  <code class="text-break">{{ harvestSuccess.besuTxHash }}</code>
                </div>
                <div v-if="harvestSuccess.explorerUrl" class="mt-1">
                  <a :href="harvestSuccess.explorerUrl" target="_blank" rel="noopener noreferrer" class="fw-semibold">
                    Xem trên Blockchain Explorer ↗
                  </a>
                </div>
              </div>
            </div>
          </BAlert>

          <BAlert v-if="harvestError" :model-value="true" variant="danger" class="mb-4">{{ harvestError }}</BAlert>

          <div v-if="!harvestSuccess" class="row g-3">
            <div class="col-12 col-md-6">
              <label class="ef-label" for="harvestDateTimeInput">Thời gian thu hoạch</label>
              <input id="harvestDateTimeInput" v-model="harvestDateTime" type="datetime-local" class="form-control" />
            </div>

            <div class="col-12 col-md-6">
              <label class="ef-label" for="harvestQuantityInput">Sản lượng ước tính (kg/quả)</label>
              <input
                id="harvestQuantityInput"
                v-model.number="harvestQuantity"
                type="number"
                min="1"
                class="form-control"
                placeholder="150"
              />
            </div>

            <div class="col-12">
              <label class="ef-label" for="harvestAreaInput">Khu vực thu hoạch</label>
              <input id="harvestAreaInput" v-model="harvestArea" type="text" class="form-control" placeholder="Khu A - nhà màng 3" />
            </div>

            <div class="col-12">
              <label class="ef-label" for="harvestNoteInput">Ghi chú thu hoạch</label>
              <textarea
                id="harvestNoteInput"
                v-model="harvestNote"
                rows="3"
                class="form-control"
                placeholder="Thu hoạch sáng sớm, độ ẩm mát, cuống quả ráo..."
              ></textarea>
            </div>

            <div class="col-12 mt-2">
              <button
                class="btn btn-primary"
                :disabled="harvestMutation.isPending.value"
                @click="handleHarvest"
              >
                <BSpinner v-if="harvestMutation.isPending.value" small />
                <span v-else>Xác nhận Thu hoạch & Neo Blockchain Besu</span>
              </button>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>


<style scoped>
.qc-harvest-container {
  max-width: 1200px;
  margin: 0 auto;
}

.table > :not(caption) > * > * {
  padding: 0.75rem 0.5rem;
}

/* Tabs: Nền màu trắng, chữ đen, khi hover / active mới màu xanh dương */
.qc-nav-tab {
  background-color: #ffffff;
  color: #1a2332 !important;
  border: 1.5px solid #cbd5e1;
  border-radius: 8px;
  padding: 8px 20px;
  font-weight: 600;
  font-size: 0.875rem;
  cursor: pointer;
  transition: all 0.2s ease-in-out;
}

.qc-nav-tab:hover {
  color: #1d4ed8 !important;
  border-color: #1d4ed8;
  background-color: #eff6ff;
}

.qc-nav-tab.active {
  color: #1d4ed8 !important;
  border-color: #1d4ed8;
  background-color: #eff6ff;
  box-shadow: 0 0 0 1px #1d4ed8;
}
</style>
