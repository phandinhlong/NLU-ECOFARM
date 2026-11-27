import type { CursorPageResponse } from '@/api/types/batch'

export type ShipmentStatus = 'PENDING' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED'

export interface Shipment {
  id: number
  batchId: number
  batchCode: string
  greenhouseName: string
  destination: string
  vehiclePlate: string
  shippedAt: number | null
  receivedAt: number | null
  status: ShipmentStatus
  note: string | null
  createdAt: number
  updatedAt: number
  version: number
}

export interface ShipmentListParams {
  batchId?: number
  status?: ShipmentStatus
  lastIndex?: number
}

export interface ShipmentCreateInput {
  batchId: number
  destination: string
  vehiclePlate: string
  note?: string
}

export interface ShipmentUpdateInput {
  destination: string
  vehiclePlate: string
  note?: string
  version: number
}

type Tone = 'success' | 'warning' | 'danger' | 'info' | 'muted'

export const SHIPMENT_STATUS_META: Record<ShipmentStatus, { label: string; tone: Tone }> = {
  PENDING: { label: 'Chờ xuất kho', tone: 'warning' },
  SHIPPED: { label: 'Đã xuất kho', tone: 'info' },
  DELIVERED: { label: 'Đã nhận hàng', tone: 'success' },
  CANCELLED: { label: 'Đã huỷ', tone: 'danger' },
}

export const shipmentStatusMeta = (status: string): { label: string; tone: Tone } =>
  SHIPMENT_STATUS_META[status as ShipmentStatus] ?? { label: status || '—', tone: 'muted' }

export const formatShipmentTime = (timestamp: number | null): string => {
  if (!timestamp) return '—'
  return new Date(timestamp).toLocaleString('vi-VN')
}
