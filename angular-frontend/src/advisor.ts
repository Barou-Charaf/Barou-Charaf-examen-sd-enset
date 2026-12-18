import { Component, inject, signal, OnInit } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { Api, Credit } from "./api";
@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: "./advisor.html",
})
export class Advisor implements OnInit {
  api = inject(Api);
  data = signal<{
    pending: number;
    accepted: number;
    rejected: number;
    averageDecisionSeconds: number | null;
    requests: Credit[];
  }>({
    pending: 0,
    accepted: 0,
    rejected: 0,
    averageDecisionSeconds: null,
    requests: [],
  });
  error = signal("");
  message = signal("");
  selected = signal<Credit | null>(null);
  busy = signal(false);
  from = "";
  to = "";
  status = "";
  reason = "";
  decision = "ACCEPTED";
  ngOnInit() {
    void this.load();
  }
  label(s: string) {
    return (
      {
        PENDING: "En attente",
        ACCEPTED: "Accepté",
        REJECTED: "Refusé",
      } as Record<string, string>
    )[s];
  }
  async load() {
    this.error.set("");
    try {
      const query = new URLSearchParams();
      if (this.from) query.set("from", this.from);
      if (this.to) query.set("to", this.to);
      if (this.status) query.set("status", this.status);
      this.data.set(await this.api.request("/advisor/credits?" + query));
    } catch (e) {
      this.error.set((e as Error).message);
    }
  }
  async decide() {
    if (this.busy() || !this.selected()) return;
    this.busy.set(true);
    try {
      const ref = this.selected()!.reference;
      await this.api.request("/advisor/credits/" + ref + "/decision", "PATCH", {
        status: this.decision,
        reason: this.reason.trim(),
      });
      this.selected.set(null);
      this.message.set(
        "Décision enregistrée. La notification sera transmise au client.",
      );
      await this.api.projected("/advisor/credits", (d) =>
        d.requests.some(
          (c: Credit) => c.reference === ref && c.status !== "PENDING",
        ),
      );
      await this.load();
    } catch (e) {
      this.error.set((e as Error).message);
      this.selected.set(null);
    } finally {
      this.busy.set(false);
    }
  }
}
