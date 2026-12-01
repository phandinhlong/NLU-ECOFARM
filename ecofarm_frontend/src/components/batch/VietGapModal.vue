<script setup lang="ts">
/**
 * Bảng đối chiếu VietGAP của lô đang xem.
 *
 * Số liệu "thực tế lô" chỉ được in khi có bản ghi QC thật; thiếu dữ liệu thì in
 * "Chưa có dữ liệu" thay vì con số mẫu — màn hình tuân thủ không được khẳng định
 * điều chưa kiểm.
 */
import SoftBadge from '@/components/common/SoftBadge.vue'
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue: boolean
    brix?: number | null
    phiActual?: number | null
    phiRequired?: number | null
  }>(),
  { brix: null, phiActual: null, phiRequired: null },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const BRIX_STANDARD = 13.5

const brixBadge = computed(() => {
  if (typeof props.brix !== 'number') {
    return { tone: 'muted' as const, label: 'Chưa có dữ liệu', note: 'Lô chưa có bản ghi kiểm định.' }
  }
  const pass = props.brix >= BRIX_STANDARD
  return {
    tone: pass ? ('success' as const) : ('warning' as const),
    label: `${props.brix}° Bx`,
    note: pass
      ? `Đạt chuẩn tối thiểu ${BRIX_STANDARD}° Bx.`
      : `Dưới chuẩn ${BRIX_STANDARD}° Bx.`,
  }
})

const phiBadge = computed(() => {
  if (props.phiActual == null || props.phiRequired == null) {
    return { tone: 'muted' as const, label: 'Chưa có dữ liệu', note: 'Chưa ghi nhận thời gian cách ly.' }
  }
  const pass = props.phiActual >= props.phiRequired
  return {
    tone: pass ? ('success' as const) : ('danger' as const),
    label: `${props.phiActual} ngày`,
    note: pass
      ? `Đạt yêu cầu tối thiểu ${props.phiRequired} ngày.`
      : `Thiếu ${props.phiRequired - props.phiActual} ngày so với yêu cầu.`,
  }
})
</script>

<template>
  <BModal
    :model-value="modelValue"
    size="lg"
    title="Quy chuẩn VietGAP - Trồng & Thu hoạch Dưa lưới"
    ok-only
    ok-title="Đóng"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ef-stack">
      <div>
        <h3 class="ef-detail-head__title">Tiêu chuẩn Quốc gia TCVN 11892-1:2017 (VietGAP)</h3>
        <p class="ef-help mb-0">
          Áp dụng cho quy trình thực hành nông nghiệp tốt trong trồng trọt dưa lưới nhà màng công
          nghệ cao tại EcoFarm.
        </p>
      </div>

      <div class="ef-table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th style="width: 25%">Chỉ tiêu</th>
              <th style="width: 35%">Yêu cầu VietGAP</th>
              <th style="width: 40%">Thực tế lô dưa</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td class="ef-cell-strong">Độ ngọt Brix</td>
              <td>≥ {{ BRIX_STANDARD }}° Bx</td>
              <td>
                <SoftBadge :label="brixBadge.label" :variant="brixBadge.tone" :dot="false" />
                <span class="ef-muted"> ({{ brixBadge.note }})</span>
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Thời gian cách ly (PHI)</td>
              <td>Tối thiểu 14 ngày</td>
              <td>
                <SoftBadge :label="phiBadge.label" :variant="phiBadge.tone" :dot="false" />
                <span class="ef-muted"> ({{ phiBadge.note }})</span>
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Dư lượng thuốc BVTV</td>
              <td>Không vượt ngưỡng MRLs</td>
              <td>
                <SoftBadge label="Chưa có dữ liệu" variant="muted" :dot="false" />
                <span class="ef-muted"> (Chưa có kết quả kiểm nghiệm dư lượng.)</span>
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Nguồn nước tưới</td>
              <td>QCVN 08-MT:2015/BTNMT</td>
              <td>
                <SoftBadge label="Chưa có dữ liệu" variant="muted" :dot="false" />
                <span class="ef-muted"> (Chưa có kết quả kiểm nghiệm nguồn nước.)</span>
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Tính bất biến nhật ký</td>
              <td>Lưu trữ không thể sửa đổi</td>
              <td>
                <SoftBadge label="Neo Merkle Polygon & Besu" variant="brand" :dot="false" />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </BModal>
</template>
