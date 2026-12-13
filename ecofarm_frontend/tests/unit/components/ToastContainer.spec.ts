import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import ToastContainer from '@/components/common/ToastContainer.vue'
import type { Toast } from '@/composables/useToast'

/**
 * Toast tự ẩn: trước đây ToastContainer chỉ chạy thanh progress rồi đứng im,
 * nên thông báo "Đã duyệt sự kiện." nằm lại trên màn hình mãi.
 */
const toast = (overrides: Partial<Toast> = {}): Toast => ({
  id: 'toast-1',
  type: 'success',
  message: 'Đã duyệt sự kiện.',
  duration: 4000,
  createdAt: Date.now(),
  ...overrides,
})

const mountContainer = (toasts: Toast[]) =>
  mount(ToastContainer, {
    props: { toasts },
    global: { stubs: { teleport: true } },
  })

describe('ToastContainer', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('phát remove sau khi hết duration', async () => {
    const wrapper = mountContainer([toast()])

    vi.advanceTimersByTime(3999)
    expect(wrapper.emitted('remove')).toBeUndefined()

    vi.advanceTimersByTime(1)
    expect(wrapper.emitted('remove')).toEqual([['toast-1']])
  })

  it('không hẹn giờ khi duration = 0 (thông báo phải đóng tay)', () => {
    const wrapper = mountContainer([toast({ duration: 0 })])

    vi.advanceTimersByTime(60_000)
    expect(wrapper.emitted('remove')).toBeUndefined()
  })

  it('dọn timer khi toast bị đóng trước hạn', async () => {
    const wrapper = mountContainer([toast()])

    await wrapper.setProps({ toasts: [] })
    vi.advanceTimersByTime(5000)

    expect(wrapper.emitted('remove')).toBeUndefined()
  })

  it('mỗi toast có timer riêng', () => {
    const wrapper = mountContainer([
      toast({ id: 'a', duration: 1000 }),
      toast({ id: 'b', duration: 3000 }),
    ])

    vi.advanceTimersByTime(1000)
    expect(wrapper.emitted('remove')).toEqual([['a']])

    vi.advanceTimersByTime(2000)
    expect(wrapper.emitted('remove')).toEqual([['a'], ['b']])
  })
})
