import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { errorMessage } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { Icon } from '../../shared/icon';

/** Comptes créés par le jeu de données de démonstration côté serveur. */
const DEMO_ACCOUNTS = [
  { name: 'Alice', email: 'alice@demo.fr' },
  { name: 'Bob', email: 'bob@demo.fr' },
  { name: 'Chloé', email: 'chloe@demo.fr' },
];
const DEMO_PASSWORD = 'demo1234';

@Component({
  selector: 'pmb-login-page',
  imports: [ReactiveFormsModule, RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="pmb-auth">
      <section class="pmb-card pmb-auth-card">
        <div class="pmb-auth-head">
          <span class="pmb-logo pmb-logo-lg">
            <span class="pmb-logo-mark"><pmb-icon name="logo" /></span>Pay My Buddy
          </span>
          <h1>Bon retour sur Pay My Buddy</h1>
          <p>Connectez-vous pour envoyer de l’argent à vos amis.</p>
        </div>

        @if (error()) {
          <div class="pmb-alert pmb-alert-error" role="alert">
            <pmb-icon name="alert" />
            <p>{{ error() }}</p>
          </div>
        } @else if (expiree()) {
          <div class="pmb-alert pmb-alert-error" role="status">
            <pmb-icon name="clock" />
            <p>Votre session a expiré. Reconnectez-vous pour continuer.</p>
          </div>
        }

        <form class="pmb-auth-form" [formGroup]="form" (ngSubmit)="submit()">
          <div class="pmb-field">
            <label class="pmb-label" for="email">Adresse e-mail</label>
            <div class="pmb-control">
              <pmb-icon name="mail" />
              <input id="email" type="email" class="pmb-input" formControlName="email"
                     placeholder="nom@exemple.com" autocomplete="email" required />
            </div>
          </div>
          <div class="pmb-field">
            <label class="pmb-label" for="password">Mot de passe</label>
            <div class="pmb-control">
              <pmb-icon name="lock" />
              <input id="password" type="password" class="pmb-input" formControlName="password"
                     placeholder="••••••••" autocomplete="current-password" required />
            </div>
          </div>
          <button type="submit" class="pmb-btn pmb-btn-primary pmb-btn-block" [disabled]="loading()">
            {{ loading() ? 'Connexion…' : 'Se connecter' }}
          </button>
        </form>

        <p class="pmb-auth-foot">
          Pas encore de compte ?
          <a routerLink="/inscription" class="pmb-link">Créer un compte</a>
        </p>

        @if (auth.demoMode()) {
          <div class="pmb-demo">
            <p>Découvrir l’application avec un compte de démonstration :</p>
            <div class="pmb-demo-buttons">
              @for (account of demoAccounts; track account.email) {
                <button type="button" class="pmb-btn pmb-btn-ghost pmb-btn-sm" [disabled]="loading()"
                        (click)="loginAs(account.email)">
                  {{ account.name }}
                </button>
              }
            </div>
          </div>
        }
      </section>
    </main>
  `,
})
export class LoginPage {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** Paramètres d'URL (liés automatiquement grâce à withComponentInputBinding). */
  readonly retour = input<string>();
  readonly expiree = input<string>();

  protected readonly demoAccounts = DEMO_ACCOUNTS;
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.error.set('Saisissez votre email et votre mot de passe.');
      return;
    }
    const { email, password } = this.form.getRawValue();
    this.login(email, password);
  }

  protected loginAs(email: string): void {
    this.form.setValue({ email, password: DEMO_PASSWORD });
    this.login(email, DEMO_PASSWORD);
  }

  private login(email: string, password: string): void {
    this.loading.set(true);
    this.error.set(null);
    this.auth.login(email, password).subscribe({
      next: () => void this.router.navigateByUrl(this.safeReturnUrl()),
      error: (err: unknown) => {
        this.loading.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }

  /** Retour vers la page demandée, uniquement si c'est une page interne (pas de redirection ouverte). */
  private safeReturnUrl(): string {
    const target = this.retour();
    return target && target.startsWith('/') && !target.startsWith('//') ? target : '/transferer';
  }
}
