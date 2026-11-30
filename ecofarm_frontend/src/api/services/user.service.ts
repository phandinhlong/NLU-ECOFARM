import axios from '@/api/clients/axios'
import { API_V1 } from '@/api/constants'
import type { ApiResponse } from '@/api/types/common'
import type {
  AdminPage,
  AdminUser,
  AdminUserQuery,
  AuditLogEntry,
  AuditLogFilterOptions,
  AuditLogQuery,
  CreateUserInput,
} from '@/api/types/admin'

/**
 * Quản trị người dùng (chỉ ADMIN — backend chặn bằng @RequireRoles).
 * <p>
 * `findUsers` cũ giữ nguyên cho ô chọn công nhân; các hàm `admin*` phục vụ trang
 * quản trị có phân trang theo trang và lọc cả tài khoản đã khoá.
 */
export const userService = {
  findUsers: (params: { role?: string; keyword?: string; lastIndex?: number }) =>
    axios
      .get<ApiResponse<import('@/api/types/batch').CursorPageResponse<import('@/api/types/batch').WorkerSummary>>>(
        `${API_V1}/users`,
        { params },
      )
      .then((r) => r.data.data),

  adminList: (params: AdminUserQuery) =>
    axios
      .get<ApiResponse<AdminPage<AdminUser>>>(`${API_V1}/users/page`, { params })
      .then((r) => r.data.data),

  adminGet: (id: number) =>
    axios.get<ApiResponse<AdminUser>>(`${API_V1}/users/${id}`).then((r) => r.data.data),

  adminCreate: (input: CreateUserInput) =>
    axios.post<ApiResponse<AdminUser>>(`${API_V1}/users`, input).then((r) => r.data.data),

  adminUpdateProfile: (id: number, fullName: string) =>
    axios
      .patch<ApiResponse<AdminUser>>(`${API_V1}/users/${id}`, { fullName })
      .then((r) => r.data.data),

  adminUpdateRoles: (id: number, roles: string[]) =>
    axios
      .put<ApiResponse<AdminUser>>(`${API_V1}/users/${id}/roles`, { roles })
      .then((r) => r.data.data),

  adminUpdateStatus: (id: number, active: boolean) =>
    axios
      .patch<ApiResponse<AdminUser>>(`${API_V1}/users/${id}/status`, { active })
      .then((r) => r.data.data),

  /** Quản trị viên đặt mật khẩu mới trực tiếp (không qua email). */
  adminResetPassword: (id: number, newPassword: string) =>
    axios
      .put<ApiResponse<boolean>>(`${API_V1}/users/${id}/password`, { newPassword })
      .then((r) => r.data.data),

  adminResendActivation: (id: number) =>
    axios
      .post<ApiResponse<boolean>>(`${API_V1}/users/${id}/resend-activation`)
      .then((r) => r.data.data),
}
