import { test, expect, Page } from "@playwright/test";
import { readFileSync } from "node:fs";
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
async function login(page: Page, user: string, password: string) {
  await page.goto("/");
  await page.locator("#username").fill(user);
  await page.locator("#password").fill(password);
  await page.locator("#kc-login").click();
  await expect(
    page.getByRole("heading", { name: "Vos projets méritent un nouvel élan." }),
  ).toBeVisible();
}
test("client credit, advisor decision, notification and isolation", async ({
  browser,
}) => {
  const c1 = await browser.newContext(),
    c2 = await browser.newContext(),
    a = await browser.newContext();
  const client = await c1.newPage(),
    other = await c2.newPage(),
    advisor = await a.newPage();
  await login(client, "client1", env["DEMO_CLIENT_PASSWORD"]);
  await client
    .getByRole("link", { name: "Mes crédits", exact: false })
    .first()
    .click();
  await client.getByLabel("Montant (MAD)", { exact: true }).fill("4200.50");
  await client.getByLabel("Durée (mois)").fill("18");
  await client.getByRole("button", { name: "Soumettre ma demande" }).click();
  await expect(client.getByRole("status")).toContainText("Demande enregistrée");
  const ref = (await client.getByRole("status").innerText()).match(
    /CR-[a-f0-9-]+/,
  )![0];
  await expect(client.getByRole("row").filter({ hasText: ref })).toContainText(
    "En attente",
  );
  await client.goto("/advisor");
  await expect(client).toHaveURL(/overview/);
  await login(advisor, "advisor", env["DEMO_ADVISOR_PASSWORD"]);
  await advisor.getByRole("link", { name: "Espace conseiller" }).click();
  const row = advisor.getByRole("row").filter({ hasText: ref });
  await row.getByRole("button", { name: "Examiner" }).click();
  await advisor
    .getByLabel("Motif obligatoire")
    .fill("Validation du dossier de démonstration Angular");
  await advisor.getByRole("button", { name: "Confirmer la décision" }).click();
  await expect(row).toContainText("Accepté");
  await client.goto("/credits");
  await expect(
    client.locator(".notification").filter({ hasText: ref }),
  ).toBeVisible();
  await client
    .locator(".notification")
    .filter({ hasText: ref })
    .getByRole("button", { name: "Marquer comme lue" })
    .click();
  await expect(
    client.locator(".notification").filter({ hasText: ref }),
  ).not.toHaveClass(/unread/);
  await login(other, "client2", env["DEMO_CLIENT2_PASSWORD"]);
  await other.goto("/credits");
  await expect(
    other.getByRole("heading", { name: "Mes crédits", exact: true }),
  ).toBeVisible();
  await expect(other.getByText(ref)).toHaveCount(0);
  await c1.close();
  await c2.close();
  await a.close();
});
test("responsive client navigation and Telegram link", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await login(page, "client1", env["DEMO_CLIENT_PASSWORD"]);
  await page
    .getByRole("link", { name: "Mes crédits", exact: false })
    .first()
    .click();
  await expect(
    page.getByRole("heading", { name: "Mes crédits", exact: true }),
  ).toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth + 1,
    ),
  ).toBeTruthy();
  if (env["TELEGRAM_BOT_USERNAME"]) {
    await page
      .getByRole("button", { name: "Lier mon compte Telegram" })
      .click();
    await expect(
      page.getByRole("link", { name: "Ouvrir Telegram" }),
    ).toHaveAttribute("href", /^https:\/\/t.me\/[^?]+\?start=link_[\w-]+$/);
  }
  await page.screenshot({
    path: "test-results/credits-mobile.png",
    fullPage: true,
  });
});
