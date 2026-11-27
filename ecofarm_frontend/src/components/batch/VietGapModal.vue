<script setup lang="ts">
defineProps<{
  modelValue: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()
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
              <td>≥ 13.5° Bx</td>
              <td>
                <SoftBadge label="14.2° Bx" variant="success" :dot="false" />
                <span class="ef-muted"> (Vượt tiêu chuẩn)</span>
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Thời gian cách ly (PHI)</td>
              <td>Tối thiểu 14 ngày</td>
              <td>
                <SoftBadge label="17 ngày" variant="success" :dot="false" />
                <span class="ef-muted"> (Cách ly an toàn 100%)</span>
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Dư lượng thuốc BVTV</td>
              <td>Không vượt ngưỡng MRLs</td>
              <td>
                <SoftBadge label="Âm tính / Không phát hiện" variant="success" :dot="false" />
              </td>
            </tr>
            <tr>
              <td class="ef-cell-strong">Nguồn nước tưới</td>
              <td>QCVN 08-MT:2015/BTNMT</td>
              <td>Hệ thống lọc RO khử khuẩn UV</td>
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
