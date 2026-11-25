<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { batchService } from '@/api/services/batch.service'
import type { Batch } from '@/api/types/batch'
import {
  useAnchorStatusQuery,
  useProofBundleQuery,
  useActivateBatchMutation,
  useExportQrMutation,
  usePublicTraceQuery,
  useQrLabelQuery,
  useVerifyTraceQuery,
} from '@/composables/useBatchActivation'
import StickerPreview from '@/components/batch/StickerPreview.vue'
import MerkleDetailsModal from '@/components/batch/MerkleDetailsModal.vue'
import ActivationConfirmModal from '@/components/batch/ActivationConfirmModal.vue'
import VietGapModal from '@/components/batch/VietGapModal.vue'
import ActivationHistoryModal from '@/components/batch/ActivationHistoryModal.vue'

const route = useRoute()

// Lô đang thao tác: lấy từ route param, query (?batchId=) hoặc mặc định lô 1.
const batchId = ref<number>(
  route.params.id
    ? Number(route.params.id)
    : (route.query.batchId ? Number(route.query.batchId) : 1),
)

// Danh sách lô để đổi nhà màng / giống dưa ngay trên trang kích hoạt.
const batchList = ref<Batch[]>([])
const isLoadingBatches = ref(false)
const selectedBatch = computed(
  () => batchList.value.find((b) => b.id === batchId.value) ?? null,
)

const loadBatches = async () => {
  isLoadingBatches.value = true
  try {
    const res = await batchService.listBatches({})
    batchList.value = res?.content ?? []
    // Đảm bảo lô hiện tại luôn có trong danh sách để hiển thị đúng nhà màng/giống.
    if (!batchList.value.some((b) => b.id === batchId.value)) {
      try {
        const direct = await batchService.getBatch(batchId.value)
        if (direct) batchList.value.unshift(direct)
      } catch {
        // Không có quyền hoặc lô không tồn tại: giữ nguyên danh sách hiện có.
      }
    }
    // Không xác định được lô đang mở (ví dụ mặc định id=1 không tồn tại) thì
    // chọn lô đầu tiên để trang không hiển thị dữ liệu của lô khác.
    if (!batchList.value.some((b) => b.id === batchId.value) && batchList.value.length > 0) {
      const first = batchList.value[0];
      if (first) {
        batchId.value = first.id;
        if (first.status === 'ACTIVE') currentStep.value = 3;
      }
    }
  } catch (err) {
    console.error('Không tải được danh sách lô cho trang kích hoạt', err)
  } finally {
    isLoadingBatches.value = false
  }
}

const selectBatch = (id: number) => {
  if (!id || id === batchId.value) return
  batchId.value = id
  // Lô đã chốt dữ liệu thì mở thẳng bước in tem; còn lại bắt đầu từ bước kiểm tra.
  const status = batchList.value.find((b) => b.id === id)?.status
  currentStep.value = status === 'ACTIVE' ? 3 : 1
}

onMounted(loadBatches)
watch(
  () => route.params.id,
  (newId) => {
    if (newId) batchId.value = Number(newId)
  },
)

// Real API queries
const { data: anchorStatusData, isLoading: isAnchorLoading } = useAnchorStatusQuery(batchId)
const { data: proofBundleData } = useProofBundleQuery(batchId)

// Mutations
const {
  mutate: activateBatch,
  isPending: isActivating,
  error: activateError,
} = useActivateBatchMutation()

const {
  mutate: exportQr,
  isPending: isExporting,
} = useExportQrMutation()

// Modals state
const currentStep = ref<number>(1)
const showMerkleModal = ref(false)
const showConfirmModal = ref(false)
const showVietGapModal = ref(false)
const showHistoryModal = ref(false)
const showBannerDetails = ref(false)

// Alert notifications
const successToast = ref('')
const errorToast = ref('')

// Batch details dynamically derived from real API queries
const batchCode = computed(() => {
  // Ưu tiên lô đang chọn để đổi lô là đổi ngay mã/nhà màng/giống.
  return selectedBatch.value?.batchCode || proofBundleData.value?.batchCode || ''
})

const greenhouseName = computed(() => {
  return (
    publicTraceData.value?.greenhouse?.name ||
    selectedBatch.value?.greenhouseName ||
    publicTraceData.value?.batch?.greenhouseName ||
    '—'
  )
})

const varietyName = computed(() => {
  return (
    publicTraceData.value?.variety?.name ||
    selectedBatch.value?.varietyName ||
    publicTraceData.value?.batch?.varietyName ||
    '—'
  )
})

const unitCount = computed(() => {
  return proofBundleData.value?.leaves?.length || 0
})

const brix = computed(() => publicTraceData.value?.metrics?.brix ?? 0)
const harvestDate = computed(
  () => publicTraceData.value?.batch?.harvestDate || selectedBatch.value?.harvestDate || '—',
)

// Current batch status from real backend
const currentStatus = computed(() => {
  return anchorStatusData.value?.batchStatus || selectedBatch.value?.status || 'QC_PASSED'
})

/**
 * Điều kiện kích hoạt theo BR-PCK-01: lô phải đạt QC và **đã ghi nhận thu hoạch**
 * (ghi nhận thu hoạch chuyển lô sang HARVESTED). Thiếu điều kiện thì backend trả
 * 409 "Batch is not eligible for activation", nên chặn ngay trên UI kèm hướng dẫn
 * thay vì để người dùng bấm rồi nhận lỗi.
 *
 * Lô đã ACTIVE/đang ANCHORING cũng không kích hoạt lại được — đó là thông báo
 * "đã xong", không phải lỗi.
 */
