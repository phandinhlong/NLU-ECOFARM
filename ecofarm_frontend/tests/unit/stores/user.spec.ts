import { describe, it, expect, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useUserStore } from '@/stores/user'
import type { User } from '@/api/types/auth'

const user = (roles: string[]): User => ({
  id: 1,
  email: 'u@ecofarm.local',
  fullName: 'Test User',
  role: roles,
})

describe('user store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('starts with no user', () => {
    expect(useUserStore().user).toBeNull()
  })

  it('setUser stores the profile and replaces a previous one', () => {
    const store = useUserStore()
    store.setUser(user(['FARMER']))
    expect(store.user?.role).toEqual(['FARMER'])

    store.setUser(user(['ADMIN', 'ENGINEER']))
    expect(store.user?.role).toEqual(['ADMIN', 'ENGINEER'])
  })

  it('setUser accepts null', () => {
    const store = useUserStore()
    store.setUser(user(['PACKER']))
    store.setUser(null)
    expect(store.user).toBeNull()
  })

  it('clearUser removes the profile', () => {
    const store = useUserStore()
    store.setUser(user(['QUALITY_CONTROL']))
    store.clearUser()
    expect(store.user).toBeNull()
  })
})
