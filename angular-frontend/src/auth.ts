import { Injectable, inject } from "@angular/core";
import { CanActivateFn, Router } from "@angular/router";
import Keycloak from "keycloak-js";
@Injectable({ providedIn: "root" })
export class Auth {
  keycloak!: Keycloak;
  async init() {
    const config = await fetch("/config.json").then((r) => r.json());
    this.keycloak = new Keycloak({
      url: config.keycloakUrl,
      realm: config.realm,
      clientId: config.clientId,
    });
    await this.keycloak.init({
      onLoad: "login-required",
      pkceMethod: "S256",
      checkLoginIframe: false,
    });
  }
  has(role: string) {
    return this.keycloak?.hasRealmRole(role) ?? false;
  }
  get name(): string {
    return (
      this.keycloak?.tokenParsed?.["given_name"] ||
      this.keycloak?.tokenParsed?.["preferred_username"] ||
      "Mon compte"
    );
  }
  async token() {
    await this.keycloak.updateToken(30);
    return this.keycloak.token!;
  }
  logout() {
    return this.keycloak.logout({ redirectUri: location.origin });
  }
}
export const roleGuard =
  (role: string): CanActivateFn =>
  () => {
    const auth = inject(Auth),
      router = inject(Router);
    return auth.has(role) || router.parseUrl("/overview");
  };
