import { Injectable, inject } from "@angular/core";
import { Auth } from "./auth";
@Injectable({ providedIn: "root" })
export class Api {
  private auth = inject(Auth);
  async request<T = any>(
    path: string,
    method = "GET",
    body?: unknown,
    extra: Record<string, string> = {},
  ): Promise<T> {
    let response: Response;
    try {
      response = await fetch("/api" + path, {
        method,
        headers: {
          Authorization: "Bearer " + (await this.auth.token()),
          "Content-Type": "application/json",
          ...extra,
        },
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: AbortSignal.timeout(path === "/chat" ? 90000 : 25000),
      });
    } catch {
      throw new Error(
        method === "GET"
          ? "Connexion indisponible. Réessayez après le démarrage des services."
          : "Résultat incertain. Vérifiez la liste avant de recommencer ; la demande peut avoir été enregistrée.",
      );
    }
    if (response.status === 204) return undefined as T;
    const value = await response.json().catch(() => null);
    if (!response.ok) {
      const messages: Record<string, string> = {
        OPENAI_NOT_CONFIGURED:
          "Configurez la clé OpenAI du serveur pour utiliser le chat. Telegram reste disponible sans OpenAI.",
        MCP_TOOLS_UNAVAILABLE:
          "Les outils bancaires sont temporairement indisponibles.",
        INVALID_TRANSITION: "Cette opération a déjà été traitée.",
        ALREADY_DECIDED: "Ce crédit a déjà une décision définitive.",
      };
      throw new Error(
        messages[value?.detail] ||
          value?.detail ||
          `Opération refusée (HTTP ${response.status}).`,
      );
    }
    return value as T;
  }
  async projected(path: string, matches: (v: any) => boolean = () => true) {
    for (let i = 0; i < 20; i++) {
      try {
        const v = await this.request(path);
        if (matches(v)) return;
      } catch {}
      await new Promise((r) => setTimeout(r, 400));
    }
  }
}
export interface Credit {
  reference: string;
  amount: number;
  durationMonths: number;
  status: string;
  submittedAt: string;
  decidedAt?: string;
  reason?: string;
  ownerId: string;
}
export interface Notification {
  eventId: string;
  reference: string;
  status: string;
  reason: string;
  decidedAt: string;
  readAt?: string;
}
