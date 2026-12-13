import { describe, it, expect } from 'vitest'
import { authErrorMessage } from '@/utils/authError'

describe('authErrorMessage', () => {
  it('thay thế lỗi JDBC/500 bằng thông báo bảo trì, không lộ chi tiết kỹ thuật', () => {
    const result = authErrorMessage(
      new Error(
        'Unable to acquire JDBC Connection [jakarta.resource.ResourceException: IJ000453: Unable to get managed connection for java:jboss/datasources/EcofarmDS] [n/a]',
      ),
      'login',
    )
    expect(result).toContain('Hệ thống đang bảo trì')
    expect(result).not.toMatch(/jdbc|jboss|EcofarmDS|IJ000453/i)
  })

  it('phân biệt lỗi mất mạng', () => {
    const result = authErrorMessage(new Error('Network Error'), 'register')
    expect(result).toContain('Không kết nối được máy chủ')
  })

  it('đăng nhập sai luôn trả thông báo chung, không lộ thông tin tài khoản', () => {
    const result = authErrorMessage(new Error('Tài khoản không tồn tại'), 'login')
    expect(result).toBe('Email hoặc mật khẩu chưa đúng. Vui lòng kiểm tra lại.')
  })

  it('email trùng trả hướng dẫn cụ thể', () => {
    const result = authErrorMessage(new Error('Email already exists'), 'register')
    expect(result).toContain('đã được đăng ký')
  })

  it('giữ lại thông báo validate ngắn gọn của backend cho đăng ký', () => {
    expect(authErrorMessage(new Error('Số điện thoại không hợp lệ'), 'register')).toBe(
      'Số điện thoại không hợp lệ',
    )
  })

  it('fallback khi không có message', () => {
    expect(authErrorMessage(null, 'login')).toBe(
      'Email hoặc mật khẩu chưa đúng. Vui lòng kiểm tra lại.',
    )
  })
})
