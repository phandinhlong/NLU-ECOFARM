import type { ApiResponse } from './common'

// ============================================================================
// REAL (master)
// ============================================================================

export interface ActivateBatchRequest {
  unitCount: number
  version?: number
  /** true: neo thêm Polygon public; false/undefined: chỉ neo Besu private. */
  publishPublic?: boolean
}

export interface PackageResponse {
  id: number
  batchId: number
  packageCode: string
  unitCount: number
  packedBy: number | null
  packedAt: number
}

export interface ActivateResponse {
  batchId: number
  status: string
  package?: PackageResponse
  snapshotId: number
  merkleRoot: string
  leafCount: number
  statusUrl: string
}

export interface ExtraQrRequest {
  extraCount: number
  reason: string
}

export interface ExtraQrResponse {
  batchId: number
  packageId: number
  previousUnitCount: number
  addedCount: number
  totalUnitCount: number
  fromSerial: number
  toSerial: number
  reason: string
  codes: string[]
}

export interface SnapshotInfo {
  id: number
  merkleRoot: string
  leafCount: number
}

export interface PrivateChainStatus {
  finalized: boolean
  txHash: string | null
}

export interface PublicChainStatus {
  id: number | null
  snapshotId: number | null
  chainId: number | null
  contractAddress: string | null
  txHash: string | null
  blockNumber: number | null
  status: string | null
  confirmations: number | null
  requiredConfirmations: number | null
}

export interface AnchorStatus {
  batchId: number
  batchStatus: 'DRAFT' | 'QC_PASSED' | 'ANCHORING' | 'ACTIVE' | 'ANCHOR_FAILED' | string
  snapshot?: SnapshotInfo
  privateChain?: PrivateChainStatus
  publicChain?: PublicChainStatus
  attempts?: number
  lastError?: string
  nextAttemptAt?: number
}

/**
 * Hình dạng này khớp đúng DTO backend (`ProofLeaf`, `ProofEvent`).
 * Trước đây frontend khai báo `leafHash/dataHash/timestamp` và
 * `actionName/performedBy/timestamp` — những trường backend không hề trả,
 * nên các cột trong modal Merkle và lịch sử kích hoạt luôn trống.
 */
export interface ProofLeaf {
  seq: number
  eventHash: string
  leaf: string
  proof: string[] | null
}

export interface ProofEventPayload {
  seq: number
  eventType: string
  status?: string | null
  recordedAt?: number
  eventHash?: string
  actorRef?: string | null
}

export interface ProofEvent {
  seq: number
  eventType: string
  payload?: ProofEventPayload | null
}

export interface AnchorEntity {
  id: number
  chainId: number
  contractAddress: string
  txHash: string
  blockNumber: number
  status: string
  createdAt: number
}

export interface ProofBundle {
  batchCode: string
  batchIdHash: string
  hashAlgorithm: string
  canonicalization: string
  salt: string
  merkleRoot: string
  leaves: ProofLeaf[]
  events: ProofEvent[]
  anchor?: AnchorEntity
  generatedAt: number
}

export interface ExportQrParams {
  format?: 'pdf' | 'zpl' | 'csv'
  reprint?: boolean
  fromSerial?: number
  toSerial?: number
  batchQrOnly?: boolean
}

export interface QrLabelPreview {
  batchId: number
  batchCode: string
  packageId: number
  serial: number
  code: string
  traceUrl: string
  signed: boolean
  signedAt?: number | null
}

export interface ExportedBatchParams {
  batchCode?: string
  lastIndex?: number
}

/** Lô đã kích hoạt/xuất tem, kèm tình trạng tem QR và neo blockchain. */
export interface ExportedBatch {
  batchId: number
  batchCode: string
  status: string
  greenhouseName: string
  varietyName: string
  harvestDate: string | null
  activatedAt: number | null
  packageId: number | null
  packageCode: string | null
  unitCount: number | null
  qrTotal: number
  qrPrinted: number
  qrGenerated: number
  reprintTotal: number
  anchorStatus: string | null
  privateTxHash: string | null
  publicTxHash: string | null
}

