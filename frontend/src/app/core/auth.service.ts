import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, firstValueFrom, of, switchMap, tap } from 'rxjs';

import { Account, SessionConfig } from './models';

/**
 * Session de l'utilisateur connecté.
 * <p>
 * La session elle-même est un cookie HttpOnly géré par le serveur : JavaScript ne peut
 * pas le lire, donc ce service ne stocke AUCUN jeton. Il garde seulement en mémoire
 * le compte affiché (nom, solde), rechargé depuis l'API.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  private readonly accountState = signal<Account | null>(null);
  private readonly demoModeState = signal(false);

  /** Compte connecté, ou null. */
  readonly account = this.accountState.asReadonly();
  readonly isLoggedIn = computed(() => this.accountState() !== null);
  readonly demoMode = this.demoModeState.asReadonly();
  /** Prénom affiché dans l'en-tête ("Alice Martin" -> "Alice"). */
  readonly firstName = computed(() => this.accountState()?.username.split(' ')[0] ?? '');

  /**
   * Au démarrage : récupère le cookie CSRF (et le mode démo), puis la session éventuelle.
   * Ne lève jamais d'erreur : sans session, l'utilisateur est simplement déconnecté.
   */
  init(): Promise<unknown> {
    return firstValueFrom(
      this.loadCsrf().pipe(
        switchMap(() => this.http.get<Account>('/api/auth/me')),
        tap((account) => this.accountState.set(account)),
        catchError(() => {
          this.accountState.set(null);
          return of(null);
        }),
      ),
    );
  }

  login(email: string, password: string): Observable<Account> {
    return this.http
      .post<Account>('/api/auth/login', { email, password })
      .pipe(tap((account) => this.accountState.set(account)));
  }

  register(username: string, email: string, password: string): Observable<Account> {
    return this.http
      .post<Account>('/api/auth/register', { username, email, password })
      .pipe(tap((account) => this.accountState.set(account)));
  }

  /** Déconnexion, puis nouveau jeton CSRF (Spring Security supprime l'ancien à la déconnexion). */
  logout(): Observable<unknown> {
    return this.http.post('/api/auth/logout', null).pipe(
      catchError(() => of(null)),
      tap(() => this.accountState.set(null)),
      switchMap(() => this.loadCsrf()),
    );
  }

  /** Met à jour le compte affiché (après un paiement, un dépôt, une modification du profil...). */
  setAccount(account: Account): void {
    this.accountState.set(account);
  }

  refreshAccount(): void {
    this.http.get<Account>('/api/account').subscribe({
      next: (account) => this.accountState.set(account),
      error: () => undefined,
    });
  }

  /** Session expirée côté serveur : on oublie le compte affiché. */
  clear(): void {
    this.accountState.set(null);
  }

  private loadCsrf(): Observable<SessionConfig | null> {
    return this.http.get<SessionConfig>('/api/auth/csrf').pipe(
      tap((config) => this.demoModeState.set(config.demoMode)),
      catchError(() => of(null)),
    );
  }
}
