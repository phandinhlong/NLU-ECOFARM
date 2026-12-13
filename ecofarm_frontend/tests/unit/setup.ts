import { afterEach, vi } from 'vitest'
import { enableAutoUnmount } from '@vue/test-utils'

// Vue Test Utils v2 auto-unmounts mounted wrappers between tests.
enableAutoUnmount(afterEach)

// jsdom lacks these browser APIs that some components/composables rely on.
if (!window.matchMedia) {
  Object.defineProperty(window, 'matchMedia', {
    writable: true,
    value: (query: string) => ({
      matches: false,
      media: query,
      onchange: null,
      addListener: vi.fn(),
      removeListener: vi.fn(),
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      dispatchEvent: vi.fn(),
    }),
  })
}

if (!globalThis.crypto.randomUUID) {
  Object.defineProperty(globalThis.crypto, 'randomUUID', {
    value: () => '00000000-0000-4000-8000-000000000000',
  })
}
