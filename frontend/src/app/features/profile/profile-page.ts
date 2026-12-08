import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { ApiService } from '../../core/api.service';
import { errorMessage, fieldErrors } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { ToastService } from '../../core/toast.service';
import { Icon } from '../../shared/icon';
import { initials } from '../../shared/labels';

@Component({
  selector: 'pmb-profile-page',
  imports: [ReactiveFormsModule, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pmb-page-head">
      <h1>Profil</h1>
      <p>Modifiez vos informations personnelles.</p>
    </div>

    <section class="pmb-card">
      <div class="pmb-profile-head">
        <span class="pmb-avatar">{{ initials(auth.account()?.username ?? '') }}</span>
        <div>
          <h2 class="pmb-card-title">{{ auth.account()?.username }}</h2>
          <p class="pmb-card-sub">{{ auth.account()?.email }}</p>
        </div>
      </div>

      @if (error()) {
        <div class="pmb-alert pmb-alert-error" role="alert"><pmb-icon name="alert" /><p>{{ error() }}</p></div>
      }

      <form [formGroup]="form" (ngSubmit)="save()" novalidate>
        <dl>
          <div class="pmb-kv">
            <dt><label for="username">Nom d’utilisateur</label></dt>
            <dd>
              <input id="username" class="pmb-input" formControlName="username" maxlength="30" autocomplete="name" />
              @if (serverErrors()['username']; as text) { <p class="pmb-field-errors">{{ text }}</p> }
            </dd>
          </div>
          <div class="pmb-kv">
            <dt><label for="email">Adresse e-mail</label></dt>
            <dd>
              <input id="email" type="email" class="pmb-input" formControlName="email" autocomplete="email" />
              @if (serverErrors()['email']; as text) { <p class="pmb-field-errors">{{ text }}</p> }
            </dd>
          </div>
          <div class="pmb-kv">
            <dt><label for="newPassword">Nouveau mot de passe</label></dt>
            <dd>
              <input id="newPassword" type="password" class="pmb-input" formControlName="newPassword"
                     placeholder="Laisser vide pour ne pas changer" autocomplete="new-password" maxlength="64" />
              @if (serverErrors()['newPassword']; as text) { <p class="pmb-field-errors">{{ text }}</p> }
            </dd>
          </div>
          @if (sensitiveChange()) {
            <div class="pmb-kv">
              <dt><label for="currentPassword">Mot de passe actuel</label></dt>
              <dd>
                <input id="currentPassword" type="password" class="pmb-input" formControlName="currentPassword"
                       autocomplete="current-password" />
                <p class="pmb-hint">Requis pour changer d’e-mail ou de mot de passe : cela protège votre compte
                  si quelqu’un utilise votre session.</p>
              </dd>
            </div>
          }
        </dl>
        <div class="pmb-actions">
          <button type="button" class="pmb-btn pmb-btn-ghost" (click)="resetForm()" [disabled]="busy()">Annuler</button>
          <button type="submit" class="pmb-btn pmb-btn-primary" [disabled]="busy()">Enregistrer</button>
        </div>
      </form>
    </section>
  `,
})
export class ProfilePage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly toasts = inject(ToastService);

  protected readonly initials = initials;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected readonly form = inject(NonNullableFormBuilder).group({
    username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(30)]],
    email: ['', [Validators.required, Validators.email]],
    newPassword: [''],
    currentPassword: [''],
  });

  private readonly values = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  /** Le champ "mot de passe actuel" n'apparaît que lorsqu'il est nécessaire. */
  protected readonly sensitiveChange = computed(() => {
    const value = this.values();
    const account = this.auth.account();
    return !!account && ((value.email ?? '').trim().toLowerCase() !== account.email || !!value.newPassword);
  });

  ngOnInit(): void {
    this.resetForm();
  }

  protected resetForm(): void {
    const account = this.auth.account();
    this.form.reset({ username: account?.username ?? '', email: account?.email ?? '', newPassword: '', currentPassword: '' });
    this.error.set(null);
    this.serverErrors.set({});
  }

  protected save(): void {
    this.error.set(null);
    this.serverErrors.set({});
    if (this.form.invalid) {
      this.error.set('Vérifiez le nom d’utilisateur (3 à 30 caractères) et l’adresse e-mail.');
      return;
    }
    const value = this.form.getRawValue();
    this.busy.set(true);
    this.api
      .updateProfile({
        username: value.username.trim(),
        email: value.email.trim(),
        currentPassword: value.currentPassword || null,
        newPassword: value.newPassword || null,
      })
      .subscribe({
        next: (account) => {
          this.auth.setAccount(account);
          this.resetForm();
          this.toasts.success('Profil mis à jour.');
          this.busy.set(false);
        },
        error: (err: unknown) => {
          this.serverErrors.set(fieldErrors(err));
          this.error.set(errorMessage(err));
          this.busy.set(false);
        },
      });
  }
}
