import process from 'node:process'
import { defineConfig, devices } from '@playwright/test'

/**
 * E2E test (docs/CodingStandards.md §7). Chạy: pnpm test:e2e
 * Lần đầu cần cài trình duyệt: pnpm exec playwright install chromium
 */
export default defineConfig({
  testDir: './e2e',
  // Test gắn @fullstack cần backend thật; chỉ chạy khi đặt E2E_FULLSTACK=1
  grepInvert: process.env.E2E_FULLSTACK ? undefined : /@fullstack/,
  timeout: 30 * 1000,
  expect: { timeout: 5000 },
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 2 : 0,
  workers: process.env.CI ? 1 : undefined,
  reporter: process.env.CI ? 'github' : 'html',
  use: {
    baseURL: process.env.CI ? 'http://localhost:4173' : 'http://localhost:5173',
    trace: 'on-first-retry',
    headless: true,
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'] } },
    { name: 'mobile-chrome', use: { ...devices['Pixel 7'] } },
  ],
  webServer: {
    command: process.env.CI ? 'pnpm preview' : 'pnpm dev',
    port: process.env.CI ? 4173 : 5173,
    reuseExistingServer: !process.env.CI,
  },
})
