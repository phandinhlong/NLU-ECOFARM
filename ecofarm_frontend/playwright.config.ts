import { defineConfig, devices } from '@playwright/test';

/**
 * Playwright configuration for EcoFarm frontend.
 * Uses Vite dev server on the default port 5173.
 */
const fullscreen = process.env.PW_FULLSCREEN === '1';
const viewport = fullscreen ? { width: 1920, height: 990 } : { width: 1440, height: 900 };

export default defineConfig({
  testDir: './tests/e2e',
  timeout: 90_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [
    ['list'],
    ['html', { outputFolder: 'playwright-report', open: 'never' }],
  ],
  use: {
    baseURL: process.env.PW_BASE_URL || 'http://localhost:5173',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: process.env.PW_VIDEO === '1' ? { mode: 'on', size: viewport } : 'off',
    locale: 'vi-VN',
    viewport,
    launchOptions: {
      slowMo: Number(process.env.PW_SLOWMO ?? 0),
      args: fullscreen ? ['--window-position=0,0'] : [],
    },
  },
  projects: [
    // Desktop
    { name: 'desktop', use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } } },
    // Tablet
    { name: 'tablet', use: { ...devices['Desktop Chrome'], viewport: { width: 768, height: 1024 } } },
    // Mobile (iPhone 12 emulation)
    { name: 'mobile', use: { ...devices['iPhone 12'], viewport: { width: 390, height: 844 } } },
  ],
});