import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { errorMessage, fieldErrors } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { ToastService } from '../../core/toast.service';
import { Icon } from '../../shared/icon';

@Component({
  selector: 'pmb-register-page',
  imports: [ReactiveFormsModule, RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="pmb-auth">
      <section class="pmb-card pmb-auth-card">
        <div class="pmb-auth-head">
          <span class="pmb-logo pmb-logo-lg">
            <span class="pmb-logo-mark"><pmb-icon name="logo" /></span>Pay My Buddy
          </span>
          <h1>Créer un compte</h1>
          <p>Payez vos amis et prêtez-vous de l’argent, sans gêne.</p>
        </div>

        @if (error()) {
          <div class="pmb-alert pmb-alert-error" role="alert">
            <pmb-icon name="alert" />
            <p>{{ error() }}</p>
          </div>
        }

        <form class="pmb-auth-form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="pmb-field" [class.pmb-field-error]="message('username')">
            <label class="pmb-label" for="username">Nom d’utilisateur</label>
            <div class="pmb-control">
              <pmb-icon name="at" />
              <input id="username" type="text" class="pmb-input" formControlName="username"
                     placeholder="ex. Alice Martin" autocomplete="name" maxlength="30" />
            </div>
            @if (message('username'); as text) { <p class="pmb-hint">{{ text }}</p> }
          </div>
          <div class="pmb-field" [class.pmb-field-error]="message('email')">
            <label class="pmb-label" for="email">Adresse e-mail</label>
            <div class="pmb-control">
              <pmb-icon name="mail" />
              <input id="email" type="email" class="pmb-input" formControlName="email"
                     placeholder="nom@exemple.com" autocomplete="email" />
            </div>
            @if (message('email'); as text) { <p class="pmb-hint">{{ text }}</p> }
          </div>
          <div class="pmb-field" [class.pmb-field-error]="message('password')">
            <label class="pmb-label" for="password">Mot de passe</label>
            <div class="pmb-control">
              <pmb-icon name="lock" />
              <input id="password" type="password" class="pmb-input" formControlName="password"
                     placeholder="8 caractères minimum" autocomplete="new-password" maxlength="64" />
            </div>
            @if (message('password'); as text) { <p class="pmb-hint">{{ text }}</p> }
          </div>
          <button type="submit" class="pmb-btn pmb-btn-primary pmb-btn-block" [disabled]="loading()">
            {{ loading() ? 'Création du compte…' : 'S’inscrire' }}
          </button>
        </form>

        <p class="pmb-auth-foot">
          Déjà inscrit ?
          <a routerLink="/connexion" class="pmb-link">Connectez-vous</a>
        </p>
      </section>
    </main>
  `,
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);

  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  /** Erreurs renvoyées par le serveur pour chaque champ. */
  private readonly serverErrors = signal<Record<string, string>>({});
  /** Les messages s'affichent après la 1re tentative d'envoi (pas pendant la saisie). */
  private readonly submitted = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(30)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(64)]],
  });

  private readonly clientMessages: Record<string, string> = {
    username: 'Le nom d’utilisateur doit contenir entre 3 et 30 caractères.',
    email: 'Saisissez une adresse e-mail valide.',
    password: 'Le mot de passe doit contenir entre 8 et 64 caractères.',
  };

  protected message(field: 'username' | 'email' | 'password'): string | null {
    const server = this.serverErrors()[field];
    if (server) {
      return server;
    }
    return this.submitted() && this.form.controls[field].invalid ? this.clientMessages[field] : null;
  }

  protected submit(): void {
    this.submitted.set(true);
    this.serverErrors.set({});
    this.error.set(null);
    if (this.form.invalid) {
      return;
    }
    const { username, email, password } = this.form.getRawValue();
    this.loading.set(true);
    this.auth.register(username.trim(), email.trim(), password).subscribe({
      next: (account) => {
        this.toasts.success(`Bienvenue ${account.username} ! Votre compte est prêt.`);
        void this.router.navigate(['/transferer']);
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.serverErrors.set(fieldErrors(err));
        this.error.set(errorMessage(err));
      },
    });
  }
}
