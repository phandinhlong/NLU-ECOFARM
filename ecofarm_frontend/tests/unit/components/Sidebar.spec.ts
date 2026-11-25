import { describe, it, expect, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import type { User } from '@/api/types/auth'

import Sidebar from '@/components/Layout/Sidebar.vue'
import { useUserStore } from '@/stores/user'

const user = (roles: string[]): User => ({
  id: 1, email: 'u@ecofarm.local', fullName: 'U', role: roles,
})

// The component reads the current route to highlight the active item, so a
// router instance has to be installed even though navigation is not exercised.
const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    'dashboard',
    'batches',
    'greenhouses',
    'varieties',
    'certificates',
    'batch-activation',
    'event-review',
    'qc-harvest',
    'customer-trace',
  ].map((name) => ({ name, path: `/${name}`, component: { template: '<div />' } })),
})

const mountSidebar = () =>
  mount(Sidebar, {
    global: {
      plugins: [router],
      stubs: { FontAwesomeIcon: true },
    },
  })

const links = (wrapper: ReturnType<typeof mountSidebar>) =>
  wrapper.findAll('a.nav-link').map((a) => a.text())

describe('Sidebar role-driven navigation', () => {
  beforeEach(() => setActivePinia(createPinia()))

  it('ADMIN sees every section', () => {
    useUserStore().setUser(user(['ADMIN']))
    const wrapper = mountSidebar()
    const items = links(wrapper)
    expect(items).toContain('Tổng quan')
    expect(items).toContain('Quản lý lô dưa')
    expect(items).toContain('Nhà màng')
    expect(items).toContain('Kích hoạt lô & In tem')
    expect(items).toContain('Duyệt nhật ký')
    expect(items).toContain('Kiểm định & Thu hoạch')
    expect(items).toHaveLength(8)
    expect(wrapper.text()).toContain('Quản lý vụ mùa')
    expect(wrapper.text()).toContain('Danh mục')
    expect(wrapper.text()).toContain('Chất lượng & Truy xuất')
  })

  it('PACKER sees only batch activation', () => {
    useUserStore().setUser(user(['PACKER']))
    expect(links(mountSidebar())).toEqual(['Kích hoạt lô & In tem'])
  })

  it('QUALITY_CONTROL sees only QC harvest', () => {
    useUserStore().setUser(user(['QUALITY_CONTROL']))
    expect(links(mountSidebar())).toEqual(['Kiểm định & Thu hoạch'])
  })

  it('FARMER sees batches and the catalog but no dashboard or quality items', () => {
    useUserStore().setUser(user(['FARMER']))
    expect(links(mountSidebar())).toEqual([
      'Quản lý lô dưa',
      'Nhà màng',
      'Giống dưa',
      'Chứng nhận VietGAP',
    ])
  })

  it('ENGINEER sees dashboard, batches, catalog and quality items', () => {
    useUserStore().setUser(user(['ENGINEER']))
    const items = links(mountSidebar())
    expect(items).toContain('Tổng quan')
    expect(items).toContain('Duyệt nhật ký')
    expect(items).toContain('Kiểm định & Thu hoạch')
    expect(items).toHaveLength(8)
  })

  it('no user renders no nav links', () => {
    expect(links(mountSidebar())).toEqual([])
  })
})