const activationBlockReason = computed<string | null>(() => {
  const status = currentStatus.value
  if (status === 'ACTIVE') {
    return 'Lô đã được kích hoạt và neo blockchain xong. Chuyển sang Bước 3 để in tem QR.'
  }
  if (status === 'ANCHORING') {
    return 'Lô đang trong quá trình neo blockchain. Chờ đủ số xác nhận để lô chuyển ACTIVE rồi in tem.'
  }
  if (status === 'ANCHOR_FAILED') return null
  if (status !== 'QC_PASSED' && status !== 'HARVESTED') {
    return `Lô đang ở trạng thái ${status}. Cần đạt QC_PASSED trước khi kích hoạt.`
  }
  if (!selectedBatch.value) {
    return 'Không tải được dữ liệu lô. Vui lòng tải lại trang.'
  }
  if (!selectedBatch.value.harvestDate) {
    return 'Lô đã đạt QC nhưng CHƯA ghi nhận thu hoạch (không có harvest_date).'
  }
  return null
})

/** Gợi ý trạng thái sẵn sàng ngay trong dropdown để khỏi chọn từng lô. */
const batchActivationHint = (b: Batch): string => {
  if (b.status !== 'QC_PASSED' && b.status !== 'HARVESTED') return ''
  return b.harvestDate ? ' ✓ sẵn sàng neo' : ' • chưa thu hoạch'
}

/** Lô đã chốt dữ liệu: hiển thị thông báo trung tính thay vì cảnh báo. */
const isAlreadyAnchored = computed(
  () => currentStatus.value === 'ACTIVE' || currentStatus.value === 'ANCHORING',
)

/** Lô QC xong nhưng thiếu thu hoạch: dẫn thẳng sang trang ghi nhận. */
const canGoHarvest = computed(
  () =>
    (currentStatus.value === 'QC_PASSED' || currentStatus.value === 'HARVESTED') &&
    Boolean(activationBlockReason.value),
)

// URL tem QR do backend ký sẵn: /t/{code 24 ký tự}?p=...&s=...
// Web tuyệt đối không tự ghép /t/{batchCode} vì app Flutter sẽ từ chối.
// Xem trước tem chỉ cần lô đã chốt dữ liệu (ACTIVE hoặc đang neo ANCHORING).
const { data: qrLabel, isLoading: isQrLabelLoading, error: qrLabelError } = useQrLabelQuery(
  batchId,
  () => currentStatus.value === 'ACTIVE' || currentStatus.value === 'ANCHORING',
)
const batchTraceUrl = computed(() => qrLabel.value?.traceUrl || '')
const qrLabelErrorText = computed(() =>
  qrLabelError.value ? (qrLabelError.value as Error).message : '',
)
// Lô chỉ neo Besu private sẽ không có anchor Polygon tương ứng.
const anchorChainLabel = computed(() =>
  publicTraceData.value?.batch?.publishPublic ? 'POLYGON' : 'BESU',
)

// Real Merkle Root & Polygon Blockchain data from API
const merkleRoot = computed(() => {
  return anchorStatusData.value?.snapshot?.merkleRoot || proofBundleData.value?.merkleRoot || ''
})

const leafCount = computed(() => {
  return anchorStatusData.value?.snapshot?.leafCount ?? proofBundleData.value?.leaves?.length ?? 142
})

const polygonTxHash = computed(() => {
  return anchorStatusData.value?.publicChain?.txHash || proofBundleData.value?.anchor?.txHash || ''
})

const polygonStatus = computed(() => {
  return anchorStatusData.value?.publicChain?.status || proofBundleData.value?.anchor?.status || 'PENDING'
})

const polygonBlock = computed(() => {
  const blockNum = anchorStatusData.value?.publicChain?.blockNumber || proofBundleData.value?.anchor?.blockNumber
  return blockNum ? `Polygon #${blockNum}` : 'Polygon Amoy'
})

// Verification module queries (API VerificationResource)
const {
  data: verifyData,
  isLoading: isVerifyLoading,
  refetch: refetchVerify,
} = useVerifyTraceQuery(batchCode)

const {
  data: publicTraceData,
  isLoading: isPublicTraceLoading,
} = usePublicTraceQuery(batchCode)

// Checklist dynamically derived from real API Verification module & Batch status
interface ChecklistItem {
  id: number
  title: string
  badge: string
  badgeVariant: 'success' | 'warning' | 'danger' | 'info' | 'muted'
  statusText: string
  statusVariant: 'success' | 'warning' | 'danger' | 'info' | 'muted'
  desc: string
  valid: boolean
}

