import { test, expect } from "@playwright/test";
import { readFileSync } from "node:fs";
test("OIDC login renders the existing Atlas navigation", async ({ page }) => {
  const env = Object.fromEntries(
    readFileSync(new URL("../../.env", import.meta.url), "utf8")
      .split("\n")
      .filter((l) => l.includes("=") && !l.startsWith("#"))
      .map((l) => {
        const i = l.indexOf("=");
        return [
          l.slice(0, i).trim(),
          l
            .slice(i + 1)
            .trim()
            .replace(/^['"]|['"]$/g, ""),
        ];
      }),
  );
  await page.goto("/");
  await page.locator("#username").fill("client1");
  await page.locator("#password").fill(env["DEMO_CLIENT_PASSWORD"]);
  await page.locator("#kc-login").click();
  await expect(
    page.getByRole("heading", { name: "Vos projets méritent un nouvel élan." }),
  ).toBeVisible();
  await expect(
    page.getByRole("link", { name: "Espace conseiller" }),
  ).toHaveCount(0);
  await page.screenshot({
    path: "test-results/overview-desktop.png",
    fullPage: true,
  });
});
