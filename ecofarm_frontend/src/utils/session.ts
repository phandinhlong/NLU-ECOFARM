/**
 * Dấu hiệu "đã từng đăng nhập" lưu ở localStorage.
 *
 * Cookie access/refresh token là HttpOnly nên JS không đọc được để biết người
 * dùng đã đăng nhập hay chưa. Khi chưa có dấu hiệu này, router sẽ bỏ qua việc
 * gọi `/auths/profile` ở các trang guest-only (ví dụ `/login`) — tránh việc
 * backend trả 401/400 và trình duyệt in lỗi đỏ ở console cho khách chưa đăng nhập.
 *
 * Đây chỉ là gợi ý phía UI, không phải thông tin xác thực.
 */
const SESSION_HINT_KEY = 'ecofarm.hasSession'

export const hasSessionHint = (): boolean => {
  try {
    return localStorage.getItem(SESSION_HINT_KEY) === '1'
  } catch {
    return false
  }
}

export const markSession = (): void => {
  try {
    localStorage.setItem(SESSION_HINT_KEY, '1')
  } catch {
    // localStorage có thể bị chặn (chế độ riêng tư) — bỏ qua, chỉ mất tối ưu
  }
}

export const clearSessionHint = (): void => {
  try {
    localStorage.removeItem(SESSION_HINT_KEY)
  } catch {
    // ignore
  }
}