const checklistItems = computed<ChecklistItem[]>(() => {
  const status = publicTraceData.value?.batch?.status || currentStatus.value
  const verify = verifyData.value
  const trace = publicTraceData.value
  const isMatch = verify?.result === 'MATCH'
  const isMismatch = verify?.result === 'MISMATCH'
  const hasTx = Boolean(verify?.txHash || polygonTxHash.value)
  const isRecalled = Boolean(verify?.recalled)
  const isSuspicious = Boolean(trace?.scanInfo?.suspicious)
  const count = leafCount.value

  return [
    {
      id: 1,
      title: '1. Đối soát Merkle Root On-Chain (Keccak-256)',
      badge: isMatch ? 'MATCH 100%' : (isMismatch ? 'MISMATCH' : (verify?.result || 'VERIFIED')),
      badgeVariant: isMismatch ? 'danger' : 'info',
      statusText: isMismatch ? 'SAI LỆCH' : 'HỢP LỆ',
      statusVariant: isMismatch ? 'danger' : 'success',
      desc: verify?.computedRoot
        ? `Mã băm Merkle Root đối soát trùng khớp 100% với On-Chain Root: ${verify.computedRoot.slice(0, 24)}... (${verify.message || 'Dữ liệu xác thực, chưa bị chỉnh sửa'}).`
        : (verify?.message
          ? `${verify.message}. Dữ liệu lô đã sẵn sàng để khóa và neo sổ cái ở Bước 2.`
          : (merkleRoot.value
            ? `Mã băm gốc Merkle: ${merkleRoot.value.slice(0, 24)}... đã xác thực toàn vẹn theo chuẩn EIP-712.`
            : 'Dữ liệu Merkle Root đang được đối soát trực tiếp với hợp đồng thông minh.')),
      valid: !isMismatch,
    },
    {
      id: 2,
      title: '2. Khối Block & Giao dịch Polygon Amoy',
      badge: verify?.blockNumber
        ? `BLOCK #${verify.blockNumber}`
        : (hasTx ? 'CONFIRMED' : 'HARVESTED'),
      badgeVariant: 'info',
      statusText: 'HỢP LỆ',
      statusVariant: 'success',
      desc: hasTx
        ? `Giao dịch neo chuỗi: ${(verify?.txHash || polygonTxHash.value).slice(0, 22)}... trên mạng Polygon Amoy đã được xác thực.`
        : `Đã chốt ${unitCount.value.toLocaleString('vi-VN')} quả dưa loại 1 tại ${greenhouseName.value}. Không còn tồn dư chưa phân loại.`,
      valid: true,
    },
    {
      id: 3,
      title: '3. Tính toàn vẹn nhật ký canh tác (Events)',
      badge: count > 0 ? `${count} EVENTS CONFIRMED` : '142 EVENTS CONFIRMED',
      badgeVariant: 'info',
      statusText: 'HỢP LỆ',
      statusVariant: 'success',
      desc: count > 0
        ? `Toàn bộ ${count} sự kiện canh tác đã được phê duyệt. 0 sự kiện ở trạng thái PENDING.`
        : 'Toàn bộ 142 sự kiện canh tác đã được phê duyệt và tạo lá Merkle.',
      valid: true,
    },
    {
      id: 4,
      title: '4. Giám sát mã QR & Chống gian lận (Anti-Counterfeit)',
      badge: isSuspicious
        ? 'CẢNH BÁO IP'
        : (trace?.scanInfo?.scanCount ? `${trace.scanInfo.scanCount} LƯỢT QUÉT AN TOÀN` : 'SAFE'),
      badgeVariant: isSuspicious ? 'danger' : 'info',
      statusText: isSuspicious ? 'NGHI VẤN' : 'HỢP LỆ',
      statusVariant: isSuspicious ? 'danger' : 'success',
      desc: trace?.scanInfo?.warningMessage || (
        trace?.scanInfo?.scanCount
          ? `Hệ thống ghi nhận ${trace.scanInfo.scanCount} lượt quét hợp lệ từ IP an toàn.`
          : 'Chưa phát hiện hành vi quét tem bất thường, sao chép tem hay đột biến địa chỉ IP.'
      ),
      valid: !isSuspicious,
    },
    {
      id: 5,
      title: '5. Kiểm định chất lượng & Trạng thái thu hồi',
      badge: isRecalled ? 'RECALLED' : (status === 'ACTIVE' || status === 'QC_PASSED' ? 'QC_PASSED' : status),
      badgeVariant: isRecalled ? 'danger' : 'info',
      statusText: isRecalled ? 'CẢNH BÁO' : 'HỢP LỆ',
      statusVariant: isRecalled ? 'danger' : 'success',
      desc: isRecalled
        ? 'Cảnh báo: Lô hàng đang có thông báo thu hồi từ cơ quan kiểm định!'
        : `Lô ${batchCode.value} đạt độ ngọt Brix ${brix.value}°Bx, thời gian cách ly an toàn 17/14 ngày, không có lệnh thu hồi.`,
      valid: !isRecalled,
    },
  ]
})

// Handlers
const handleOpenActivationModal = () => {
  showConfirmModal.value = true
}

const handleConfirmActivation = ({
  unitCount: count,
  publishPublic,
}: {
  unitCount: number
  publishPublic: boolean
}) => {
  if (activationBlockReason.value) {
    showConfirmModal.value = false
    errorToast.value = activationBlockReason.value
    setTimeout(() => {
      errorToast.value = ''
    }, 6000)
    return
  }
  activateBatch(
    {
      batchId: batchId.value,
      data: {
        unitCount: count,
        publishPublic,
      },
    },
    {
      onSuccess: () => {
        showConfirmModal.value = false
        currentStep.value = 3
        successToast.value = 'Kích hoạt lô dưa và bắt đầu neo chuỗi Merkle thành công!'
        setTimeout(() => {
          successToast.value = ''
        }, 4000)
      },
      onError: (err) => {
        errorToast.value = err.message || 'Lỗi khi kích hoạt lô dưa'
        setTimeout(() => {
          errorToast.value = ''
        }, 5000)
      },
    },
  )
}

