import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/api-error';
import { Connection } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Icon } from '../../shared/icon';
import { initials } from '../../shared/labels';

@Component({
  selector: 'pmb-connections-page',
  imports: [ReactiveFormsModule, RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pmb-page-head">
      <h1>Relations</h1>
      <p>Ajoutez vos amis grâce à leur adresse e-mail pour leur envoyer de l’argent ou leur proposer un prêt.</p>
    </div>

    <section class="pmb-card" aria-labelledby="ajout-titre">
      <h2 id="ajout-titre" class="pmb-sr-only">Ajouter une relation</h2>
      <form class="pmb-inline-form" [formGroup]="form" (ngSubmit)="add()">
        <div class="pmb-field">
          <label class="pmb-label" for="email">Adresse e-mail de votre ami</label>
          <div class="pmb-control">
            <pmb-icon name="mail" />
            <input id="email" type="email" class="pmb-input" formControlName="email"
                   placeholder="nom@exemple.com" autocomplete="off" />
          </div>
        </div>
        <button type="submit" class="pmb-btn pmb-btn-primary" [disabled]="busy()">
          <pmb-icon name="user-plus" />Ajouter
        </button>
      </form>
      @if (error()) {
        <div class="pmb-alert pmb-alert-error" role="alert" style="margin-top: 16px">
          <pmb-icon name="alert" /><p>{{ error() }}</p>
        </div>
      }
    </section>

    <section class="pmb-card" aria-labelledby="liste-titre">
      <div class="pmb-card-head">
        <h2 id="liste-titre" class="pmb-card-title">Mes relations ({{ connections().length }})</h2>
      </div>
      @if (connections().length === 0) {
        <div class="pmb-empty">
          <span class="pmb-empty-icon"><pmb-icon name="users" /></span>
          <strong>Aucune relation</strong>
          Les personnes ajoutées apparaîtront ici.
        </div>
      } @else {
        <table class="pmb-table">
          <thead>
            <tr><th scope="col">Nom</th><th scope="col">E-mail</th><th scope="col" class="num">Actions</th></tr>
          </thead>
          <tbody>
            @for (friend of connections(); track friend.id) {
              <tr>
                <td><span class="pmb-who"><span class="pmb-avatar">{{ initials(friend.username) }}</span>{{ friend.username }}</span></td>
                <td class="pmb-desc">{{ friend.email }}</td>
                <td>
                  <span class="pmb-inline-actions">
                    <a class="pmb-btn pmb-btn-ghost pmb-btn-sm" routerLink="/transferer" [queryParams]="{ a: friend.email }">
                      <pmb-icon name="send" />Payer
                    </a>
                    <a class="pmb-btn pmb-btn-ghost pmb-btn-sm" routerLink="/prets/nouveau" [queryParams]="{ a: friend.email }">
                      <pmb-icon name="loan" />Prêt
                    </a>
                  </span>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class ConnectionsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly toasts = inject(ToastService);

  protected readonly initials = initials;
  protected readonly connections = signal<Connection[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
  });

  ngOnInit(): void {
    this.api.connections().subscribe((list) => this.connections.set(list));
  }

  protected add(): void {
    this.error.set(null);
    if (this.form.invalid) {
      this.error.set('Saisissez une adresse e-mail valide.');
      return;
    }
    this.busy.set(true);
    this.api.addConnection(this.form.getRawValue().email.trim()).subscribe({
      next: (friend) => {
        this.connections.update((list) =>
          [...list, friend].sort((a, b) => a.username.localeCompare(b.username, 'fr')),
        );
        this.form.reset();
        this.toasts.success(`${friend.username} a été ajouté(e) à vos relations.`);
        this.busy.set(false);
      },
      error: (err: unknown) => {
        this.error.set(errorMessage(err));
        this.busy.set(false);
      },
    });
  }
}
