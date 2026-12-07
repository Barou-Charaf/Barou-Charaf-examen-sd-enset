const messages = {
  OPENAI_NOT_CONFIGURED:
    "La clé OpenAI n’est pas configurée sur le serveur. Consultez le guide du chatbot.",
  MCP_TOOLS_UNAVAILABLE:
    "Les outils de consultation sont indisponibles. Réessayez plus tard.",
  AI_OR_MCP_UNAVAILABLE:
    "L’assistant ne peut pas répondre pour le moment. Vérifiez le fournisseur OpenAI et les services MCP.",
  EMPTY_MODEL_RESPONSE: "L’assistant a retourné une réponse vide. Réessayez.",
  INVALID_TRANSFER:
    "Vérifiez les champs du virement : montant supérieur à 100 DH et RIB de 24 chiffres.",
  INSUFFICIENT_BALANCE: "Le solde simulé du compte source est insuffisant.",
  BENEFICIARY_NOT_FOUND:
    "Ce bénéficiaire est introuvable. Actualisez la liste.",
  INVALID_TRANSITION: "Ce virement a déjà changé d’état. Actualisez la liste.",
  TRANSFER_NOT_FOUND: "Ce virement est introuvable.",
};

export async function api(
  path,
  { method = "GET", body, timeout = 20000, signal } = {},
) {
  const timeoutSignal = AbortSignal.timeout(timeout);
  const combinedSignal = signal
    ? AbortSignal.any([signal, timeoutSignal])
    : timeoutSignal;
  let response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      signal: combinedSignal,
      headers: {
        Accept: "application/json",
        ...(body ? { "Content-Type": "application/json" } : {}),
      },
      ...(body ? { body: JSON.stringify(body) } : {}),
    });
  } catch (error) {
    if (signal?.aborted) throw error;
    const uncertain = method !== "GET" && path !== "/chat";
    throw new Error(
      uncertain
        ? "Connexion interrompue ou délai dépassé. Vérifiez la liste avant de recommencer : la demande peut avoir été traitée."
        : "Le service ne répond pas. Vérifiez que la pile est démarrée, puis réessayez.",
    );
  }
  if (response.status === 204) return null;
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const detail = data?.detail;
    const message =
      messages[detail] ||
      detail ||
      (response.status === 400
        ? "Certains champs sont invalides. Vérifiez le formulaire."
        : "Le service est indisponible. Vérifiez le résultat avant de réessayer.");
    const error = new Error(`${message} (HTTP ${response.status})`);
    error.status = response.status;
    throw error;
  }
  if (data === null)
    throw new Error("Réponse inattendue du serveur. Actualisez la page.");
  return data;
}

// Une commande acceptée n'est jamais renvoyée si sa projection tarde à apparaître.
export async function waitForProjection(path, matches = () => true) {
  const deadline = Date.now() + 10000;
  while (Date.now() < deadline) {
    try {
      const value = await api(path, { timeout: 2500 });
      if (matches(value)) return true;
    } catch {
      /* Projection absente ou lecture temporairement indisponible. */
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  return false;
}
