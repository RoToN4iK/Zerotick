import { computed, inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { HttpClient, httpResource } from '@angular/common/http';
import { User } from '../api/users';
import { errorCode } from '../api/errors';

export interface TokenResponse {
  accessToken: string;
  expiresIn: number;
}

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly http = inject(HttpClient);

  readonly token = signal<string | null>(null);
  private readonly loggedIn = computed(() => this.token() != null);
  readonly user = httpResource<User>(() => (this.loggedIn() ? '/api/me' : undefined));

  async login(email: string, password: string): Promise<void> {
    const response = await firstValueFrom(
      this.http.post<TokenResponse>('/api/auth/login', { email, password }),
    );

    this.token.set(response.accessToken);
  }

  async signUp(displayName: string, email: string, password: string): Promise<void> {
    const response = await firstValueFrom(
      this.http.post<TokenResponse>('/api/auth/register', { displayName, email, password }),
    );

    this.token.set(response.accessToken);
  }

  async logout(): Promise<void> {
    await firstValueFrom(this.http.post('/api/auth/logout', null));
    this.token.set(null);
  }

  private refreshing: Promise<string> | null = null;

  refresh(): Promise<string> {
    this.refreshing ??= this.askForToken().finally(() => (this.refreshing = null));
    return this.refreshing;
  }

  private async askForToken(): Promise<string> {
    try {
      const response = await firstValueFrom(
        this.http.post<TokenResponse>('/api/auth/refresh', null),
      );

      this.token.set(response.accessToken);
      return response.accessToken;
    } catch (e) {
      if (errorCode(e)) {
        this.token.set(null);
      }
      throw e;
    }
  }

  async restore(): Promise<void> {
    try {
      await this.refresh();
    } catch {
      this.token.set(null);
    }
  }
}