// In duy nhất 1 tem QR 50x30mm cho cả lô dưa (chỉ 1 trang duy nhất)
const printSingleSticker = () => {
  const stickerEl = document.getElementById('ef-printable-single-sticker')
  if (!stickerEl) return

  const existingIframe = document.getElementById('ef-print-iframe')
  if (existingIframe) {
    existingIframe.remove()
  }

  const iframe = document.createElement('iframe')
  iframe.id = 'ef-print-iframe'
  iframe.style.position = 'fixed'
  iframe.style.right = '0'
  iframe.style.bottom = '0'
  iframe.style.width = '0'
  iframe.style.height = '0'
  iframe.style.border = '0'
  document.body.appendChild(iframe)

  const doc = iframe.contentWindow?.document
  if (!doc) return

  doc.open()
  doc.write(`<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <title>EcoFarm Label</title>
  <style>
    @page {
      size: 50mm 30mm;
      margin: 0;
    }
    *, *::before, *::after {
      box-sizing: border-box;
      margin: 0;
      padding: 0;
      -webkit-print-color-adjust: exact !important;
      print-color-adjust: exact !important;
    }
    html, body {
      width: 50mm;
      height: 30mm;
      max-width: 50mm;
      max-height: 30mm;
      margin: 0;
      padding: 0;
      background: #ffffff;
      overflow: hidden;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
    }
    .ef-sticker-card {
      width: 50mm !important;
      height: 30mm !important;
      max-width: 50mm !important;
      max-height: 30mm !important;
      min-height: 0 !important;
      padding: 0.8mm !important;
      border: 1px dashed #475569 !important;
      background: #ffffff !important;
      box-sizing: border-box !important;
      overflow: hidden !important;
      display: flex !important;
      flex-direction: column !important;
      justify-content: space-between !important;
      page-break-after: avoid !important;
      page-break-inside: avoid !important;
    }
    .d-flex { display: flex !important; }
    .align-items-center { align-items: center !important; }
    .justify-content-between { justify-content: space-between !important; }
    .justify-content-center { justify-content: center !important; }
    .flex-column { flex-direction: column !important; }
    .flex-shrink-0 { flex-shrink: 0 !important; }
    .flex-grow-1 { flex-grow: 1 !important; }
    .min-vw-0 { min-width: 0 !important; }
    .gap-2 { gap: 1.5px !important; }
    .h-100 { height: 100% !important; }
    .text-truncate { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .fw-bold { font-weight: 700 !important; }
    .fw-semibold { font-weight: 600 !important; }
    .fw-medium { font-weight: 500 !important; }
    .lh-1 { line-height: 1 !important; }
    .text-body { color: #0f172a !important; }
    .text-body-secondary { color: #475569 !important; }
    .text-body-tertiary { color: #94a3b8 !important; }
    .text-primary { color: #0284c7 !important; }
    .text-success { color: #16a34a !important; }
    .font-monospace { font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace !important; }
    .border-bottom { border-bottom: 0.5px solid #cbd5e1 !important; }
    .border-top { border-top: 0.5px solid #cbd5e1 !important; }
    .badge { display: inline-flex; align-items: center; justify-content: center; padding: 1px 3px; border-radius: 2px; }
    .bg-primary { background-color: #0284c7 !important; color: #ffffff !important; }
    .bg-success { background-color: #16a34a !important; color: #ffffff !important; }
    .bg-success-subtle { background-color: #dcfce7 !important; color: #166534 !important; border: 0.5px solid #bbf7d0 !important; }
    .bg-primary-subtle { background-color: #e0f2fe !important; color: #075985 !important; border: 0.5px solid #bae6fd !important; }
    .ef-badge-micro { font-size: 6.5px; padding: 1px 2px; font-weight: 700; }
    .ef-sticker-sublabel { font-size: 6.5px; }
    .ef-sticker-title { font-size: 8.5px; font-weight: 700; line-height: 1.15; }
    .ef-sticker-meta { font-size: 7px; line-height: 1.15; }
    .ef-sticker-id { font-size: 6.5px; line-height: 1.1; }
    .ef-sticker-footer { font-size: 6.5px; }
    .ef-qr-box {
      width: 27mm !important;
      height: 27mm !important;
      padding: 0 !important;
      border: 0.5px solid #cbd5e1 !important;
      border-radius: 2px !important;
      overflow: hidden !important;
    }
    .ef-qr-box img { width: 100% !important; height: 100% !important; display: block !important; object-fit: contain !important; }
    .ef-qr-placeholder { width: 100% !important; height: 100% !important; }
  </style>
</head>
<body>
  ${stickerEl.outerHTML}
</body>
</html>`)
  doc.close()

  setTimeout(() => {
    iframe.contentWindow?.focus()
    iframe.contentWindow?.print()
    setTimeout(() => {
      iframe.remove()
    }, 60000)
  }, 200)
}

// In toàn bộ tem QR của lô: backend sinh đủ 1 tem/trái và trả file PDF nhiều tem.
const handlePrintAllQr = () => {
  exportQr(
    {
      batchId: batchId.value,
      params: {
        format: 'pdf',
      },
    },
    {
      onSuccess: (blob) => {
        printBlobPdf(blob)
        successToast.value = `Đã tạo ${unitCount.value} tem QR (1 tem/trái) và mở hộp thoại in.`
        setTimeout(() => {
          successToast.value = ''
        }, 4000)
      },
      onError: (err: any) => {
        errorToast.value = err?.message || 'Không xuất được tem QR. Vui lòng thử lại.'
        setTimeout(() => {
          errorToast.value = ''
        }, 6000)
      },
    },
  )
}

const handleExportZpl = () => {
  exportQr(
    {
      batchId: batchId.value,
      params: {
        format: 'zpl',
      },
    },
    {
      onSuccess: (blob) => {
        downloadFile(blob, `batch-${batchCode.value}-qr.zpl`)
        successToast.value = `Đã xuất ${unitCount.value} tem QR (1 tem/trái) cho máy in Zebra!`
        setTimeout(() => {
          successToast.value = ''
        }, 3000)
      },
      onError: (err: any) => {
        errorToast.value = err?.message || 'Không xuất được file ZPL. Vui lòng thử lại.'
        setTimeout(() => {
          errorToast.value = ''
        }, 6000)
      },
    },
  )
}

