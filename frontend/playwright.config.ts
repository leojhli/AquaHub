import { defineConfig } from '@playwright/test'

/** Runs against the demo, which must already be up: docker compose up --build --wait */
export default defineConfig({
  testDir: 'e2e',
  // The tests share one demo club, so they take turns.
  workers: 1,
  timeout: 20_000,
  use: {
    baseURL: process.env.AQUAHUB_URL ?? 'http://localhost:8080',
    channel: 'chrome',
    locale: 'en-CA',
    screenshot: 'only-on-failure',
  },
  reporter: 'list',
})
