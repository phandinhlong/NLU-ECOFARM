import { test, expect } from '@playwright/test';

// List of key routes to verify layout
const routes = [
  '/',
  '/dashboard',
  '/batch-activation',
  '/batches',
  '/greenhouses',
  '/varieties',
  '/certificates',
  '/trace',
];

for (const path of routes) {
  test.describe(`${path} layout`, () => {
    test('no horizontal overflow', async ({ page }, testInfo) => {
      await page.goto(path);
      // Wait for network idle to allow async loading
      await page.waitForLoadState('networkidle');
      // Capture screenshot for manual review
      await page.screenshot({
        path: `artifacts/screenshots/${testInfo.project.name}-${path.replace(/\//g, '_')}.png`,
        fullPage: true,
      });
      // Assert no horizontal overflow
      const hasOverflow = await page.evaluate(() =>
        document.documentElement.scrollWidth > document.documentElement.clientWidth
      );
      expect(hasOverflow).toBeFalsy();
    });
  });
}
