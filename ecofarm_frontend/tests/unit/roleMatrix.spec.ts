import { describe, it, expect, vi } from 'vitest'

// Backend role requirements captured from @RequireRoles annotations. Each entry
// references the Java source line it was taken from, so this matrix can be kept
// in sync when the backend changes.
const BACKEND = {
  'batch-activation': new Set(['PACKER', 'ENGINEER', 'ADMIN']), // PackagingResource.java:44
  batches: new Set(['ADMIN', 'ENGINEER', 'FARMER', 'PACKER', 'QUALITY_CONTROL']), // BatchResource.java:46
  'qc-harvest': new Set(['ENGINEER', 'QUALITY_CONTROL']), // BatchResource.java:108
  'event-review': new Set(['ENGINEER']), // EventReviewResource.java:35,44 (approve/reject)
} as const

vi.mock('@/api/services', () => ({
  authService: {
    getProfile: vi.fn(() => Promise.reject(new Error('no session'))),
    login: vi.fn(), register: vi.fn(), logout: vi.fn(),
    forgotPassword: vi.fn(), changePassword: vi.fn(),
  },
}))

import router from '@/router/router'

const feRoles = (name: string): Set<string> => {
  const route = router.getRoutes().find((r) => r.name === name)
  return new Set((route?.meta.roles as string[] | undefined) ?? [])
}

const onlyIn = (a: Set<string>, b: Set<string>) => [...a].filter((x) => !b.has(x)).sort()

describe('FE/BE role matrix (characterization of current mismatches)', () => {
  it('batch activation: frontend allows USER, backend QR export denies it', () => {
    const fe = feRoles('batch-activation')
    // KNOWN MISMATCH: FE lets USER open /batch-activation; backend exportQrLabels
    // requires PACKER/ENGINEER/ADMIN -> USER gets 403 on first export.
    expect(onlyIn(fe, BACKEND['batch-activation'])).toEqual(['USER'])
  })

  it('batch list: frontend allows USER but backend denies it', () => {
    const fe = feRoles('batches')
    // KNOWN MISMATCH: USER sees the batch list in FE but the backend batch list
    // endpoint excludes USER.
    expect(onlyIn(fe, BACKEND.batches)).toEqual(['USER'])
  })

  it('QC harvest: frontend allows ADMIN but backend QC write denies it', () => {
    const fe = feRoles('qc-harvest')
    // KNOWN MISMATCH: FE grants ADMIN access to QC harvest; the backend QC
    // record/review endpoint (BatchResource:108) is ENGINEER/QUALITY_CONTROL only.
    expect(onlyIn(fe, BACKEND['qc-harvest'])).toEqual(['ADMIN'])
  })

  it('event review: frontend allows ADMIN but backend approve/reject denies it', () => {
    const fe = feRoles('event-review')
    // KNOWN MISMATCH: Duyệt nhật ký page is shown to ADMIN, but backend approve
    // and reject endpoints (EventReviewResource:35,44) are ENGINEER only.
    expect(onlyIn(fe, BACKEND['event-review'])).toEqual(['ADMIN'])
  })
})
