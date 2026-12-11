export type TaskStatus = 'ASSIGNED' | 'COMPLETED' | 'CANCELLED'

export type TaskType =
  | 'SOWING'
  | 'POLLINATION'
  | 'IRRIGATE'
  | 'FERTILIZE_IRRIGATE'
  | 'PRUNE_SHOOTS'
  | 'POLLINATION_ISOLATION'
  | 'BRIX_MEASUREMENT'
  | 'NOTE'

export interface BatchTask {
  id: number
  batchId: number
  workerId: number | null
  workerName: string | null
  taskType: string
  description: string | null
  assignedById: number | null
  assignedAt: number | null
  dueDate: number | null
  completedAt: number | null
  status: TaskStatus
  eventId: number | null
  completionEventId: number | null
}

export interface CreateTaskInput {
  workerId: number
  taskType: TaskType
  dueDate?: number | null
  description?: string
}

export interface CompleteTaskInput {
  occurredAt: string
  data: Record<string, unknown>
  notes?: string
}

export const TASK_TYPE_LABELS: Record<string, string> = {
  SOWING: 'Xuống giống',
  POLLINATION: 'Thụ phấn',
  IRRIGATE: 'Tưới nước',
  FERTILIZE_IRRIGATE: 'Bón phân',
  PRUNE_SHOOTS: 'Tỉa chồi',
  POLLINATION_ISOLATION: 'Cách li',
  BRIX_MEASUREMENT: 'Đo Brix',
  NOTE: 'Ghi chú',
}

export const TASK_STATUS_LABELS: Record<TaskStatus, string> = {
  ASSIGNED: 'Đang thực hiện',
  COMPLETED: 'Hoàn thành',
  CANCELLED: 'Đã hủy',
}

export const TASK_STATUS_TONES: Record<TaskStatus, 'success' | 'warning' | 'danger' | 'info' | 'muted'> = {
  ASSIGNED: 'warning',
  COMPLETED: 'success',
  CANCELLED: 'muted',
}

export const TASK_FIELDS: Record<
  string,
  { key: string; label: string; type: 'number' | 'text' | 'datetime-local' | 'select'; options?: string[] }[]
> = {
  SOWING: [
    { key: 'varietyId', label: 'Mã giống', type: 'number' },
    { key: 'sowDate', label: 'Ngày xuống giống', type: 'datetime-local' },
    { key: 'seedLot', label: 'Lô hạt giống', type: 'text' },
    { key: 'quantity', label: 'Số lượng hạt / cây', type: 'number' },
  ],
  POLLINATION: [
    { key: 'pollinationDate', label: 'Ngày thụ phấn', type: 'datetime-local' },
    { key: 'method', label: 'Phương pháp', type: 'select', options: ['manual', 'bee'] },
    { key: 'flowerCount', label: 'Số hoa', type: 'number' },
  ],
  IRRIGATE: [
    { key: 'waterLiters', label: 'Lượng nước (lít)', type: 'number' },
    { key: 'appliedAt', label: 'Thời điểm', type: 'datetime-local' },
  ],
  FERTILIZE_IRRIGATE: [
    { key: 'fertilizerName', label: 'Loại phân', type: 'text' },
    { key: 'amountKg', label: 'Khối lượng (kg)', type: 'number' },
    { key: 'unit', label: 'Đơn vị', type: 'select', options: ['kg', 'l'] },
    { key: 'appliedAt', label: 'Thời điểm', type: 'datetime-local' },
  ],
  PRUNE_SHOOTS: [
    { key: 'shootsRemoved', label: 'Số chồi đã tỉa', type: 'number' },
    { key: 'note', label: 'Ghi chú', type: 'text' },
  ],
  POLLINATION_ISOLATION: [
    { key: 'stoppedAt', label: 'Thời điểm ngừng', type: 'datetime-local' },
    { key: 'isolationDays', label: 'Số ngày cách li', type: 'number' },
    { key: 'reason', label: 'Lý do', type: 'text' },
  ],
  BRIX_MEASUREMENT: [
    { key: 'brix', label: 'Độ Brix (°Bx)', type: 'number' },
    { key: 'sampleCount', label: 'Số mẫu đo', type: 'number' },
    { key: 'measuredAt', label: 'Thời điểm đo', type: 'datetime-local' },
  ],
  NOTE: [{ key: 'text', label: 'Nội dung ghi chú', type: 'text' }],
}
