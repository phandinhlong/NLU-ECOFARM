<script setup lang="ts">
import { computed, ref } from 'vue'
import type { AnchorStatus, ProofBundle } from '@/api/types/batch'
import { anchorStatusLabel } from '@/api/types/batch'
import { EVENT_TYPE_LABELS } from '@/api/types/event'

const props = defineProps<{
  modelValue: boolean
  anchorStatus?: AnchorStatus | null
  proofBundle?: ProofBundle | null
  batchCode?: string
}>()

/**
 * Lá Merkle không mang `eventType`; loại sự kiện chỉ có trong mảng `events`.
 * Ghép theo `seq` để cột "Loại sự kiện" có dữ liệu thật thay vì ô trống.
 */
const eventTypeBySeq = computed(() => {
  const map = new Map<number, string>()
  for (const ev of props.proofBundle?.events ?? []) {
    const type = ev.payload?.eventType || ev.eventType
    map.set(ev.seq, EVENT_TYPE_LABELS[type as keyof typeof EVENT_TYPE_LABELS] ?? type)
  }
  return map
})

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const copied = ref(false)

const copyToClipboard = (text?: string) => {
  if (!text) return
  navigator.clipboard.writeText(text).then(() => {
    copied.value = true
    setTimeout(() => {
      copied.value = false
    }, 2000)
  })
}
</script>

<template>
  <BModal
    :model-value="modelValue"
    size="lg"
    title="Chi tiết Neo Merkle & Sổ cái Blockchain"
    ok-only
    ok-title="Đóng"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ef-stack">
      <div class="ef-ledger">
        <div class="ef-ledger__head">
          <span class="ef-ledger__title">Merkle Root</span>
          <BButton
            v-if="anchorStatus?.snapshot?.merkleRoot || proofBundle?.merkleRoot"
            variant="outline-secondary"
            size="sm"
            @click="copyToClipboard(anchorStatus?.snapshot?.merkleRoot || proofBundle?.merkleRoot)"
          >
            {{ copied ? 'Đã sao chép!' : 'Sao chép Hash' }}
          </BButton>
        </div>
        <div class="ef-hash">
          {{
            anchorStatus?.snapshot?.merkleRoot ||
            proofBundle?.merkleRoot ||
            'Chưa khởi tạo Merkle Root'
          }}
        </div>
        <div class="ef-ledger__meta">
          <span>
            Số lá dữ liệu:
            <strong>{{ anchorStatus?.snapshot?.leafCount ?? proofBundle?.leaves?.length ?? 0 }} lá</strong>
          </span>
          <span>Thuật toán: <strong>{{ proofBundle?.hashAlgorithm || 'Keccak-256 (Web3j)' }}</strong></span>
          <span>Canonical: <strong>{{ proofBundle?.canonicalization || 'RFC-8785 JSON' }}</strong></span>
        </div>
      </div>

      <div class="ef-grid-2">
        <div class="ef-ledger">
          <div class="ef-ledger__head">
            <span class="ef-ledger__title">Polygon Amoy — chuỗi công khai</span>
            <SoftBadge
              :label="
                anchorStatusLabel(anchorStatus?.publicChain?.status || proofBundle?.anchor?.status)
              "
              :variant="
                anchorStatus?.publicChain?.status === 'CONFIRMED' ||
                anchorStatus?.publicChain?.status === 'SUCCESS'
                  ? 'success'
                  : 'warning'
              "
            />
          </div>
          <div class="ef-kv">
            <span>TxHash</span>
            <span class="ef-mono">
              {{
                anchorStatus?.publicChain?.txHash ||
                proofBundle?.anchor?.txHash ||
                'Chưa gửi giao dịch'
              }}
            </span>
          </div>
          <div class="ef-kv">
            <span>Khối xác thực</span>
            <span>
              {{
                anchorStatus?.publicChain?.blockNumber || proofBundle?.anchor?.blockNumber
                  ? '#' + (anchorStatus?.publicChain?.blockNumber || proofBundle?.anchor?.blockNumber)
                  : '—'
              }}
            </span>
          </div>
          <div class="ef-kv">
            <span>Xác nhận</span>
            <span>{{ anchorStatus?.publicChain?.confirmations ?? 0 }} khối</span>
          </div>
        </div>

        <div class="ef-ledger">
          <div class="ef-ledger__head">
            <span class="ef-ledger__title">Hyperledger Besu — sổ cái nội bộ (QBFT)</span>
            <SoftBadge
              :label="anchorStatusLabel(anchorStatus?.privateChain?.finalized ? 'FINALIZED' : 'PENDING')"
              :variant="anchorStatus?.privateChain?.finalized ? 'success' : 'muted'"
            />
          </div>
          <div class="ef-kv">
            <span>TxHash</span>
            <span class="ef-mono">
              {{ anchorStatus?.privateChain?.txHash || 'Chưa gửi giao dịch' }}
            </span>
          </div>
          <div class="ef-kv">
            <span>Sổ cái nội bộ</span>
            <span>4 Validator Nodes</span>
          </div>
        </div>
      </div>

      <div v-if="proofBundle?.leaves?.length" class="ef-panel">
        <div class="ef-panel__head">
          <h3 class="ef-panel__title">
            Danh sách lá dữ liệu sự kiện canh tác ({{ proofBundle.leaves.length }} lá)
          </h3>
          <span class="ef-help">Keccak-256</span>
        </div>
        <div class="ef-table-wrap ef-table-wrap--scroll">
          <table class="table">
            <thead>
              <tr>
                <th style="width: 60px">Seq</th>
                <th>Loại sự kiện</th>
                <th>Mã băm lá (Leaf Hash)</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="leaf in proofBundle.leaves" :key="leaf.seq">
                <td class="ef-cell-num">#{{ leaf.seq }}</td>
                <td class="ef-cell-strong">{{ eventTypeBySeq.get(leaf.seq) ?? '—' }}</td>
                <td class="ef-mono">{{ leaf.leaf }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="ef-callout">
        <div class="ef-callout__title">Quy tắc bảo chứng bất biến (FR-BAT-007)</div>
        Bản chụp MerkleSnapshot đã lưu khóa toàn bộ sự kiện nhật ký canh tác của lô
        <strong>{{ batchCode || 'DL-NM01-141126' }}</strong>. Bất kỳ sự thay đổi nào đối với dữ
        liệu lịch sử sẽ làm sai lệch Merkle Root khi người tiêu dùng quét mã QR xác thực.
      </div>
    </div>
  </BModal>
</template>
