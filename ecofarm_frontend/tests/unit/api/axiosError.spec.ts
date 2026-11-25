import { describe, it, expect, vi } from 'vitest'

// The axios module imports the router, which imports the (real) auth service.
// Stub the router's side effects so navigation during 401 handling is harmless.
vi.mock('@/router/router', () => ({
  default: {
    currentRoute: { value: { fullPath: '/batches' } },
    push: vi.fn(),
  },
}))

import { createClient } from '@/api/clients/axios'

// Pull the response interceptor handlers off a fresh instance.
function responseHandlers() {
  const client = createClient()
  const handler = (client.interceptors.response as unknown as {
    handlers: Array<{ fulfilled?: Function; rejected?: Function }>
  }).handlers[0]!
  return { fulfilled: handler.fulfilled!, rejected: handler.rejected! }
}

const asFn = (f: Function) => f as (arg: unknown) => unknown

describe('axios response interceptor', () => {
  it('rejects with the backend message when isSuccess is false', async () => {
    const { fulfilled } = responseHandlers()
    const run = asFn(fulfilled)
    const rejection = await run({
      data: { isSuccess: false, message: 'Lô không ở trạng thái ACTIVE' },
    }).then(() => null, (e: Error) => e)
    expect(rejection?.message).toBe('Lô không ở trạng thái ACTIVE')
  })

  it('extracts validation details[field] into a readable message', async () => {
    const { fulfilled } = responseHandlers()
    const rejection = await asFn(fulfilled)({
      data: { isSuccess: false, details: { email: 'Email không hợp lệ', password: 'Quá ngắn' } },
    }).then(() => null, (e: Error) => e)
    expect(rejection?.message).toContain('email: Email không hợp lệ')
    expect(rejection?.message).toContain('password: Quá ngắn')
  })

  it('joins business errors[] after the summary message', async () => {
    const { fulfilled } = responseHandlers()
    const rejection = await asFn(fulfilled)({
      data: { isSuccess: false, message: 'Không thể kích hoạt', errors: ['Thiếu QC', 'Chưa có harvest'] },
    }).then(() => null, (e: Error) => e)
    expect(rejection?.message).toBe('Không thể kích hoạt: Thiếu QC; Chưa có harvest')
  })

  it('uses the error.message fallback when the body carries no readable field', async () => {
    const { rejected } = responseHandlers()
    const rejection = await asFn(rejected)({
      config: { url: '/api/v1/batches' },
      response: { status: 500, data: { unexpected: true } },
      message: 'Network Error',
    }).then(() => null, (e: Error) => e)
    expect(rejection?.message).toBe('Network Error')
  })

  it('does not treat a successful response as an error', async () => {
    const { fulfilled } = responseHandlers()
    const response = { data: { isSuccess: true, data: 42 } }
    expect(asFn(fulfilled)(response)).toBe(response)
  })
})
