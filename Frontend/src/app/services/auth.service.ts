import { Injectable, signal, computed } from '@angular/core';
import { AuthUser } from '../models/claim.model';

const KEYCLOAK_BASE = 'http://localhost:8180/realms/insursmart/protocol/openid-connect';
const CLIENT_ID = 'insursmart-web';
const TOKEN_KEY = 'insursmart_access_token';
const ID_TOKEN_KEY = 'insursmart_id_token';
const VERIFIER_KEY = 'insursmart_pkce_verifier';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly tokenSignal = signal<string | null>(localStorage.getItem(TOKEN_KEY));

  readonly token = this.tokenSignal.asReadonly();
  readonly isAuthenticated = computed(() => {
    const u = this.user();
    if (!u) return false;
    return !u.exp || u.exp * 1000 > Date.now();
  });

  readonly user = computed<AuthUser | null>(() => {
    const raw = this.tokenSignal();
    if (!raw) return null;
    return this.decodeJwt(raw);
  });

  readonly isStaff = computed(() => {
    const role = this.user()?.primaryRole;
    return role === 'AGENT' || role === 'ADMIN';
  });

  async handleCallbackIfPresent(): Promise<string | null> {
    const params = new URLSearchParams(window.location.search);
    const code = params.get('code');
    const error = params.get('error');

    if (error) {
      window.history.replaceState({}, document.title, window.location.pathname);
      return `Erreur Keycloak : ${error} (${params.get('error_description') ?? ''})`;
    }

    if (!code) {
      return null;
    }

    const verifier = sessionStorage.getItem(VERIFIER_KEY);
    sessionStorage.removeItem(VERIFIER_KEY);
    window.history.replaceState({}, document.title, window.location.pathname);

    if (!verifier) {
      return 'Code PKCE manquant, veuillez relancer la connexion.';
    }

    const body = new URLSearchParams({
      grant_type: 'authorization_code',
      client_id: CLIENT_ID,
      code,
      redirect_uri: window.location.origin + '/',
      code_verifier: verifier
    });

    const resp = await fetch(`${KEYCLOAK_BASE}/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body
    });

    if (!resp.ok) {
      const txt = await resp.text();
      return `Echec echange code Keycloak (${resp.status}) : ${txt}`;
    }

    const data = await resp.json();
    this.saveTokens(data.access_token, data.id_token);
    return null;
  }

  async loginWithKeycloakPkce(): Promise<void> {
    const verifier = this.randomString(64);
    sessionStorage.setItem(VERIFIER_KEY, verifier);
    const challenge = await this.sha256Base64Url(verifier);

    const url = new URL(`${KEYCLOAK_BASE}/auth`);
    url.searchParams.set('client_id', CLIENT_ID);
    url.searchParams.set('redirect_uri', window.location.origin + '/');
    url.searchParams.set('response_type', 'code');
    url.searchParams.set('scope', 'openid profile email roles');
    url.searchParams.set('code_challenge', challenge);
    url.searchParams.set('code_challenge_method', 'S256');

    window.location.href = url.toString();
  }

  async loginWithPassword(username: string, password: string): Promise<void> {
    const body = new URLSearchParams({
      grant_type: 'password',
      client_id: CLIENT_ID,
      scope: 'openid profile email roles',
      username,
      password
    });

    const resp = await fetch(`${KEYCLOAK_BASE}/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body
    });

    if (!resp.ok) {
      const err = await resp.json().catch(() => ({}));
      throw new Error(err.error_description || `Keycloak HTTP ${resp.status}`);
    }

    const data = await resp.json();
    this.saveTokens(data.access_token, data.id_token);
  }

  logout(redirectToKeycloak = false): void {
    const idToken = localStorage.getItem(ID_TOKEN_KEY);
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(ID_TOKEN_KEY);
    this.tokenSignal.set(null);

    if (redirectToKeycloak) {
      const url = new URL(`${KEYCLOAK_BASE}/logout`);
      url.searchParams.set('post_logout_redirect_uri', window.location.origin + '/');
      if (idToken) {
        url.searchParams.set('id_token_hint', idToken);
      }
      window.location.href = url.toString();
    }
  }

  private saveTokens(accessToken: string, idToken?: string): void {
    localStorage.setItem(TOKEN_KEY, accessToken);
    if (idToken) {
      localStorage.setItem(ID_TOKEN_KEY, idToken);
    }
    this.tokenSignal.set(accessToken);
  }

  private decodeJwt(token: string): AuthUser | null {
    try {
      const parts = token.split('.');
      if (parts.length < 2) return null;
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const json = decodeURIComponent(
        atob(base64)
          .split('')
          .map(c => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
          .join('')
      );
      const payload = JSON.parse(json);
      const roles: string[] = Array.isArray(payload?.realm_access?.roles)
        ? payload.realm_access.roles
        : [];
      const primaryRole: 'ADMIN' | 'AGENT' | 'CLIENT' = roles.includes('ADMIN')
        ? 'ADMIN'
        : roles.includes('AGENT')
          ? 'AGENT'
          : 'CLIENT';

      return {
        sub: payload.sub ?? '',
        username: payload.preferred_username ?? payload.sub ?? 'utilisateur',
        email: payload.email,
        roles,
        primaryRole,
        exp: payload.exp
      };
    } catch {
      return null;
    }
  }

  private randomString(length: number): string {
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~';
    const bytes = new Uint8Array(length);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, b => chars[b % chars.length]).join('');
  }

  private async sha256Base64Url(input: string): Promise<string> {
    const encoded = new TextEncoder().encode(input);
    const digest = await crypto.subtle.digest('SHA-256', encoded);
    const bytes = new Uint8Array(digest);
    let binary = '';
    bytes.forEach(b => (binary += String.fromCharCode(b)));
    return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
}