/** Một lần sinh/in/in lại tem QR, lấy từ audit log của backend. */
export interface QrExportHistory {
  id: number
  action: string
  actorId: number | null
  actorName: string | null
  packageId: number | null
  detail: string | null
  ipAddr: string | null
  createdAt: number
}

export interface BatchInfo {
  batchCode?: string
  status?: string
  varietyName?: string
  greenhouseCode?: string
  greenhouseName?: string
  sowDate?: string
  harvestDate?: string
  activatedAt?: number
  active?: boolean
  recalled?: boolean
  publishPublic?: boolean
}

export interface VarietyInfo {
  code?: string
  name?: string
}

export interface GreenhouseInfo {
  code?: string
  name?: string
  location?: string
}

export interface CertificateInfo {
  certType?: string
  certNo?: string
  validFrom?: string
  validTo?: string
}

export interface QcMetricInfo {
  brix?: number
  avgWeightKg?: number
  passed?: boolean
  inspectedAt?: number
}

export interface TimelineEvent {
  seq?: number
  eventType?: string
  status?: string
  recordedAt?: number
  eventHash?: string
  actorRef?: string
}

export interface BlockchainStatus {
  anchored: boolean
  chainName?: string
  merkleRoot?: string
  txHash?: string
  anchoredAt?: number
  explorerUrl?: string
}

export interface ScanInfo {
  scanCount: number
  lastScannedAt: number
  suspicious: boolean
  warningMessage?: string
}

export interface PublicTrace {
  code: string
  batch?: BatchInfo
  variety?: VarietyInfo
  greenhouse?: GreenhouseInfo
  certificates?: CertificateInfo[]
  metrics?: QcMetricInfo
  timeline?: TimelineEvent[]
  blockchain?: BlockchainStatus
  scanInfo?: ScanInfo
  recall?: {
    reason?: string
    createdAt?: number
  }
}

export interface VerifyResult {
  result: string
  computedRoot?: string
  onChainRoot?: string
  txHash?: string
  blockNumber?: number
  anchoredAt?: number
  explorerUrl?: string
  recalled: boolean
  checkedAt: number
  message: string
}

export type BatchStatus =
  | 'DRAFT'
  | 'SOWN'
  | 'POLLINATED'
  | 'ISOLATING'
  | 'GROWING'
  | 'HARVESTED'
  | 'QC_PASSED'
  | 'REJECTED'
  | 'ANCHORING'
  | 'ANCHOR_FAILED'
  | 'ACTIVE'
  | 'SHIPPED'
  | 'RECALLED'

export interface WorkerSummary {
  id: number
  fullName: string
  email: string
  roles: string[]
}

export interface Batch {
  id: number
  batchCode: string
  status: BatchStatus
  locked: boolean
  greenhouseId: number
  greenhouseCode: string
  greenhouseName: string
  varietyId: number
  varietyName: string
  sowDate: string | null
  harvestDate: string | null
  pollinationDate: string | null
  expectedHarvestDate: string | null
  createdBy: number
  activatedAt: string | null
  workerCount: number
  version: number
  createdAt: string | null
  updatedAt: string | null
}

export interface BatchDetail extends Batch {
  daysPollinationToHarvest: number | null
  eventCount: number
  assignedUsers: WorkerSummary[]
}

export interface BatchCreateInput {
  greenhouseId: number
  varietyId: number
  sowDate: string
}

export interface BatchUpdateInput {
  sowDate: string
  version?: number
}

export interface BatchListParams {
  lastIndex?: number
  status?: BatchStatus
  greenhouseId?: number
  batchCode?: string
  mine?: boolean
}

export interface CursorPageResponse<T> {
  content: T[]
  lastIndex: number | null
  hasMore: boolean
}

export interface Problem {
  code?: number
  message?: string
  isSuccess?: boolean
  errors?: string[]
  details?: Record<string, string>
}

type Tone = 'success' | 'warning' | 'danger' | 'info' | 'muted'

