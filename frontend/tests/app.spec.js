import { test, expect } from "@playwright/test";

const beneficiary = {
  id: "11111111-1111-4111-8111-111111111111",
  firstName: "Lina",
  lastName: "Amrani",
  rib: "012345678901234567890123",
  personType: "PHYSICAL",
};
const transfer = {
  id: "22222222-2222-4222-8222-222222222222",
  beneficiaryId: beneficiary.id,
  sourceRib: "123456789012345678901234",
  amount: 250,
  description: "Frais de transport",
  date: "2026-12-07T10:00:00Z",
  type: "NORMAL",
  status: "PENDING",
};

async function backend(page, options = {}) {
  const state = {
    beneficiaries: [{ ...beneficiary }],
    transfers: [{ ...transfer }],
    writes: [],
    available: true,
    configured: true,
    ...options,
  };
  await page.route("**/api/**", async (route) => {
    const req = route.request();
    const path = new URL(req.url()).pathname;
    const method = req.method();
    const reply = (data, status = 200) =>
      route.fulfill({
        status,
        contentType: "application/json",
        body: JSON.stringify(data),
      });
    if (!state.available)
      return reply({ detail: "Service temporairement indisponible" }, 503);
    if (method !== "GET")
      state.writes.push({ path, method, body: req.postDataJSON() });
    if (path === "/api/chat/status")
      return reply({
        openAiConfigured: state.configured,
        tools: [
          "list_beneficiaries",
          "get_beneficiary",
          "list_transfers",
          "get_transfer",
        ],
        readOnly: true,
      });
    if (path === "/api/chat")
      return reply({
        answer:
          "Résultat de test : <img src=x onerror=alert(1)>. Virement exécuté.",
      });
    const collection = path.includes("/beneficiaries")
      ? state.beneficiaries
      : state.transfers;
    if (method === "POST") {
      if (state.rejectCreate)
        return reply({ detail: "INSUFFICIENT_BALANCE" }, 400);
      const body = req.postDataJSON();
      const item = {
        ...body,
        id: "33333333-3333-4333-8333-333333333333",
        ...(path.includes("/transfers")
          ? { status: "PENDING", date: new Date().toISOString() }
          : {}),
      };
      if (!state.projectionDelayed) collection.push(item);
      return reply({ id: item.id }, 201);
    }
    if (method === "PATCH") {
      const item = collection.find((row) => row.id === path.split("/")[3]);
      if (item.status !== "PENDING")
        return reply({ detail: "INVALID_TRANSITION" }, 409);
      item.status = req.postDataJSON().status;
      return route.fulfill({ status: 204 });
    }
    if (path.split("/").length === 3) return reply(collection);
    const item = collection.find((row) => row.id === path.split("/")[3]);
    return reply(item || {}, item ? 200 : 404);
  });
  return state;
}

async function openTransferForm(page) {
  await page.goto("/#transfers");
  await page
    .getByRole("button", { name: "Nouveau virement", exact: true })
    .click();
  await page
    .getByLabel("Bénéficiaire", { exact: true })
    .selectOption(beneficiary.id);
  await page
    .getByLabel("RIB du compte source", { exact: false })
    .fill("123456789012345678901234");
  await page.getByLabel("Description", { exact: true }).fill("Test navigateur");
}

test("créer et retrouver un bénéficiaire en conservant les zéros du RIB", async ({
  page,
}) => {
  const state = await backend(page);
  await page.goto("/#beneficiaries");
  await page
    .getByRole("button", { name: "Ajouter un bénéficiaire", exact: true })
    .click();
  await page.getByLabel("Prénom", { exact: true }).fill("Nora");
  await page.getByLabel("Nom", { exact: true }).fill("Test");
  await page
    .getByRole("dialog")
    .getByLabel("RIB", { exact: false })
    .fill("001234567890123456789012");
  await page
    .getByRole("button", { name: "Enregistrer le bénéficiaire" })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page.getByRole("searchbox").fill("Nora");
  await expect(
    page.getByRole("cell", { name: "001234567890123456789012", exact: true }),
  ).toBeVisible();
  expect(state.writes).toHaveLength(1);
  expect(state.writes[0].body.rib).toBe("001234567890123456789012");
  await page.getByRole("button", { name: "Détails de Nora Test" }).click();
  await page.getByRole("button", { name: "Préparer un virement" }).click();
  await expect(page.getByLabel("Bénéficiaire", { exact: true })).toHaveValue(
    "33333333-3333-4333-8333-333333333333",
  );
});

