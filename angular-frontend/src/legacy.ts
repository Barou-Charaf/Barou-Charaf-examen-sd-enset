import { Component, inject, signal, OnInit } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { Api } from "./api";
@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: "./legacy.html",
})
export class Legacy implements OnInit {
  api = inject(Api);
  beneficiaries = signal<any[]>([]);
  transfers = signal<any[]>([]);
  busy = signal(false);
  error = signal("");
  message = signal("");
  search = "";
  b = { firstName: "", lastName: "", rib: "", personType: "PHYSICAL" };
  t = {
    beneficiaryId: "",
    sourceRib: "",
    amount: null as number | null,
    type: "NORMAL",
    description: "",
  };
  ngOnInit() {
    void this.load();
  }
  filtered() {
    const q = this.search.toLocaleLowerCase();
    return this.beneficiaries().filter((x) =>
      (x.firstName + " " + x.lastName + " " + x.rib)
        .toLocaleLowerCase()
        .includes(q),
    );
  }
  async load() {
    try {
      const [b, t] = await Promise.all([
        this.api.request<any[]>("/beneficiaries"),
        this.api.request<any[]>("/transfers"),
      ]);
      this.beneficiaries.set(b);
      this.transfers.set(t);
    } catch (e) {
      this.error.set((e as Error).message);
    }
  }
  async run(action: () => Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set("");
    this.message.set("");
    try {
      await action();
      await this.load();
    } catch (e) {
      this.error.set((e as Error).message);
    } finally {
      this.busy.set(false);
    }
  }
  createBeneficiary() {
    return this.run(async () => {
      const r = await this.api.request("/beneficiaries", "POST", this.b);
      await this.api.projected("/beneficiaries/" + r.id);
      this.message.set("Bénéficiaire créé.");
      this.b = { firstName: "", lastName: "", rib: "", personType: "PHYSICAL" };
    });
  }
  createTransfer() {
    return this.run(async () => {
      const r = await this.api.request("/transfers", "POST", this.t);
      await this.api.projected("/transfers/" + r.id);
      this.message.set("Virement créé : " + r.id);
    });
  }
  change(t: any, status: string) {
    if (!confirm("Confirmer le passage définitif à " + status + " ?")) return;
    return this.run(async () => {
      await this.api.request("/transfers/" + t.id + "/status", "PATCH", {
        status,
      });
      await this.api.projected(
        "/transfers/" + t.id,
        (v) => v.status === status,
      );
      this.message.set("Virement mis à jour.");
    });
  }
}
@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `<div class="heading">
      <div>
        <span class="eyebrow">UN COUP DE MAIN AU QUOTIDIEN</span>
        <h1>Assistant bancaire</h1>
        <p>Consultez vos bénéficiaires et virements en langage naturel.</p>
      </div>
    </div>
    <section class="panel chat">
      <p class="hint">
        Cet assistant consulte les données de démonstration. Pour une demande de
        crédit, utilisez Mes crédits ou Telegram.
      </p>
      @for (m of messages(); track $index) {
        <div [class]="'bubble ' + m.role">
          <strong>{{ m.role === "user" ? "Vous" : "Atlas" }}</strong>
          <p>{{ m.text }}</p>
        </div>
      }
      @if (error()) {
        <p class="notice error" role="alert">{{ error() }}</p>
      }
      <form (ngSubmit)="send()">
        <label
          >Votre question<textarea
            name="question"
            required
            maxlength="2000"
            [(ngModel)]="question"
            placeholder="Liste les virements enregistrés avec leur montant et leur statut."
          ></textarea></label
        ><button class="primary" [disabled]="busy() || !question.trim()">
          {{ busy() ? "Réponse en cours…" : "Envoyer" }}
        </button>
      </form>
    </section>`,
})
export class Chat {
  api = inject(Api);
  messages = signal<{ role: string; text: string }[]>([]);
  question = "";
  busy = signal(false);
  error = signal("");
  async send() {
    if (this.busy() || !this.question.trim()) return;
    this.busy.set(true);
    this.error.set("");
    const q = this.question.trim();
    this.messages.update((a) => [...a, { role: "user", text: q }]);
    this.question = "";
    try {
      const r = await this.api.request("/chat", "POST", { message: q });
      this.messages.update((a) => [
        ...a,
        { role: "assistant", text: r.answer },
      ]);
    } catch (e) {
      this.error.set((e as Error).message);
    } finally {
      this.busy.set(false);
    }
  }
}
