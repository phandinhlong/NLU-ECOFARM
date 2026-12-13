import { expect, test, type Page } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'
import { BACKEND, ADMIN, loginViaApi, watchPage, clickNav } from './helpers'

const VIEWPORTS = [
  { name: 'mobile', width: 375, height: 667 },
  { name: 'tablet', width: 768, height: 1024 },
  { name: 'desktop', width: 1440, height: 900 },
] as const

const SCREENSHOT_ROOT = '/tmp/opencode/audit/shots'
const REPORT_PATH = '/tmp/opencode/audit/REPORT_EVAL.md'

interface ScreenResult {
  screen: string
  breakpoint: string
  pass: boolean
  drift: string[]
  screenshot: string
  consoleErrors: string[]
  serverErrors: string[]
}

const allResults: ScreenResult[] = []

function savePath(screenKey: string, viewportName: string) {
  const dir = path.join(SCREENSHOT_ROOT, screenKey)
  fs.mkdirSync(dir, { recursive: true })
  return path.join(dir, `${viewportName}.png`)
}

function appendReport() {
  let md = '# EcoFarm UI Baseline Evaluation Report\n\n'
  md += `**Generated**: ${new Date().toISOString()}\n`
  md += `**Branch**: feat/blockchain-private\n`
  md += `**Base URL**: http://localhost:5175\n`
  md += `**Backend**: ${BACKEND}\n`
  md += `**Credentials**: ${ADMIN.email}\n\n`

  md += '## Summary\n\n'
  const total = allResults.length
  const passed = allResults.filter(r => r.pass).length
  const failed = total - passed
  md += `- **Total Checks**: ${total} (${VIEWPORTS.length} breakpoints × ${total / VIEWPORTS.length} screens)\n`
  md += `- **Passed**: ${passed}\n`
  md += `- **Failed**: ${failed}\n\n`

  md += '## Detailed Results\n\n'

  const screens = [...new Set(allResults.map(r => r.screen))]
  for (const screen of screens) {
    md += `### ${screen}\n\n`
    md += '| Breakpoint | Pass | Drift Details | Screenshot |\n'
    md += '|---|---|---||\n'
    for (const vp of VIEWPORTS) {
      const r = allResults.find(x => x.screen === screen && x.breakpoint === vp.name)
      if (r) {
        const status = r.pass ? '✅' : '❌'
        const drift = r.drift.length > 0 ? r.drift.join('; ') : '—'
        md += `| ${vp.name} | ${status} | ${drift} | [${vp.name}](${path.relative(path.dirname(REPORT_PATH), r.screenshot)}) |\n`
      }
    }
    md += '\n'
  }

  md += '## Console Errors Summary\n\n'
  const allConsoleErrors = allResults.flatMap(r => r.consoleErrors).filter(Boolean)
  if (allConsoleErrors.length > 0) {
    md += '```\n' + allConsoleErrors.join('\n') + '\n```\n\n'
  } else {
    md += 'No console errors detected.\n\n'
  }

  md += '## Server Errors Summary\n\n'
  const allServerErrors = allResults.flatMap(r => r.serverErrors).filter(Boolean)
  if (allServerErrors.length > 0) {
    md += '```\n' + allServerErrors.join('\n') + '\n```\n\n'
  } else {
    md += 'No server errors (5xx) detected.\n\n'
  }

  fs.writeFileSync(REPORT_PATH, md)
  console.log(`Report written to ${REPORT_PATH}`)
}

async function checkFocusVisible(page: Page): Promise<string[]> {
  const issues: string[] = []
  const interactiveElements = await page.locator('button, a, input, select, textarea, [tabindex]:not([tabindex="-1"])').all()
  for (const el of interactiveElements) {
    try {
      await el.focus()
      const style = await el.evaluate(e => getComputedStyle(e))
      if (!style.outline || style.outline === 'none' || style.outlineWidth === '0px') {
        const tagName = await el.evaluate(e => e.tagName.toLowerCase())
        const text = await el.evaluate(e => (e.textContent || '').slice(0, 50))
        issues.push(`${tagName}: "${text}" missing focus-visible outline`)
      }
    } catch {
      // Ignore elements that can't be focused
    }
  }
  return issues
}

async function checkAriaRoles(page: Page): Promise<string[]> {
  const issues: string[] = []
  // Check for main landmarks
  const main = await page.locator('main[role="main"], main').count()
  if (main === 0) issues.push('Missing main landmark')
  
  // Check sidebar navigation
  const nav = await page.locator('nav[aria-label="Điều hướng chính"], .ef-sidebar').count()
  if (nav === 0) issues.push('Sidebar missing aria-label')
  
  // Check header
  const header = await page.locator('header[role="banner"], .ef-topbar').count()
  if (header === 0) issues.push('Header missing role=banner')
  
  // Check modals
  const modals = await page.locator('[role="dialog"][aria-modal="true"]').count()
  // Only check if modal is open
  
  return issues
}

async function checkTouchTargets(page: Page): Promise<string[]> {
  const issues: string[] = []
  const buttons = await page.locator('button, .btn, a[role="button"]').all()
  for (const btn of buttons) {
    try {
      const box = await btn.boundingBox()
      if (box && (box.width < 44 || box.height < 44)) {
        const text = await btn.evaluate(e => (e.textContent || '').slice(0, 30))
        issues.push(`Touch target too small: "${text}" (${Math.round(box.width)}×${Math.round(box.height)}px)`)
      }
    } catch {
      // Ignore
    }
  }
  return issues
}

