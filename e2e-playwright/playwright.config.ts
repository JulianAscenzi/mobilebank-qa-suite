import { defineConfig, devices } from '@playwright/test';

const baseURL = process.env.BASE_URL || 'http://localhost:8080';

export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [
    ['list'],
    ['html', { outputFolder: '../evidence/playwright/html-report', open: 'never' }],
    ['junit', { outputFile: '../evidence/playwright/junit-results.xml' }]
  ],
  use: {
    baseURL,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: 'off'
  },
  projects: [
    {
      name: 'Pixel 7',
      use: { ...devices['Pixel 7'] }
    },
    {
      name: 'iPhone 14',
      use: {
        ...devices['iPhone 14'],
        browserName: process.env.PW_IPHONE_BROWSER === 'webkit' ? 'webkit' : 'chromium'
      }
    }
  ]
});
