import { test, expect } from "@playwright/test";

test("parcours réel via la Gateway : bénéficiaire, virement, exécution", async ({
  page,
}) => {
  test.skip(
    process.env.LIVE_API !== "1",
    "Nécessite les services locaux et crée des données de démonstration.",
  );
  test.setTimeout(120000);
  const suffix = Date.now().toString();
  const description = `Démonstration React ${suffix}`;
  const faults = [];
  page.on("pageerror", (error) => faults.push(error.message));
  await page.goto("/#beneficiaries");
  await page
    .getByRole("button", { name: "Ajouter un bénéficiaire", exact: true })
    .click();
  await page.getByLabel("Prénom", { exact: true }).fill("Démo");
  await page.getByLabel("Nom", { exact: true }).fill(`React ${suffix}`);
  await page
    .getByRole("dialog")
    .getByLabel("RIB", { exact: false })
    .fill("012345678901234567890123");
  await page
    .getByRole("button", { name: "Enregistrer le bénéficiaire" })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0, { timeout: 30000 });
  await page
    .getByRole("button", { name: `Détails de Démo React ${suffix}` })
    .click();
  await page.getByRole("button", { name: "Préparer un virement" }).click();
  await page
    .getByLabel("RIB du compte source", { exact: false })
    .fill("123456789012345678901234");
  await page.getByLabel("Montant (DH)", { exact: false }).fill("150");
  await page.getByLabel("Description", { exact: true }).fill(description);
  await page
    .getByRole("button", { name: "Créer le virement", exact: true })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0, { timeout: 30000 });
  await page
    .getByRole("button", { name: `Détails du virement ${description}` })
    .click();
  await page.getByRole("button", { name: "Exécuter", exact: true }).click();
  await page.getByRole("button", { name: "Confirmer", exact: true }).click();
  await expect(
    page
      .getByRole("dialog")
      .getByText("Cet état est définitif.", { exact: false }),
  ).toBeVisible({ timeout: 30000 });
  await page.getByRole("button", { name: "Fermer", exact: true }).click();
  await page.getByRole("link", { name: "Vue d’ensemble", exact: true }).click();
  await page.screenshot({
    path: "../.local-run/frontend-overview.png",
    fullPage: true,
  });
  await page
    .getByRole("link", { name: "Assistant bancaire", exact: true })
    .click();
  await expect(
    page.getByText("État de l’assistant", { exact: true }),
  ).toBeVisible();
  await page.screenshot({
    path: "../.local-run/frontend-chat.png",
    fullPage: true,
  });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.screenshot({
    path: "../.local-run/frontend-mobile.png",
    fullPage: true,
  });
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBe(true);
  expect(faults).toEqual([]);
});
