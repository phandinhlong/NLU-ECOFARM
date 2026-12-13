import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createBootstrap } from 'bootstrap-vue-next'
import { nextTick } from 'vue'

const mutate = vi.fn()
vi.mock('@/composables/useAuth', () => ({
  useRegisterMutation: () => ({ mutate, isPending: false, isError: { value: false }, reset: vi.fn() }),
}))

import RegisterForm from '@/components/auth/RegisterForm.vue'

const mountForm = () =>
  mount(RegisterForm, {
    global: { plugins: [createBootstrap()], stubs: { BrandHeader: true, RouterLink: true } },
  })

const fill = async (wrapper: ReturnType<typeof mountForm>, values: Record<string, string>) => {
  for (const [name, value] of Object.entries(values)) {
    await wrapper.find(`input[name="${name}"]`).setValue(value)
  }
}

describe('RegisterForm', () => {
  beforeEach(() => mutate.mockClear())

  it('shows all required errors on empty submit', async () => {
    const wrapper = mountForm()
    await wrapper.find('form').trigger('submit')
    await nextTick()
    const text = wrapper.text()
    expect(text).toContain('Vui lòng nhập họ và tên')
    expect(text).toContain('Vui lòng nhập email')
    expect(text).toContain('Vui lòng nhập mật khẩu')
    expect(text).toContain('Vui lòng xác nhận mật khẩu')
    expect(mutate).not.toHaveBeenCalled()
  })

  it('rejects mismatched confirmation password', async () => {
    const wrapper = mountForm()
    await fill(wrapper, {
      fullName: 'Nguyen Van A',
      email: 'a@ecofarm.local',
      password: 'StrongP@ss1',
      confirmPassword: 'DifferentP@ss1',
    })
    await wrapper.find('form').trigger('submit')
    await nextTick()
    expect(wrapper.text()).toContain('Mật khẩu xác nhận không khớp')
    expect(mutate).not.toHaveBeenCalled()
  })

  it('submits a valid registration', async () => {
    const wrapper = mountForm()
    await fill(wrapper, {
      fullName: 'Nguyen Van A',
      email: 'a@ecofarm.local',
      password: 'StrongP@ss1',
      confirmPassword: 'StrongP@ss1',
    })
    await wrapper.find('form').trigger('submit')
    await nextTick()
    expect(mutate).toHaveBeenCalledTimes(1)
    expect(mutate.mock.calls[0][0]).toMatchObject({
      fullName: 'Nguyen Van A',
      email: 'a@ecofarm.local',
      password: 'StrongP@ss1',
    })
  })
})
