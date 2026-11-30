import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { SignedInUser } from './signed-in-user';

export type SignInOutcome =
  | 'signed-in'
  | 'invalid-credentials'
  | 'not-admin'
  | 'too-many-attempts'
  | 'unavailable';

const AUTH_API = '/api/v1/auth';

/**
 * Admin session state. The session itself is an HttpOnly cookie set by the backend;
 * this service only remembers who is signed in.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly currentUser = signal<SignedInUser | null>(null);
  private sessionChecked = false;

  readonly signedInUser = this.currentUser.asReadonly();
  readonly isSignedInAdmin = computed(() => this.currentUser()?.role === 'ADMIN');

  /** Asks the backend once whether a session already exists (e.g. after a page reload). */
  async restoreSession(): Promise<SignedInUser | null> {
    if (!this.sessionChecked) {
      try {
        this.currentUser.set(await firstValueFrom(this.http.get<SignedInUser>(`${AUTH_API}/me`)));
      } catch {
        this.currentUser.set(null);
      }
      this.sessionChecked = true;
    }
    return this.currentUser();
  }

  async signIn(email: string, password: string): Promise<SignInOutcome> {
    try {
      // Sets the XSRF-TOKEN cookie that Angular sends back as the X-XSRF-TOKEN header.
      await firstValueFrom(this.http.get(`${AUTH_API}/csrf`));
      const user = await firstValueFrom(
        this.http.post<SignedInUser>(`${AUTH_API}/login`, { email, password }),
      );
      if (user.role !== 'ADMIN') {
        await this.signOut();
        return 'not-admin';
      }
      this.currentUser.set(user);
      this.sessionChecked = true;
      return 'signed-in';
    } catch (error) {
      return failureOutcome(error);
    }
  }

  async signOut(): Promise<void> {
    try {
      await firstValueFrom(this.http.post(`${AUTH_API}/logout`, null));
    } finally {
      this.forgetSession();
    }
  }

  /** Called when the backend reports the session is gone (expired or signed out elsewhere). */
  forgetSession(): void {
    this.currentUser.set(null);
    this.sessionChecked = true;
  }
}

function failureOutcome(error: unknown): SignInOutcome {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 401) return 'invalid-credentials';
    if (error.status === 429) return 'too-many-attempts';
  }
  return 'unavailable';
}