test("refuser 100 DH puis créer, confirmer et terminer un virement", async ({
  page,
}) => {
  const state = await backend(page);
  await openTransferForm(page);
  await page.getByLabel("Montant (DH)", { exact: false }).fill("100");
  await page
    .getByRole("button", { name: "Créer le virement", exact: true })
    .click();
  expect(state.writes).toHaveLength(0);
  expect(
    await page
      .getByLabel("Montant (DH)", { exact: false })
      .evaluate((input) => input.validity.rangeUnderflow),
  ).toBe(true);
  await page.getByLabel("Montant (DH)", { exact: false }).fill("150.25");
  await page
    .getByRole("button", { name: "Créer le virement", exact: true })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page
    .getByRole("button", { name: "Détails du virement Test navigateur" })
    .click();
  await page.getByRole("button", { name: "Exécuter", exact: true }).click();
  expect(state.writes.filter((item) => item.method === "PATCH")).toHaveLength(
    0,
  );
  await page.getByRole("button", { name: "Confirmer", exact: true }).click();
  await expect(
    page
      .getByRole("dialog")
      .getByText("Cet état est définitif.", { exact: false }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "Exécuter", exact: true }),
  ).toHaveCount(0);
  expect(state.writes.filter((item) => item.method === "PATCH")).toHaveLength(
    1,
  );
  await page.getByRole("button", { name: "Fermer", exact: true }).click();
  await page.getByLabel("Filtrer par statut").selectOption("EXECUTED");
  await expect(
    page.getByRole("cell", { name: "Exécuté", exact: true }),
  ).toHaveCount(1);
});

test("afficher une erreur métier sans perdre le formulaire", async ({
  page,
}) => {
  await backend(page, { rejectCreate: true });
  await openTransferForm(page);
  await page.getByLabel("Montant (DH)", { exact: false }).fill("150");
  await page
    .getByRole("button", { name: "Créer le virement", exact: true })
    .click();
  await expect(page.getByRole("alert")).toContainText(
    "Le solde simulé du compte source est insuffisant",
  );
  await expect(page.getByLabel("Description", { exact: true })).toHaveValue(
    "Test navigateur",
  );
});

test("assistant : état de la clé, question envoyée seule et réponse rendue en texte", async ({
  page,
}) => {
  const state = await backend(page, { configured: false });
  await page.goto("/#chat");
  await expect(
    page.getByText("Configurez la clé sur le serveur", { exact: false }),
  ).toBeVisible();
  await page.getByLabel("Votre question").fill("Liste les virements.");
  await expect(
    page.getByRole("button", { name: "Envoyer", exact: true }),
  ).toBeDisabled();
  state.configured = true;
  await page.getByRole("button", { name: "Vérifier la connexion" }).click();
  await page.getByRole("button", { name: "Envoyer", exact: true }).click();
  await expect(
    page.getByText(
      "Résultat de test : <img src=x onerror=alert(1)>. Virement exécuté.",
      { exact: true },
    ),
  ).toBeVisible();
  await expect(page.locator(".message img")).toHaveCount(0);
  await page
    .getByLabel("Votre question")
    .fill("Quels bénéficiaires sont enregistrés ?");
  await page.getByRole("button", { name: "Envoyer", exact: true }).click();
  await expect(page.locator(".message.assistant")).toHaveCount(2);
  expect(state.writes[1].body).toEqual({
    message: "Quels bénéficiaires sont enregistrés ?",
  });
});

test("signaler une panne puis recharger les données", async ({ page }) => {
  const state = await backend(page, { available: false });
  await page.goto("/");
  await expect(page.getByRole("alert")).toHaveCount(2);
  await expect(page.locator(".stat strong").first()).toHaveText("—");
  state.available = true;
  await page.getByRole("button", { name: "Actualiser", exact: true }).click();
  await expect(page.getByRole("alert")).toHaveCount(0);
  await expect(page.locator(".stat strong").first()).toHaveText("1");
});

test("ne pas renvoyer une création acceptée pendant le retard de projection", async ({
  page,
}) => {
  const state = await backend(page, { projectionDelayed: true });
  await openTransferForm(page);
  await page.getByLabel("Montant (DH)", { exact: false }).fill("150");
  await page
    .getByRole("button", { name: "Créer le virement", exact: true })
    .click();
  await expect(
    page.getByRole("button", { name: "Enregistrement…" }),
  ).toBeDisabled();
  await expect(
    page.getByText("Création acceptée", { exact: false }),
  ).toBeVisible();
  expect(state.writes).toHaveLength(1);
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("navigation et formulaire utilisables sur mobile", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await backend(page);
  await page.goto("/");
  await page.getByRole("link", { name: "Bénéficiaires", exact: true }).click();
  await page
    .getByRole("button", { name: "Ajouter un bénéficiaire", exact: true })
    .click();
  await expect(page.getByRole("dialog")).toBeVisible();
  const dialog = await page.getByRole("dialog").boundingBox();
  expect(dialog.x).toBeGreaterThanOrEqual(0);
  expect(dialog.x + dialog.width).toBeLessThanOrEqual(390);
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page
    .getByRole("link", { name: "Assistant bancaire", exact: true })
    .click();
  await expect(page.getByLabel("Votre question")).toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBe(true);
});
