import { defineConfig, devices } from '@playwright/test'

/**
 * Chạy E2E vào bản đã deploy (không tự start dev server).
 *
 *   E2E_BASE_URL=https://ecofarm.aguphy.id.vn \
 *   E2E_ORIGIN=127.0.0.1 \
 *   E2E_TRACE_CODE=<ma-qr> \
 *   npx playwright test --config=playwright.remote.config.ts
 *
 * E2E_ORIGIN dùng để ép browser resolve domain về IP thật khi DNS subdomain
 * chưa được thêm (Chromium host-resolver-rules). Khi DNS đã trỏ đúng thì
 * không cần biến này.
 */
const BASE_URL = process.env.E2E_BASE_URL ?? 'https://ecofarm.aguphy.id.vn'
const ORIGIN = process.env.E2E_ORIGIN ?? '127.0.0.1'
const hostname = new URL(BASE_URL).hostname

export default defineConfig({
  testDir: './tests/remote',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list']],
  timeout: 90_000,
  expect: { timeout: 20_000 },
  projects: [
    {
      name: 'chromium-remote',
      use: {
        ...devices['Desktop Chrome'],
        baseURL: BASE_URL,
        ignoreHTTPSErrors: true,
        launchOptions: {
          args: [`--host-resolver-rules=MAP ${hostname} ${ORIGIN}`],
        },
      },
    },
  ],
})
