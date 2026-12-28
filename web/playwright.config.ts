import { defineConfig } from '@playwright/test'
export default defineConfig({
  testDir: './e2e',
  outputDir: '../.local/browser-results',
  workers: 1,
  timeout: 60000,
  use: {
    baseURL: 'http://127.0.0.1:18086',
    viewport: { width: 1440, height: 960 },
    locale: 'zh-CN',
    launchOptions: { executablePath: process.env.ZX_BROWSER },
    screenshot: 'only-on-failure',
  },
})
