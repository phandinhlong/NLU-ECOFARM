import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createBootstrap } from 'bootstrap-vue-next'
import { nextTick } from 'vue'

const mutate = vi.fn()
vi.mock('@/composables/useAuth', () => ({
  useLoginMutation: () => ({ mutate, isPending: false, isError: { value: false }, reset: vi.fn() }),
}))

import LoginForm from '@/components/auth/LoginForm.vue'

const mountForm = () =>
  mount(LoginForm, {
    global: {
      plugins: [createBootstrap()],
      stubs: { BrandHeader: true, RouterLink: true },
    },
  })

describe('LoginForm', () => {
  beforeEach(() => mutate.mockClear())

  it('blocks submit and shows errors on empty fields', async () => {
    const wrapper = mountForm()
    await wrapper.find('form').trigger('submit')
    await nextTick()
    const text = wrapper.text()
    expect(text).toContain('Vui lòng nhập email')
    expect(text).toContain('Vui lòng nhập mật khẩu')
    expect(mutate).not.toHaveBeenCalled()
  })

  it('rejects a malformed email', async () => {
    const wrapper = mountForm()
    await wrapper.find('input[name="email"]').setValue('not-an-email')
    await wrapper.find('input[name="password"]').setValue('StrongP@ss1')
    await wrapper.find('form').trigger('submit')
    await nextTick()
    expect(wrapper.text()).toContain('Email không hợp lệ')
    expect(mutate).not.toHaveBeenCalled()
  })

  it('rejects a weak password', async () => {
    const wrapper = mountForm()
    await wrapper.find('input[name="email"]').setValue('user@ecofarm.local')
    await wrapper.find('input[name="password"]').setValue('weak')
    await wrapper.find('form').trigger('submit')
    await nextTick()
    expect(wrapper.text()).toContain('Mật khẩu phải có ít nhất 8 ký tự')
    expect(mutate).not.toHaveBeenCalled()
  })

  it('calls login mutation with valid credentials', async () => {
    const wrapper = mountForm()
    await wrapper.find('input[name="email"]').setValue('user@ecofarm.local')
    await wrapper.find('input[name="password"]').setValue('StrongP@ss1')
    await wrapper.find('form').trigger('submit')
    await nextTick()
    expect(mutate).toHaveBeenCalledTimes(1)
    expect(mutate.mock.calls[0][0]).toMatchObject({ email: 'user@ecofarm.local', password: 'StrongP@ss1' })
  })

  it('toggles password visibility', async () => {
    const wrapper = mountForm()
    const pw = wrapper.find('input[name="password"]')
    expect(pw.attributes('type')).toBe('password')
    await wrapper.find('button[aria-label="Hiện hoặc ẩn mật khẩu"]').trigger('click')
    expect(wrapper.find('input[name="password"]').attributes('type')).toBe('text')
  })
})