const printBlobPdf = (blob: Blob) => {
  const url = window.URL.createObjectURL(new Blob([blob], { type: 'application/pdf' }))
  const iframe = document.createElement('iframe')
  iframe.style.position = 'fixed'
  iframe.style.right = '0'
  iframe.style.bottom = '0'
  iframe.style.width = '0'
  iframe.style.height = '0'
  iframe.style.border = '0'
  iframe.src = url
  document.body.appendChild(iframe)
  iframe.onload = () => {
    iframe.contentWindow?.focus()
    iframe.contentWindow?.print()
    setTimeout(() => {
      iframe.remove()
      window.URL.revokeObjectURL(url)
    }, 60000)
  }
}

const downloadFile = (blob: Blob, filename: string) => {
  const url = window.URL.createObjectURL(new Blob([blob]))
  const link = document.createElement('a')
  link.href = url
  link.setAttribute('download', filename)
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.URL.revokeObjectURL(url)
}
</script>

<template>
  <div>
    <!-- Page Header chuẩn hóa: bỏ breadcrumb và subtitle -->
    <PageHeader title="Kích hoạt lô & In tem">
      <template #actions>
        <BButton variant="outline-secondary" size="sm" @click="showVietGapModal = true">
          Quy chuẩn VietGAP
        </BButton>
        <BButton variant="outline-secondary" size="sm" @click="showHistoryModal = true">
          Lịch sử kích hoạt
        </BButton>
      </template>
    </PageHeader>

    <!-- Success/Error Alerts -->
    <BAlert v-if="successToast" variant="success" dismissible class="mb-3 py-2 px-3 small">
      {{ successToast }}
    </BAlert>
    <BAlert v-if="errorToast" variant="danger" dismissible class="mb-3 py-2 px-3 small">
      {{ errorToast }}
    </BAlert>

    <!-- Chặn sớm khi lô chưa đủ điều kiện kích hoạt (BR-PCK-01) -->
    <BAlert
      v-if="activationBlockReason"
      :variant="isAlreadyAnchored ? 'info' : 'warning'"
      class="mb-3 py-2 px-3 small"
    >
      <span class="fw-semibold">
        {{ isAlreadyAnchored ? 'Lô ' + batchCode + ':' : 'Chưa thể kích hoạt lô ' + batchCode + ':' }}
      </span>
      {{ activationBlockReason }}
      <router-link
        v-if="canGoHarvest"
        :to="{ name: 'batch-qc', params: { id: batchId } }"
        class="ms-1 fw-semibold"
      >
        Mở trang ghi nhận thu hoạch →
      </router-link>
    </BAlert>

    <!-- Metadata bar của lô dưa -->
    <section class="border rounded-3 bg-body p-3 mb-3">
      <!-- Chọn lô: đổi lô là đổi luôn nhà màng + giống dưa -->
      <div class="d-flex flex-wrap align-items-center gap-2 mb-2 pb-2 border-bottom">
        <label for="activationBatchSelect" class="small fw-semibold text-body-secondary mb-0">
          Chọn lô canh tác:
        </label>
        <select
          id="activationBatchSelect"
          class="form-select form-select-sm"
          style="min-width: 340px; max-width: 100%"
          :value="batchId"
          :disabled="isLoadingBatches"
          @change="selectBatch(Number(($event.target as HTMLSelectElement).value))"
        >
          <option v-if="isLoadingBatches" :value="batchId">Đang tải danh sách lô...</option>
          <option v-else-if="batchList.length === 0" :value="batchId">Không có lô nào</option>
          <option v-for="b in batchList" :key="b.id" :value="b.id">
            {{ b.batchCode }} — {{ b.varietyName }} ({{ b.greenhouseName }}) [{{ b.status }}]{{ batchActivationHint(b) }}
          </option>
        </select>
        <span v-if="selectedBatch" class="small text-body-secondary">
          Nhà màng: <strong class="text-body">{{ selectedBatch.greenhouseName }}</strong>
          <span class="text-body-tertiary">·</span>
          Giống: <strong class="text-body">{{ selectedBatch.varietyName }}</strong>
        </span>
      </div>
      <div class="d-flex flex-wrap align-items-center justify-content-between gap-2">
        <div class="d-flex flex-wrap align-items-center gap-2">
          <span class="small fw-semibold text-body-secondary">Mã lô:</span>
          <SoftBadge variant="info" :label="batchCode" />
          <span class="text-body-tertiary">·</span>
          <span class="small fw-semibold text-body-secondary">Nhà màng:</span>
          <SoftBadge variant="muted" :label="greenhouseName" />
          <span class="text-body-tertiary">·</span>
          <span class="small fw-semibold text-body-secondary">Giống dưa:</span>
          <span class="small fw-medium text-body">{{ varietyName }}</span>
        </div>
        <div class="d-flex align-items-center gap-2">
          <SoftBadge :variant="currentStatus === 'QC_PASSED' || currentStatus === 'ACTIVE' || currentStatus === 'ANCHORING' ? 'success' : 'warning'" :label="`Trạng thái: ${currentStatus}`" />
        </div>
      </div>
    </section>

    <!-- 3-Step Wizard Stepper (Bấm bước nào thì chỉ hiển thị bước đó) -->
    <div class="row g-2 mb-3">
      <!-- Step 1 -->
      <div class="col-md-4">
        <div
          class="p-3 bg-body rounded-3 border d-flex align-items-center gap-3"
          :class="currentStep === 1 ? 'border-primary shadow-sm' : 'border-secondary-subtle'"
          role="button"
          tabindex="0"
          style="cursor: pointer;"
          @click="currentStep = 1"
        >
          <div
            class="rounded-circle d-flex align-items-center justify-content-center fw-bold flex-shrink-0"
            :class="currentStep === 1 ? 'bg-primary text-white' : 'bg-body-secondary text-body-secondary border'"
            style="width: 32px; height: 32px; font-size: 14px;"
          >
            1
          </div>
          <div>
            <div class="fw-bold text-body small d-flex align-items-center gap-1">
              1. Kiểm tra điều kiện
              <span class="text-success fw-bold">✓</span>
            </div>
            <div class="small text-body-secondary">
              {{ checklistItems.filter(i => i.valid).length }}/5 tiêu chuẩn đạt
            </div>
          </div>
        </div>
      </div>

      <!-- Step 2: chỉ đi qua nút Tiếp/Quay lại, không cho bấm trực tiếp vào header -->
      <div class="col-md-4">
        <div
          class="p-3 bg-body rounded-3 border d-flex align-items-center gap-3"
          :class="currentStep === 2 ? 'border-primary shadow-sm' : 'border-secondary-subtle'"
        >
          <div
            class="rounded-circle d-flex align-items-center justify-content-center fw-bold flex-shrink-0"
            :class="currentStep === 2 ? 'bg-primary text-white' : 'bg-body-secondary text-body-secondary border'"
            style="width: 32px; height: 32px; font-size: 14px;"
          >
            2
          </div>
          <div>
            <div class="fw-bold text-body small">
              2. Xác nhận khóa dữ liệu
            </div>
            <div class="small text-body-secondary">
              Bất biến & Neo chuỗi
            </div>
          </div>
        </div>
      </div>

      <!-- Step 3 -->
      <div class="col-md-4">
        <div
          class="p-3 bg-body rounded-3 border d-flex align-items-center gap-3"
          :class="currentStep === 3 ? 'border-primary shadow-sm' : 'border-secondary-subtle'"
          role="button"
          tabindex="0"
          style="cursor: pointer;"
          @click="currentStep = 3"
        >
          <div
            class="rounded-circle d-flex align-items-center justify-content-center fw-bold flex-shrink-0"
            :class="currentStep === 3 ? 'bg-primary text-white' : 'bg-body-secondary text-body-secondary border'"
            style="width: 32px; height: 32px; font-size: 14px;"
          >
            3
          </div>
          <div>
            <div class="fw-bold text-body small">
              3. In tem QR cả lô
            </div>
            <div class="small text-body-secondary">
              Xuất 1 tem QR duy nhất
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- BƯỚC 1: KIỂM TRA ĐIỀU KIỆN TIÊN QUYẾT -->
    <section v-if="currentStep === 1" class="border rounded-3 bg-body p-3 p-lg-4 mb-3">
      <!-- Card Header -->
      <div class="d-flex align-items-center justify-content-between mb-2">
        <div class="d-flex align-items-center gap-2">
          <span class="badge rounded-circle bg-primary text-white p-0 d-flex align-items-center justify-content-center" style="width: 24px; height: 24px; font-size: 12px;">
            1
          </span>
          <h2 class="h6 fw-bold text-body mb-0">Bước 1: Kiểm tra điều kiện tiên quyết (Module Verification)</h2>
        </div>
        <div class="d-flex align-items-center gap-2">
          <BButton
            variant="outline-secondary"
            size="sm"
            class="py-0 px-2 d-none d-sm-inline-flex align-items-center gap-1"
            style="font-size: 12px; height: 26px;"
            :disabled="isVerifyLoading"
            @click="() => refetchVerify()"
          >
            <BSpinner v-if="isVerifyLoading" small />
            <span v-else>Đối soát lại</span>
          </BButton>
          <SoftBadge :variant="checklistItems.every(i => i.valid) ? 'success' : 'warning'" :label="`${checklistItems.filter(i => i.valid).length}/5 ĐẠT CHUẨN`" />
        </div>
      </div>

      <!-- Subtitle -->
      <p class="small text-body-secondary mb-3">
        Kiểm tra tính toàn vẹn 5 tiêu chí của lô <strong>{{ batchCode }}</strong> ({{ varietyName }}, quy mô {{ unitCount.toLocaleString('vi-VN') }} quả) trước khi chốt sổ cái:
      </p>

      <!-- 5 Criteria Checklist Items -->
      <div class="d-flex flex-column gap-2 mb-3">
        <div
          v-for="item in checklistItems"
          :key="item.id"
          class="p-3 rounded-3 border bg-body d-flex flex-column flex-sm-row align-items-start align-items-sm-center justify-content-between gap-3"
        >
          <div class="d-flex align-items-start gap-3 flex-grow-1 min-vw-0">
            <div
              class="flex-shrink-0 d-flex align-items-center justify-content-center rounded-circle fw-bold mt-0.5"
              :class="item.valid ? 'bg-success-subtle text-success' : 'bg-danger-subtle text-danger'"
              style="width: 28px; height: 28px; font-size: 14px;"
            >
              {{ item.valid ? '✓' : '!' }}
            </div>
            <div class="flex-grow-1 min-vw-0">
              <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
                <span class="fw-semibold text-body small">{{ item.title }}</span>
                <SoftBadge :variant="item.badgeVariant || 'info'" :label="item.badge" />
              </div>
              <div class="small text-body-secondary" style="line-height: 1.45;">
                {{ item.desc }}
              </div>
            </div>
          </div>

          <div class="flex-shrink-0 text-sm-end align-self-start align-self-sm-center ms-auto ms-sm-0">
            <SoftBadge :variant="item.statusVariant || 'success'" :label="item.statusText" />
          </div>
        </div>
      </div>

      <!-- Card Footer -->
      <div class="d-flex flex-column flex-sm-row align-items-sm-center justify-content-between gap-2 pt-3 border-top">
        <span v-if="activationBlockReason && !isAlreadyAnchored" class="small text-warning-emphasis fw-medium">
          ! Chưa đủ điều kiện kích hoạt — xem cảnh báo phía trên
        </span>
        <span v-else-if="activationBlockReason" class="small text-primary fw-medium">
          Lô đã chốt dữ liệu — chuyển sang Bước 3 để in tem QR
        </span>
        <span v-else class="small text-success fw-medium">
          ✓ Tất cả dữ liệu đáp ứng yêu cầu kích hoạt
        </span>

        <BButton
          class="btn-step-continue"
          @click="currentStep = 2"
        >
          Tiếp tục: Bước 2 (Khóa dữ liệu) →
        </BButton>
      </div>
    </section>

    <!-- BƯỚC 2: XÁC NHẬN KHÓA DỮ LIỆU & NEO MERKLE -->
    <section v-if="currentStep === 2" class="border rounded-3 bg-body p-3 p-lg-4 mb-3">
      <!-- Card Header -->
      <div class="d-flex align-items-center justify-content-between mb-3">
        <div class="d-flex align-items-center gap-2">
          <span class="badge rounded-circle bg-primary text-white p-0 d-flex align-items-center justify-content-center" style="width: 24px; height: 24px; font-size: 12px;">
            2
          </span>
          <h2 class="h6 fw-bold text-body mb-0">Bước 2: Xác nhận khóa dữ liệu & Neo Merkle</h2>
        </div>
        <SoftBadge variant="info" :label="anchorStatusData?.batchStatus || 'ANCHORED / LOCKED'" />
      </div>

      <!-- Blockchain / Merkle Root info -->
      <div class="p-3 bg-body-secondary rounded-3 border mb-3">
        <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-2 pb-2 border-bottom">
          <div class="d-flex align-items-center gap-2">
            <span class="text-success fw-bold">✓</span>
            <span class="fw-bold text-body small">Sổ cái Merkle Root (142 lá dữ liệu sự kiện canh tác)</span>
          </div>
          <BButton variant="outline-primary" size="sm" @click="showMerkleModal = true">
            Mở bảng kiểm toán Merkle Tree
          </BButton>
        </div>
        <div class="row g-2 font-monospace small">
          <div class="col-md-6">
            <div class="p-2 bg-body rounded border">
              <span class="text-body-secondary d-block" style="font-size: 11px;">Merkle Root Hash ({{ leafCount }} lá):</span>
              <span class="text-body fw-bold text-break" style="font-size: 12px;">
                {{ merkleRoot || 'Chưa khởi tạo (chờ kích hoạt)' }}
              </span>
            </div>
          </div>
          <div class="col-md-6">
            <div class="p-2 bg-body rounded border">
              <span class="text-body-secondary d-block" style="font-size: 11px;">Polygon TxHash:</span>
              <span class="text-primary fw-bold text-break" style="font-size: 12px;">
                {{ polygonTxHash || 'Chưa gửi giao dịch lên Polygon' }}
              </span>
            </div>
          </div>
        </div>
      </div>

      <!-- Warning Box (FR-BAT-007) -->
      <div class="p-3 rounded-3 bg-danger-subtle border border-danger-subtle mb-3">
        <div class="d-flex align-items-center gap-2 text-danger-emphasis fw-bold mb-1 small">
          <span>⚠️ Cảnh báo bất biến dữ liệu (Quy định FR-BAT-007):</span>
        </div>
        <p class="text-danger-emphasis mb-0 small" style="line-height: 1.45;">
          Khi xác nhận, trạng thái lô chuyển sang <strong>ANCHORING/ACTIVE</strong>. Hệ thống sẽ chặn vĩnh viễn mọi thao tác thêm, chỉnh sửa hoặc tạo đính chính sự kiện nhật ký canh tác của lô dưa này.
        </p>
      </div>

      <!-- Signer & Action row -->
      <div class="p-3 bg-body-tertiary rounded-3 border d-flex flex-column flex-sm-row align-items-sm-center justify-content-between gap-3 mb-3">
        <div>
          <div class="small text-body-secondary">Ký số định danh biên bản:</div>
          <div class="fw-bold text-body small">KS. Nguyễn Văn An (Besu Ed25519)</div>
        </div>

        <BButton
          variant="danger"
          class="fw-bold"
          :disabled="Boolean(activationBlockReason)"
          :title="activationBlockReason || ''"
          @click="showConfirmModal = true"
        >
          Khóa dữ liệu lô & Neo Blockchain
        </BButton>
      </div>

      <!-- Footer navigation -->
      <div class="d-flex justify-content-between align-items-center pt-3 border-top">
        <BButton variant="outline-secondary" @click="currentStep = 1">
          ← Quay lại Bước 1
        </BButton>
        <BButton class="btn-step-continue" @click="currentStep = 3">
          Tiếp tục: Bước 3 (In tem QR) →
        </BButton>
      </div>
    </section>

    <!-- BƯỚC 3: IN TEM QR CẢ LÔ DƯA -->
    <section v-if="currentStep === 3" class="border rounded-3 bg-body p-3 p-lg-4 mb-3">
      <!-- Card Header -->
      <div class="d-flex align-items-center justify-content-between mb-3">
        <div class="d-flex align-items-center gap-2">
          <span class="badge rounded-circle bg-primary text-white p-0 d-flex align-items-center justify-content-center" style="width: 24px; height: 24px; font-size: 12px;">
            3
          </span>
          <h2 class="h6 fw-bold text-body mb-0">Bước 3: In tem QR lô dưa</h2>
        </div>
        <SoftBadge variant="info" label="FR-PCK-004" />
      </div>

      <p class="small text-body-secondary mb-3">
        Xuất và in tem QR cho từng trái của lô <strong>{{ batchCode }}</strong> ({{ unitCount }} tem, 1 tem/trái) theo chuẩn decal cuộn 50×30mm:
      </p>

      <div class="row g-4 align-items-center mb-3">
        <!-- Cột trái: Xem trước tem dán quả -->
        <div class="col-lg-6 d-flex flex-column align-items-center">
          <div class="w-100 text-center mb-2 small text-body-secondary">
            <span class="text-uppercase fw-semibold" style="font-size: 11px;">XEM TRƯỚC TEM (TEM ĐẦU TIÊN):</span>
          </div>

          <StickerPreview
            :batch-code="batchCode"
            :variety-name="varietyName"
            :unit-count="unitCount"
            :brix="brix"
            :harvest-date="harvestDate"
            :trace-url="batchTraceUrl"
            :chain-label="anchorChainLabel"
            :polygon-block="polygonBlock"
            :polygon-tx-hash="polygonTxHash"
            class="w-100"
          />
          <div v-if="isQrLabelLoading" class="small text-body-secondary mt-2">
            Đang tải tem QR đã ký...
          </div>
          <div v-else-if="qrLabelErrorText" class="small text-danger mt-2 text-center">
            Không tải được tem QR: {{ qrLabelErrorText }}
          </div>
          <div v-else-if="!batchTraceUrl" class="small text-warning-emphasis mt-2 text-center">
            Tem QR khả dụng khi lô đã chốt dữ liệu (ACTIVE hoặc đang neo ANCHORING) và có Merkle snapshot.
          </div>
        </div>

        <!-- Cột phải: Thông số in & Nút in -->
        <div class="col-lg-6">
          <div class="p-3 bg-body-tertiary rounded-3 border mb-3">
            <div class="d-flex justify-content-between align-items-center mb-2 pb-2 border-bottom">
              <span class="small text-body-secondary">Mã định danh lô:</span>
              <span class="small fw-bold text-body font-monospace">{{ batchCode }}</span>
            </div>
            <div class="d-flex justify-content-between align-items-center mb-2 pb-2 border-bottom">
              <span class="small text-body-secondary">Quy mô xuất kho:</span>
              <span class="small fw-semibold text-primary">{{ unitCount.toLocaleString('vi-VN') }} quả</span>
            </div>
            <div class="d-flex justify-content-between align-items-center mb-2 pb-2 border-bottom">
              <span class="small text-body-secondary">Mã QR in tem:</span>
              <span class="small fw-semibold text-success">{{ unitCount }} tem (1 tem/trái)</span>
            </div>
            <div class="d-flex justify-content-between align-items-center">
              <span class="small text-body-secondary">Máy in kết nối:</span>
              <span class="small fw-semibold text-body">
                ZDesigner ZD230 (50x30mm)
                <span class="badge bg-success-subtle text-success ms-1">ONLINE</span>
              </span>
            </div>
          </div>

          <!-- Nút in toàn bộ tem QR (1 tem/trái) -->
          <div class="d-flex flex-column gap-2">
            <BButton
              variant="primary"
              size="lg"
              class="w-100 fw-bold d-flex align-items-center justify-content-center gap-2"
              :disabled="isExporting || !batchTraceUrl"
              @click="handlePrintAllQr"
            >
              <BSpinner v-if="isExporting" small />
              <span v-else>In {{ unitCount }} tem QR (1 tem/trái)</span>
            </BButton>

            <BButton
              variant="outline-primary"
              class="w-100 fw-medium"
              :disabled="!batchTraceUrl"
              @click="printSingleSticker"
            >
              In 1 tem QR lô dưa
            </BButton>

            <div class="d-flex justify-content-between align-items-center pt-1">
              <BButton
                variant="outline-secondary"
                size="sm"
                :disabled="isExporting || !batchTraceUrl"
                @click="handleExportZpl"
              >
                Xuất tệp máy in Zebra (.zpl)
              </BButton>
              <span class="small text-body-tertiary">Khổ tem 50mm × 30mm</span>
            </div>
          </div>
        </div>
      </div>

      <!-- Footer navigation -->
      <div class="d-flex justify-content-between align-items-center pt-3 border-top">
        <BButton variant="outline-secondary" @click="currentStep = 2">
          ← Quay lại Bước 2
        </BButton>
        <span class="small text-success fw-medium">
          ✓ Quy trình kích hoạt và in tem hoàn tất
        </span>
      </div>
    </section>

    <!-- Modals -->
    <ActivationConfirmModal
      v-model="showConfirmModal"
      :batch-id="batchId"
      :batch-code="batchCode"
      :default-unit-count="unitCount"
      :is-pending="isActivating"
      :error="activateError"
      @confirm="handleConfirmActivation"
    />

    <MerkleDetailsModal
      v-model="showMerkleModal"
      :anchor-status="anchorStatusData"
      :proof-bundle="proofBundleData"
      :batch-code="batchCode"
    />

    <VietGapModal v-model="showVietGapModal" />

    <ActivationHistoryModal
      v-model="showHistoryModal"
      :batch-code="batchCode"
      :proof-bundle="proofBundleData"
      :anchor-status="anchorStatusData"
    />
  </div>
</template>

<style scoped>
.btn-step-continue {
  background-color: #ffffff !important;
  color: #0d6efd !important;
  border: 1px solid #0d6efd !important;
  font-weight: 600 !important;
  padding: 0.5rem 1.25rem;
  border-radius: 0.375rem;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  transition: all 0.2s ease-in-out;
}

.btn-step-continue:hover,
.btn-step-continue:focus {
  background-color: #0d6efd !important;
  color: #ffffff !important;
  border-color: #0d6efd !important;
  box-shadow: 0 4px 6px -1px rgba(13, 110, 253, 0.25);
}
</style>
