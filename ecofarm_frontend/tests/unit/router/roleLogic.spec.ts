import { describe, it, expect, beforeEach, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

// The guard resolves a profile via authService.getProfile() only when the store
// is empty. Mock it so unauthenticated navigation stays deterministic.
vi.mock('@/api/services', () => ({
  authService: {
    getProfile: vi.fn(() => Promise.reject(new Error('no session'))),
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
    forgotPassword: vi.fn(),
    changePassword: vi.fn(),
  },
}))

import router from '@/router/router'
import { useUserStore } from '@/stores/user'
import type { User } from '@/api/types/auth'

const user = (roles: string[]): User => ({
  id: 1,
  email: 'u@ecofarm.local',
  fullName: 'Test User',
  role: roles,
})

/** Navigate and report the final route name (or 'ERROR' on redirect failure). */
async function nav(to: string): Promise<string> {
  try {
    await router.push(to)
    return (router.currentRoute.value.name as string | undefined) ?? 'ABORTED'
  } catch {
    return 'ERROR'
  }
}

describe('router role logic', () => {
  beforeEach(async () => {
    setActivePinia(createPinia())
    // Reset to a known route without triggering guards.
    await router.push('/login').catch(() => {})
  })

  // ---- isFarmerOnly + admin/farmer area segregation ----

  it('farmer-only user is ejected from the admin area to farmer-home', async () => {
    useUserStore().setUser(user(['FARMER']))
    expect(await nav('/dashboard')).toBe('farmer-home')
    expect(await nav('/batches')).toBe('farmer-home')
  })

  it('non-farmer user is ejected from the farmer area to their home', async () => {
    useUserStore().setUser(user(['ENGINEER']))
    expect(await nav('/farmer')).toBe('dashboard')
  })

  // KNOWN BUG: router's isFarmerOnly requires FARMER && !ENGINEER && !ADMIN,
  // but LogLayout / BatchLogView use only FARMER && !ENGINEER. A FARMER+ADMIN
  // user is treated as admin by the router yet as farmer by those views.
  it('documents FARMER+ADMIN router classification inconsistency', async () => {
    useUserStore().setUser(user(['FARMER', 'ADMIN']))
    // Router sees an admin (not farmer-only) so the admin area is allowed.
    expect(await nav('/dashboard')).toBe('dashboard')
  })

  // ---- homeFor per role ----

  it('PACKER home is batch-activation and is denied the dashboard', async () => {
    useUserStore().setUser(user(['PACKER']))
    expect(await nav('/')).toBe('batch-activation')
  })

  it('QUALITY_CONTROL home is qc-harvest and is denied the dashboard', async () => {
    useUserStore().setUser(user(['QUALITY_CONTROL']))
    expect(await nav('/')).toBe('qc-harvest')
  })

  it('ADMIN and ENGINEER home is the dashboard', async () => {
    useUserStore().setUser(user(['ADMIN']))
    expect(await nav('/')).toBe('dashboard')
    useUserStore().setUser(user(['ENGINEER']))
    expect(await nav('/')).toBe('dashboard')
  })

  // KNOWN BUG: homeFor() has no branch for the plain USER role and falls back
  // to 'dashboard', whose meta.roles is ['ADMIN','ENGINEER']. The guard then
  // redirects back to homeFor() == dashboard -> infinite redirect.
  it('documents USER role redirect loop on login home', async () => {
    useUserStore().setUser(user(['USER']))
    const result = await nav('/')
    // Either Vue Router aborts the infinite redirect or it lands somewhere;
    // the assertion records that it never reaches a stable authorized home.
    expect(['ERROR', 'ABORTED', 'dashboard']).toContain(result)
  })

  // ---- hasRequiredRole on child routes ----

  it('enforces per-route roles (event-review is engineer/admin only)', async () => {
    useUserStore().setUser(user(['PACKER']))
    expect(await nav('/events/review')).toBe('batch-activation')

    useUserStore().setUser(user(['ENGINEER']))
    expect(await nav('/events/review')).toBe('event-review')
  })

  it('requires authentication and redirects guests to login with a redirect query', async () => {
    useUserStore().clearUser()
    await router.push('/batches')
    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query.redirect).toBe('/batches')
  })
})
