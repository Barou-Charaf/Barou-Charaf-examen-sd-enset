import { Component, inject, signal, OnInit, OnDestroy } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { Api, Credit, Notification } from "./api";
@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: "./credits.html",
})
export class Credits implements OnInit, OnDestroy {
  api = inject(Api);
  credits = signal<Credit[]>([]);
  notifications = signal<Notification[]>([]);
  error = signal("");
  message = signal("");
  busy = signal(false);
  linkBusy = signal(false);
  linked = signal(false);
  linkUrl = signal("");
  amount: number | null = null;
  duration: number | null = null;
  private timer?: ReturnType<typeof setInterval>;
  private requestId = crypto.randomUUID();
  private payload = "";
  ngOnInit() {
    void this.load();
    this.timer = setInterval(() => void this.load(false), 15000);
  }
  ngOnDestroy() {
    clearInterval(this.timer);
  }
  label(s: string) {
    return (
      (
        {
          PENDING: "En attente",
          ACCEPTED: "Accepté",
          REJECTED: "Refusé",
        } as Record<string, string>
      )[s] || s
    );
  }
  async load(clear = true) {
    if (clear) this.error.set("");
    try {
      const [c, n, l] = await Promise.all([
        this.api.request<Credit[]>("/credits"),
        this.api.request<Notification[]>("/notifications"),
        this.api.request("/telegram"),
      ]);
      this.credits.set(c);
      this.notifications.set(n);
      this.linked.set(l.linked);
      if (l.linked) this.linkUrl.set("");
    } catch (e) {
      this.error.set((e as Error).message);
    }
  }
  async submit() {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set("");
    this.message.set("");
    const body = { amount: this.amount, durationMonths: this.duration };
    const payload = JSON.stringify(body);
    if (this.payload !== payload) {
      this.requestId = crypto.randomUUID();
      this.payload = payload;
    }
    try {
      const r = await this.api.request("/credits", "POST", body, {
        "Idempotency-Key": this.requestId,
      });
      this.message.set("Demande enregistrée : " + r.reference);
      await this.api.projected("/credits/" + r.reference);
      this.amount = null;
      this.duration = null;
      this.payload = "";
      await this.load(false);
    } catch (e) {
      this.error.set((e as Error).message);
    } finally {
      this.busy.set(false);
    }
  }
  async link() {
    this.linkBusy.set(true);
    try {
      this.linkUrl.set(
        (await this.api.request("/telegram/link-token", "POST")).url,
      );
    } catch (e) {
      this.error.set((e as Error).message);
    } finally {
      this.linkBusy.set(false);
    }
  }
  async unlink() {
    this.linkBusy.set(true);
    try {
      await this.api.request("/telegram", "DELETE");
      this.linkUrl.set("");
      await this.load();
    } catch (e) {
      this.error.set((e as Error).message);
    } finally {
      this.linkBusy.set(false);
    }
  }
  async read(n: Notification) {
    try {
      await this.api.request("/notifications/" + n.eventId + "/read", "PATCH");
      await this.load(false);
    } catch (e) {
      this.error.set((e as Error).message);
    }
  }
}
