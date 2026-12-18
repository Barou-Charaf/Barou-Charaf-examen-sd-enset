import { Component, inject, provideAppInitializer } from "@angular/core";
import { bootstrapApplication } from "@angular/platform-browser";
import {
  provideRouter,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from "@angular/router";
import { Auth, roleGuard } from "./auth";
import { Credits } from "./credits";
import { Advisor } from "./advisor";
import { Legacy, Chat } from "./legacy";
@Component({
  standalone: true,
  imports: [RouterLink],
  template: `<section class="hero">
      <span class="eyebrow">BIENVENUE DANS VOTRE ESPACE ATLAS</span>
      <h1>Vos projets méritent<br />un nouvel élan.</h1>
      <p>
        Des opérations du quotidien aux projets qui comptent,<br />votre banque
        vous accompagne à chaque étape.
      </p>
      <a
        class="primary"
        [routerLink]="auth.has('ADVISOR') ? '/advisor' : '/credits'"
        >{{
          auth.has("ADVISOR")
            ? "Consulter les dossiers"
            : "Découvrir mon espace crédit"
        }}
        ↗</a
      >
      <div class="hero-mark" aria-hidden="true">A</div>
    </section>
    <div class="cards">
      <a routerLink="/banking" class="panel feature"
        ><span class="icon-tile">⇄</span>
        <h2>Vos opérations</h2>
        <p>Gérez vos bénéficiaires et suivez vos virements.</p>
        <span>Ouvrir mon espace →</span></a
      >
      @if (auth.has("CLIENT")) {
        <a routerLink="/credits" class="panel feature"
          ><span class="icon-tile">↗</span>
          <h2>Un projet à financer</h2>
          <p>
            Soumettez votre demande et retrouvez la décision de votre
            conseiller.
          </p>
          <span>Voir mes crédits →</span></a
        >
      }
      <a routerLink="/chat" class="panel feature"
        ><span class="icon-tile">✦</span>
        <h2>Besoin d’une information ?</h2>
        <p>
          Interrogez l’assistant sur vos données bancaires de démonstration.
        </p>
        <span>Parler à Atlas →</span></a
      >
    </div>`,
})
class Overview {
  auth = inject(Auth);
}
@Component({
  selector: "app-root",
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `<aside class="sidebar">
      <a routerLink="/overview" class="brand"
        ><span class="brand-icon">A</span>atlas<span class="brand-dot"
          >.</span
        ></a
      ><span class="nav-label">MON ESPACE BANCAIRE</span>
      <nav>
        <a routerLink="/overview" routerLinkActive="active"
          ><span>◫</span> Vue d’ensemble</a
        ><a routerLink="/banking" routerLinkActive="active"
          ><span>⇄</span> Opérations</a
        >
        @if (auth.has("CLIENT")) {
          <a routerLink="/credits" routerLinkActive="active"
            ><span>↗</span> Mes crédits</a
          >
        }
        @if (auth.has("ADVISOR")) {
          <a routerLink="/advisor" routerLinkActive="active"
            ><span>▦</span> Espace conseiller</a
          >
        }
        <a routerLink="/chat" routerLinkActive="active"
          ><span>✦</span> Assistant</a
        >
      </nav>
      <div class="sidebar-footer">
        <span class="lock">●</span> Connexion sécurisée
        <p>Votre espace, vos projets.</p>
      </div>
    </aside>
    <div class="workspace">
      <header>
        <span
          >E-Bank <span class="divider">/</span>
          {{
            auth.has("ADVISOR")
              ? "Conseil & accompagnement"
              : "Banque au quotidien"
          }}</span
        >
        <div class="profile">
          <span class="avatar">{{ auth.name.slice(0, 1) }}</span
          ><strong>{{ auth.name }}</strong
          ><button class="text-button" (click)="auth.logout()">
            Déconnexion
          </button>
        </div>
      </header>
      <main><router-outlet /></main>
      <footer>
        Atlas E-Bank · Démonstration pédagogique
        <span>ENSET · Systèmes distribués</span>
      </footer>
    </div>`,
})
class App {
  auth = inject(Auth);
}
bootstrapApplication(App, {
  providers: [
    provideAppInitializer(() => inject(Auth).init()),
    provideRouter([
      { path: "overview", component: Overview },
      {
        path: "credits",
        component: Credits,
        canActivate: [roleGuard("CLIENT")],
      },
      {
        path: "advisor",
        component: Advisor,
        canActivate: [roleGuard("ADVISOR")],
      },
      { path: "banking", component: Legacy },
      { path: "chat", component: Chat },
      { path: "**", redirectTo: "overview" },
    ]),
  ],
}).catch((error: unknown) => {
  console.error(error instanceof Error ? error.message : "Authentication initialization failed");
  document.body.textContent =
    "Connexion indisponible. Vérifiez que Keycloak est démarré sur le port 8180, puis actualisez la page.";
});
