/**
 * Kiểu dữ liệu cho khu vực quản trị: quản lý người dùng và nhật ký hệ thống.
 */

/** Phân trang theo trang (khớp PageResponse của backend). */
export interface AdminPage<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface AdminUser {
  id: number
  fullName: string | null
  email: string
  roles: string[]
  active: boolean
  /** Mili-giây epoch. */
  createdAt: number | null
}

export interface AdminUserQuery {
  role?: string
  keyword?: string
  /** undefined = tất cả, true = đang hoạt động, false = đã khoá */
  active?: boolean
  page?: number
  size?: number
}

export interface CreateUserInput {
  fullName: string
  email: string
  roles: string[]
}

/** Nhãn tiếng Việt cho 6 vai trò của hệ thống. */
export const ROLE_LABELS: Record<string, string> = {
  ADMIN: 'Quản trị viên',
  ENGINEER: 'Kỹ sư nông nghiệp',
  QUALITY_CONTROL: 'Kiểm định chất lượng',
  PACKER: 'Đóng gói',
  FARMER: 'Nông dân',
  USER: 'Người dùng',
}

/** Vai trò có thể gán từ màn hình quản trị (bỏ USER mặc định cho gọn mắt). */
export const ASSIGNABLE_ROLES = ['ADMIN', 'ENGINEER', 'QUALITY_CONTROL', 'PACKER', 'FARMER'] as const

export type AssignableRole = (typeof ASSIGNABLE_ROLES)[number]

/** Thứ tự hiển thị vai trò: quản trị trước, người dùng cuối sau. */
export const ROLE_PRIORITY = [
  'ADMIN',
  'ENGINEER',
  'QUALITY_CONTROL',
  'PACKER',
  'FARMER',
  'USER',
] as const

export const sortRoles = (roles: string[]): string[] =>
  [...roles].sort((a, b) => {
    const ia = ROLE_PRIORITY.indexOf(a as (typeof ROLE_PRIORITY)[number])
    const ib = ROLE_PRIORITY.indexOf(b as (typeof ROLE_PRIORITY)[number])
    return (ia === -1 ? 99 : ia) - (ib === -1 ? 99 : ib)
  })

// ---------------------------------------------------------------- audit log

export interface AuditLogEntry {
  id: number
  actorId: number | null
  actorName: string | null
  actorEmail: string | null
  action: string
  entity: string
  entityId: number
  detail: string | null
  ipAddr: string | null
  createdAt: number | null
}

export interface AuditLogQuery {
  actorId?: number
  action?: string
  entity?: string
  /** Mili-giây epoch. */
  from?: number
  to?: number
  keyword?: string
  page?: number
  size?: number
}

export interface AuditLogFilterOptions {
  actions: string[]
  entities: string[]
}

/**
 * Câu tiếng Việt cho từng hành động đã ghi trong bảng `audit_logs`.
 * Hành động lạ (do phiên bản mới thêm) sẽ được hiển thị dạng mã thô — không
 * bao giờ tự bịa ra nghĩa.
 */
export const ACTION_LABELS: Record<string, string> = {
  BATCH_CREATE: 'Tạo lô dưa',
  BATCH_UPDATE: 'Cập nhật thông tin lô',
  BATCH_DELETE: 'Xoá lô dưa',
  BATCH_ADD_WORKERS: 'Phân công công nhân vào lô',
  BATCH_REMOVE_WORKERS: 'Bỏ phân công công nhân',
  BATCH_HARVEST: 'Ghi nhận thu hoạch',
  BATCH_ACTIVATE: 'Chốt dữ liệu lô để neo chuỗi',
  BATCH_ACTIVATED: 'Phát hành tem QR cho lô',
  QC_RECORD: 'Ghi kết quả kiểm định',
  QC_REVIEW: 'Duyệt kết quả kiểm định',
  QR_GENERATED: 'In tem QR',
  QR_REPRINT: 'In lại tem QR',
  ANCHOR_CONFIRMED: 'Neo dữ liệu lên blockchain thành công',
  OUTBOX_PROCESS_SUCCESS: 'Hệ thống ghi chuỗi thành công',
  OUTBOX_PROCESS_ERROR: 'Hệ thống ghi chuỗi thất bại',
  SHIPMENT_CREATED: 'Lập phiếu xuất kho',
  SHIPMENT_UPDATED: 'Cập nhật phiếu xuất kho',
  SHIPMENT_CANCELLED: 'Huỷ phiếu xuất kho',
  SHIPMENT_DISPATCHED: 'Xuất kho',
  SHIPMENT_DELIVERED: 'Xác nhận hàng đã đến nơi',
  USER_CREATE: 'Tạo tài khoản',
  USER_UPDATE: 'Sửa hồ sơ người dùng',
  USER_ROLES: 'Đổi vai trò người dùng',
  USER_LOCK: 'Khoá tài khoản',
  USER_UNLOCK: 'Mở khoá tài khoản',
  USER_PASSWORD_RESET: 'Đặt lại mật khẩu',
  USER_RESEND_ACTIVATION: 'Gửi lại email kích hoạt',
}

export const ENTITY_LABELS: Record<string, string> = {
  batches: 'Lô dưa',
  packages: 'Tem QR',
  shipments: 'Phiếu xuất kho',
  users: 'Người dùng',
  anchors: 'Dữ liệu blockchain',
  outboxEvents: 'Hàng đợi ghi chuỗi',
}

/** Nhóm hành động để tô màu: thêm/sửa/xoá/an ninh tài khoản. */
export type AuditTone = 'create' | 'update' | 'delete' | 'security' | 'chain'

export const actionTone = (action: string): AuditTone => {
  if (action.includes('DELETE') || action.includes('CANCEL') || action.includes('LOCK')) return 'delete'
  if (action.includes('CREATE') || action.includes('GENERATED') || action.includes('HARVEST')) return 'create'
  if (action.includes('PASSWORD') || action.includes('ROLES') || action.includes('ACTIVATION'))
    return 'security'
  if (action.includes('ANCHOR') || action.includes('OUTBOX')) return 'chain'
  return 'update'
}

export const actionLabel = (action: string): string => ACTION_LABELS[action] ?? action

export const entityLabel = (entity: string): string => ENTITY_LABELS[entity] ?? entity
