import { defineConfig } from "@playwright/test";
export default defineConfig({
  testDir: "./tests",
  timeout: 120000,
  expect: { timeout: 30000 },
  workers: 1,
  reporter: "list",
  use: {
    baseURL: process.env["E2E_BASE_URL"] || "http://localhost:4200",
    channel: "chrome",
    headless: true,
    viewport: { width: 1440, height: 1000 },
  },
  webServer: process.env["E2E_BASE_URL"]
    ? undefined
    : {
        command: "npm start",
        url: "http://localhost:4200",
        reuseExistingServer: true,
        timeout: 180000,
      },
});
