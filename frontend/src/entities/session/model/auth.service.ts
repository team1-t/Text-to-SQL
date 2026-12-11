import { Injectable } from '@angular/core';
import Keycloak from 'keycloak-js';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly redirectUri = new URL('/', window.location.origin).href;
  private readonly keycloak = new Keycloak({
    url: 'http://localhost:8180',
    realm: 'text2sql',
    clientId: 'text2sql-web',
  });

  initialize(): Promise<boolean> {
    return this.keycloak.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      redirectUri: this.redirectUri,
    });
  }

  isAuthenticated(): boolean {
    return this.keycloak.authenticated === true;
  }

  login(): Promise<void> {
    return this.keycloak.login();
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: this.redirectUri, logoutMethod: 'POST' });
  }

  async getAccessToken(): Promise<string> {
    await this.keycloak.updateToken(30);

    const token = this.keycloak.token;
    if (!token) {
      throw new Error('Токен доступа недоступен');
    }

    return token;
  }
}
