import { defineConfig, devices } from "@playwright/test";

/**
 * End-to-end tests against the PRODUCTION build (vite preview on :4173), with every API call stubbed.
 * No backend, database or AI provider is needed, so the suite is fast and deterministic.
 */
export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  forbidOnly: !!process.env.CI, // a stray test.only must never silently skip the rest of the suite in CI
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [["list"], ["html", { open: "never" }]] : [["list"]],
  use: {
    baseURL: "http://localhost:4173",
    trace: "on-first-retry", // a step-by-step replay of any test that failed once
    screenshot: "only-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: {
    command: "npm run build && npm run preview -- --port 4173 --strictPort",
    url: "http://localhost:4173",
    reuseExistingServer: !process.env.CI,
    timeout: 120_000,
  },
});