async function checkMagicTokens(page: Page): Promise<string[]> {
  const issues: string[] = []
  // Check for hardcoded colors in inline styles
  const elementsWithStyle = await page.locator('[style*="color"], [style*="background"]').all()
  for (const el of elementsWithStyle) {
    try {
      const style = await el.getAttribute('style')
      if (style && (
        style.includes('#666') || style.includes('#999') || style.includes('#ccc') ||
        style.includes('#fff') || style.includes('#000') ||
        style.match(/#[0-9a-fA-F]{6}/)
      )) {
        // Allow CSS variables
        if (!style.includes('var(')) {
          const tagName = await el.evaluate(e => e.tagName.toLowerCase())
          issues.push(`Potential magic color in ${tagName} style: ${style.slice(0, 100)}`)
        }
      }
    } catch {}
  }
  return issues
}

test.describe('EcoFarm Baseline Visual Evaluation (All 8 Screens × 3 Breakpoints)', () => {
  test.beforeEach(async ({ context }) => {
    await loginViaApi(context, ADMIN)
  })

  test.afterAll(() => {
    appendReport()
  })

  test('capture baseline screenshots for all target screens', async ({ page, context }, testInfo) => {
    test.setTimeout(300_000)

    // Get a real batch ID for batch-detail screen
    const listRes = await context.request.get(`${BACKEND}/api/v1/batches`)
    const listJson = (await listRes.json()) as { data?: { content?: Array<{ id: number }> } }
    const realBatchId = listJson.data?.content?.[0]?.id

    // Define all 8 target screens from FEATURE_SPEC.md
    const screens: Array<{ key: string; url: string; heading: RegExp; skipIfNoBatch?: boolean }> = [
      { key: 'dashboard', url: '/dashboard', heading: /Tổng quan/ },
      { key: 'batch-list', url: '/batches', heading: /Quản lý lô dưa/ },
      { key: 'batch-detail', url: `/batches/${realBatchId}`, heading: /Thông tin lô/, skipIfNoBatch: !realBatchId },
      { key: 'events-review', url: '/events/review', heading: /Duyệt nhật ký/ },
      { key: 'admin-users', url: '/admin/users', heading: /Quản trị người dùng/, skipIfNoBatch: false },
      { key: 'admin-farms', url: '/admin/farms', heading: /Quản trị trang trại/, skipIfNoBatch: false },
      { key: 'admin-certificates', url: '/admin/certificates', heading: /Quản trị chứng nhận/, skipIfNoBatch: false },
      { key: 'settings', url: '/settings', heading: /Cài đặt/, skipIfNoBatch: false },
    ]

    for (const vp of VIEWPORTS) {
      await page.setViewportSize({ width: vp.width, height: vp.height })

      for (const screen of screens) {
        if (screen.skipIfNoBatch) {
          console.log(`Skipping ${screen.key} - no batch available`)
          continue
        }

        const watch = watchPage(page)
        const drift: string[] = []
        let pass = true
        const screenshotPath = savePath(screen.key, vp.name)

        try {
          await page.goto(screen.url, { waitUntil: 'networkidle', timeout: 30000 })
          
          // Wait for heading or handle missing route
          try {
            await expect(page.getByRole('heading', { name: screen.heading }).first()).toBeVisible({ timeout: 15000 })
          } catch {
            // Check if we got redirected to login or 404
            const url = page.url()
            if (url.includes('/login')) {
              drift.push('Redirected to login (auth issue)')
              pass = false
            } else if (await page.getByText('Not Found').isVisible().catch(() => false)) {
              drift.push('Route not found (404) - screen not implemented yet')
              pass = false
            } else {
              drift.push('Heading not found')
              pass = false
            }
          }

          // Check for horizontal overflow
          const overflow = await page.evaluate(() => ({
            scrollWidth: document.documentElement.scrollWidth,
            innerWidth: window.innerWidth,
          }))
          if (overflow.scrollWidth > overflow.innerWidth + 1) {
            drift.push(`Horizontal overflow: ${overflow.scrollWidth} > ${overflow.innerWidth}`)
            pass = false
          }

          // Check focus-visible on interactive elements
          const focusIssues = await checkFocusVisible(page)
          drift.push(...focusIssues)
          if (focusIssues.length > 0) pass = false

          // Check ARIA roles
          const ariaIssues = await checkAriaRoles(page)
          drift.push(...ariaIssues)
          if (ariaIssues.length > 0) pass = false

          // Check touch targets on mobile/tablet
          if (vp.name !== 'desktop') {
            const touchIssues = await checkTouchTargets(page)
            drift.push(...touchIssues)
            if (touchIssues.length > 0) pass = false
          }

          // Check for magic colors/numbers
          const magicIssues = await checkMagicTokens(page)
          drift.push(...magicIssues)
          if (magicIssues.length > 0) pass = false

          // Capture screenshot
          await page.screenshot({ path: screenshotPath, fullPage: false })

        } catch (err) {
          drift.push(`Error: ${err instanceof Error ? err.message : String(err)}`)
          pass = false
        }

        // Record result
        allResults.push({
          screen: screen.key,
          breakpoint: vp.name,
          pass,
          drift,
          screenshot: screenshotPath,
          consoleErrors: watch.consoleErrors,
          serverErrors: watch.serverErrors,
        })

        // Log summary
        console.log(`[${vp.name}] ${screen.key}: ${pass ? 'PASS' : 'FAIL'} ${drift.length ? '- ' + drift.join('; ') : ''}`)
      }
    }

    // Attach client errors to test report
    const allClientErrors = allResults.flatMap(r => r.serverErrors).filter(Boolean)
    if (allClientErrors.length > 0) {
      await testInfo.attach('4xx-responses', {
        body: allClientErrors.join('\n'),
        contentType: 'text/plain',
      })
    }
  })
})