import axios from '@/api/clients/axios'
import { API_V1 } from '@/api/constants'
import type { ApiResponse } from '@/api/types/common'
import type {
  AdminPage,
  AuditLogEntry,
  AuditLogFilterOptions,
  AuditLogQuery,
} from '@/api/types/admin'

/** Nhật ký hệ thống (chỉ ADMIN). */
export const auditService = {
  list: (params: AuditLogQuery) =>
    axios
      .get<ApiResponse<AdminPage<AuditLogEntry>>>(`${API_V1}/audit-logs`, { params })
      .then((r) => r.data.data),

  get: (id: number) =>
    axios.get<ApiResponse<AuditLogEntry>>(`${API_V1}/audit-logs/${id}`).then((r) => r.data.data),

  filterOptions: () =>
    axios
      .get<ApiResponse<AuditLogFilterOptions>>(`${API_V1}/audit-logs/filter-options`)
      .then((r) => r.data.data),
}
