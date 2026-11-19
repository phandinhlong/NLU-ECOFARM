<script setup lang="ts">
import { ref, watchEffect, computed } from 'vue'
import { generateQrDataUrl } from '@/utils/qrcode'

const props = defineProps<{
  batchCode?: string
  varietyName?: string
  unitCount?: number
  brix?: number
  harvestDate?: string
  traceUrl?: string
  chainLabel?: string
  polygonBlock?: string
  polygonTxHash?: string
}>()

// Chỉ dùng URL do backend ký sẵn. Không fallback sang /t/{batchCode} vì app
// Flutter yêu cầu /t/{code 24 ký tự}?p=...&s=...
const targetQrUrl = computed(() =>
  props.traceUrl && props.traceUrl.startsWith('http') ? props.traceUrl : '',
)

const displayUrl = computed(() =>
  targetQrUrl.value.replace(/^https?:\/\//, '').split('?')[0],
)

// QR Code dạng PNG Data URL. Kích thước lớn để in tem không bị vỡ điểm ảnh.
const qrDataUrl = ref<string>('')
watchEffect(async () => {
  if (!targetQrUrl.value) {
    qrDataUrl.value = ''
    return
  }
  try {
    qrDataUrl.value = await generateQrDataUrl(targetQrUrl.value, 512)
  } catch {
    qrDataUrl.value = ''
  }
})
</script>

<template>
  <div class="d-flex justify-content-center p-3 rounded-3 bg-body-tertiary border">
    <!-- Physical 50x30mm aspect ratio label: Chỉ 1 tem QR đại diện cho cả lô dưa -->
    <div id="ef-printable-single-sticker" class="ef-sticker-card position-relative bg-body p-2 rounded-2 border">
      <div class="d-flex align-items-center h-100 gap-2">
        <!-- QR Code PNG từ thư viện qrcode chuẩn -->
        <div
          class="ef-qr-box bg-white p-1 rounded border flex-shrink-0 d-flex align-items-center justify-content-center"
        >
          <img
            v-if="qrDataUrl"
            :src="qrDataUrl"
            :alt="`QR Code ${batchCode || ''}`"
            width="116"
            height="116"
            style="display:block; width:100%; height:100%; object-fit:contain;"
          />
          <div v-else class="ef-qr-placeholder d-flex align-items-center justify-content-center text-body-tertiary">
            <span style="font-size:8px;line-height:1.1;text-align:center;">Tem QR<br />chưa sẵn sàng</span>
          </div>
        </div>

        <!-- Info fields -->
        <div class="flex-grow-1 min-vw-0 d-flex flex-column justify-content-between h-100">
          <!-- Top header -->
          <div class="d-flex align-items-center justify-content-between pb-1 border-bottom">
            <div class="d-flex align-items-center gap-1">
              <span class="badge rounded-circle bg-primary text-white p-1 d-flex align-items-center justify-content-center" style="width: 16px; height: 16px; font-size: 8px;">
                EF
              </span>
              <span class="fw-bold text-body lh-1" style="font-size: 11px;">EcoFarm</span>
            </div>

            <div class="d-flex align-items-center gap-1">
              <span class="badge bg-success-subtle text-success-emphasis border border-success-subtle ef-badge-micro">
                VietGAP
              </span>
              <span class="badge bg-primary-subtle text-primary-emphasis border border-primary-subtle ef-badge-micro">
                {{ chainLabel || 'BESU' }}
              </span>
            </div>
          </div>

          <!-- Product info -->
          <div class="min-vw-0 py-1">
            <div class="text-uppercase fw-semibold text-body-secondary ef-sticker-sublabel">
              Tem truy xuất cả lô
            </div>
            <div class="fw-bold text-body text-truncate ef-sticker-title">
              {{ varietyName || 'Dưa lưới Vân Nhật' }}
            </div>
            <div class="text-body-secondary ef-sticker-meta text-truncate">
              Lô: {{ batchCode || '—' }}
            </div>
            <div class="text-body-tertiary font-monospace ef-sticker-id text-truncate">
              Quy mô: {{ unitCount ? `${unitCount.toLocaleString('vi-VN')} quả` : '—' }}
            </div>
            <div class="d-flex align-items-center gap-1.5 mt-1">
              <span class="badge bg-success ef-badge-micro">
                {{ brix ? `${brix}° Bx` : '—' }}
              </span>
              <span class="text-body-secondary ef-sticker-meta">
                Thu: {{ harvestDate || '—' }}
              </span>
            </div>
          </div>

          <!-- Bottom footer -->
          <div class="d-flex align-items-center justify-content-between pt-1 border-top text-body-secondary ef-sticker-footer">
            <span class="font-monospace text-primary text-truncate">{{ displayUrl || '—' }}</span>
            <span class="text-end text-truncate ms-1">{{ polygonBlock || chainLabel || 'Besu' }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ef-sticker-card {
  width: 100%;
  max-width: 380px;
  min-height: 168px;
  background-color: var(--bs-body-bg);
  border: 1px dashed var(--bs-border-color) !important;
}

.ef-qr-box {
  width: 126px;
  height: 126px;
}

.ef-qr-placeholder {
  width: 100%;
  height: 100%;
  background: #f1f5f9;
  border-radius: 4px;
}

.ef-badge-micro {
  font-size: 8.5px;
  padding: 2px 4px;
  font-weight: 600;
  letter-spacing: 0.2px;
}

.ef-sticker-sublabel {
  font-size: 9px;
  letter-spacing: 0.4px;
}

.ef-sticker-title {
  font-size: 11.5px;
  line-height: 1.25;
}

.ef-sticker-meta {
  font-size: 9.5px;
  line-height: 1.3;
}

.ef-sticker-id {
  font-size: 9px;
  line-height: 1.2;
}

.ef-sticker-footer {
  font-size: 8.5px;
}
</style>