export const STATUS_META: Record<BatchStatus, { label: string; tone: Tone; locked: boolean }> = {
  DRAFT: { label: 'Nháp', tone: 'muted', locked: false },
  SOWN: { label: 'Đã gieo hạt', tone: 'info', locked: false },
  POLLINATED: { label: 'Đã thụ phấn', tone: 'info', locked: false },
  ISOLATING: { label: 'Đang cách ly', tone: 'warning', locked: false },
  GROWING: { label: 'Đang canh tác', tone: 'info', locked: false },
  HARVESTED: { label: 'Đã thu hoạch', tone: 'info', locked: false },
  QC_PASSED: { label: 'Đạt kiểm định', tone: 'success', locked: false },
  REJECTED: { label: 'Không đạt', tone: 'danger', locked: false },
  ANCHORING: { label: 'Đang neo blockchain', tone: 'warning', locked: true },
  ANCHOR_FAILED: { label: 'Neo lỗi', tone: 'danger', locked: true },
  ACTIVE: { label: 'Đã kích hoạt', tone: 'success', locked: true },
  SHIPPED: { label: 'Đã xuất kho', tone: 'success', locked: true },
  RECALLED: { label: 'Đã thu hồi', tone: 'danger', locked: true },
}

/**
 * Nhãn tiếng Việt cho trạng thái neo chuỗi.
 *
 * Backend (`AnchorStatus`, `AnchorStatusEnum`) trả enum tiếng Anh thô —
 * PENDING / SUBMITTED / CONFIRMED / FAILED — và trước đây các modal hiển thị
 * nguyên văn chuỗi đó giữa giao diện tiếng Việt. `FINALIZED` không đến từ
 * backend: nó là nhãn frontend tự đặt cho `privateChain.finalized`.
 */
const ANCHOR_STATUS_LABELS: Record<string, string> = {
  PENDING: 'Chờ xác nhận',
  SUBMITTED: 'Đã gửi giao dịch',
  CONFIRMED: 'Đã xác nhận',
  FINALIZED: 'Đã hoàn tất',
  ANCHORED: 'Đã neo',
  SUCCESS: 'Thành công',
  FAILED: 'Neo lỗi',
  ANCHOR_FAILED: 'Neo lỗi',
  PENDING_OR_NOT_FOUND: 'Chưa tìm thấy trên chuỗi',
}

/**
 * Dịch một trạng thái neo sang tiếng Việt. Giá trị lạ được giữ nguyên thay vì
 * che đi, để lỗi tích hợp còn nhìn thấy được.
 */
export const anchorStatusLabel = (status?: string | null, fallback = 'Chưa neo'): string => {
  if (!status) return fallback
  return ANCHOR_STATUS_LABELS[status.trim().toUpperCase()] ?? status
}

export const ALLOWED_NEXT: Record<BatchStatus, BatchStatus[]> = {
  DRAFT: ['SOWN'],
  SOWN: ['POLLINATED'],
  POLLINATED: ['ISOLATING'],
  ISOLATING: ['QC_PASSED', 'HARVESTED', 'REJECTED'],
  GROWING: ['SOWN', 'POLLINATED', 'ISOLATING', 'QC_PASSED', 'HARVESTED'],
  QC_PASSED: ['HARVESTED', 'ANCHORING'],
  HARVESTED: ['ANCHORING'],
  REJECTED: [],
  ANCHORING: ['ACTIVE', 'ANCHOR_FAILED'],
  ANCHOR_FAILED: ['ANCHORING'],
  ACTIVE: ['SHIPPED', 'RECALLED'],
  SHIPPED: ['RECALLED'],
  RECALLED: [],
}

export const isLocked = (status: BatchStatus): boolean => STATUS_META[status].locked

export const formatDate = (iso: string | null): string => {
  if (!iso) return '—'
  const [year, month, day] = iso.slice(0, 10).split('-')
  if (!year || !month || !day) return '—'
  return `${day}/${month}/${year}`
}

const ddMMyy = (iso: string): string => {
  const [year, month, day] = iso.slice(0, 10).split('-')
  return `${day}${month}${year?.slice(2) ?? ''}`
}

export const previewBatchCode = (
  greenhouseCode: string,
  sowDate: string,
  existingCodes: string[],
): string => {
  const base = `DL-${greenhouseCode.replace(/-/g, '')}-${ddMMyy(sowDate)}`
  const used = existingCodes.filter((code) => code === base || code.startsWith(`${base}-`)).length
  return used === 0 ? base : `${base}-${used + 1}`
}