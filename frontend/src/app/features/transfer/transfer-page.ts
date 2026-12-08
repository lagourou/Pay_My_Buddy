import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { Connection, Page, Transaction } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Icon } from '../../shared/icon';
import { KIND_LABELS, initials, paymentFee } from '../../shared/labels';

@Component({
  selector: 'pmb-transfer-page',
  imports: [ReactiveFormsModule, RouterLink, CurrencyPipe, DatePipe, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pmb-page-head">
      <h1>Bonjour {{ auth.firstName() }}</h1>
      <p>Envoyez de l’argent à vos relations en quelques secondes.</p>
    </div>

    <section class="pmb-card pmb-balance" aria-labelledby="solde-titre">
      <div>
        <p id="solde-titre" class="pmb-card-sub">Mon solde</p>
        <p class="pmb-balance-amount">{{ auth.account()?.balance ?? 0 | currency }}</p>
      </div>
      <form class="pmb-deposit" [formGroup]="depositForm" (ngSubmit)="deposit()">
        <div class="pmb-field">
          <label class="pmb-label" for="depositAmount">Ajouter de l’argent</label>
          <div class="pmb-amount">
            <input id="depositAmount" type="number" class="pmb-input" formControlName="amount"
                   min="0.01" max="1000" step="0.01" placeholder="Max 1000" />
          </div>
        </div>
        <button type="submit" class="pmb-btn pmb-btn-accent" [disabled]="busy()">
          <pmb-icon name="wallet" />Déposer
        </button>
      </form>
    </section>

    <section class="pmb-card" aria-labelledby="payer-titre">
      <div class="pmb-card-head">
        <h2 id="payer-titre" class="pmb-card-title">Envoyer de l’argent</h2>
      </div>
      @if (connections().length === 0) {
        <div class="pmb-empty">
          <span class="pmb-empty-icon"><pmb-icon name="users" /></span>
          <strong>Aucune relation pour l’instant</strong>
          <p>Ajoutez l’email d’un ami pour pouvoir lui envoyer de l’argent.</p>
          <a routerLink="/relations" class="pmb-btn pmb-btn-primary pmb-btn-sm">
            <pmb-icon name="user-plus" />Ajouter une relation
          </a>
        </div>
      } @else {
        <form class="pmb-transfer" [formGroup]="payForm" (ngSubmit)="pay()">
          <div class="pmb-field">
            <label class="pmb-label" for="email">Relation</label>
            <select id="email" class="pmb-select" formControlName="email">
              <option value="" disabled>Sélectionner une relation</option>
              @for (friend of connections(); track friend.id) {
                <option [value]="friend.email">{{ friend.username }}</option>
              }
            </select>
          </div>
          <div class="pmb-field">
            <label class="pmb-label" for="description">Description</label>
            <input id="description" type="text" class="pmb-input" formControlName="description"
                   placeholder="ex. Restaurant de vendredi" maxlength="140" />
          </div>
          <div class="pmb-field">
            <label class="pmb-label" for="amount">Montant</label>
            <div class="pmb-amount">
              <input id="amount" type="number" class="pmb-input" formControlName="amount"
                     min="0.01" step="0.01" placeholder="0,00" />
            </div>
          </div>
          <button type="submit" class="pmb-btn pmb-btn-primary" [disabled]="busy()">
            <pmb-icon name="send" />Payer
          </button>
          @if (fee() > 0) {
            <p class="pmb-fee">
              Frais de service (0,5 %) : {{ fee() | currency }} · Total débité :
              <strong>{{ total() | currency }}</strong>
            </p>
          }
        </form>
      }
    </section>

    <section class="pmb-card" aria-labelledby="historique-titre">
      <div class="pmb-card-head">
        <h2 id="historique-titre" class="pmb-card-title">Mes transactions</h2>
      </div>
      @if (history(); as page) {
        @if (page.totalElements === 0) {
          <div class="pmb-empty">
            <span class="pmb-empty-icon"><pmb-icon name="inbox" /></span>
            <strong>Aucune transaction</strong>
            Vos paiements et remboursements apparaîtront ici.
          </div>
        } @else {
          <table class="pmb-table">
            <thead>
              <tr>
                <th scope="col">Relation</th>
                <th scope="col">Description</th>
                <th scope="col" class="num">Montant</th>
              </tr>
            </thead>
            <tbody>
              @for (t of page.content; track t.id) {
                <tr>
                  <td>
                    <span class="pmb-who">
                      <span class="pmb-avatar">{{ initials(t.counterpartName) }}</span>
                      <span>
                        {{ t.counterpartName }}
                        <span class="pmb-note">{{ t.createdAt | date: 'd MMM y, HH:mm' }}</span>
                      </span>
                    </span>
                  </td>
                  <td class="pmb-desc">
                    @if (t.kind !== 'PAYMENT') {
                      <a class="pmb-badge pmb-badge-info" [routerLink]="['/prets', t.loanId]">{{ kindLabels[t.kind] }}</a>
                    }
                    {{ t.description }}
                  </td>
                  <td class="num" [class.debit]="t.direction === 'SENT'" [class.credit]="t.direction === 'RECEIVED'">
                    {{ t.direction === 'SENT' ? '−' : '+' }}{{ t.amount | currency }}
                    @if (t.fee > 0) { <span class="pmb-note">frais {{ t.fee | currency }}</span> }
                  </td>
                </tr>
              }
            </tbody>
          </table>
          @if (page.totalPages > 1) {
            <nav class="pmb-pager" aria-label="Pages de l’historique">
              <span>Page {{ page.page + 1 }} sur {{ page.totalPages }}</span>
              <span class="pmb-pager-buttons">
                <button type="button" class="pmb-btn pmb-btn-ghost pmb-btn-sm" [disabled]="page.page === 0"
                        (click)="loadHistory(page.page - 1)" aria-label="Page précédente">
                  <pmb-icon name="chevron-left" />
                </button>
                <button type="button" class="pmb-btn pmb-btn-ghost pmb-btn-sm"
                        [disabled]="page.page + 1 >= page.totalPages"
                        (click)="loadHistory(page.page + 1)" aria-label="Page suivante">
                  <pmb-icon name="chevron-right" />
                </button>
              </span>
            </nav>
          }
        }
      } @else {
        <div class="pmb-stack" aria-busy="true">
          <div class="pmb-skeleton"></div>
          <div class="pmb-skeleton"></div>
          <div class="pmb-skeleton"></div>
        </div>
      }
    </section>
  `,
})
export class TransferPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly toasts = inject(ToastService);
  private readonly fb = inject(NonNullableFormBuilder);

  /** ?a=email : relation présélectionnée (lien "Payer" de la page Relations). */
  readonly a = input<string>();

  protected readonly kindLabels = KIND_LABELS;
  protected readonly initials = initials;
  protected readonly connections = signal<Connection[]>([]);
  protected readonly history = signal<Page<Transaction> | null>(null);
  protected readonly busy = signal(false);

  protected readonly depositForm = this.fb.group({
    amount: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.01), Validators.max(1000)]),
  });

  protected readonly payForm = this.fb.group({
    email: ['', Validators.required],
    description: ['', [Validators.required, Validators.maxLength(140)]],
    amount: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.01)]),
  });

  /** Montant saisi, sous forme de signal pour l'aperçu des frais. */
  private readonly amount = toSignal(this.payForm.controls.amount.valueChanges, { initialValue: null });
  protected readonly fee = computed(() => {
    const value = this.amount();
    return value && value > 0 ? paymentFee(value) : 0;
  });
  protected readonly total = computed(() => (this.amount() ?? 0) + this.fee());

  ngOnInit(): void {
    this.api.connections().subscribe((list) => {
      this.connections.set(list);
      const preset = this.a();
      if (preset && list.some((c) => c.email === preset)) {
        this.payForm.controls.email.setValue(preset);
      }
    });
    this.loadHistory(0);
    this.auth.refreshAccount();
  }

  protected loadHistory(page: number): void {
    this.api.transactions(page).subscribe((result) => this.history.set(result));
  }

  protected deposit(): void {
    const amount = this.depositForm.controls.amount.value;
    if (this.depositForm.invalid || amount === null) {
      this.toasts.error('Le dépôt doit être compris entre 0,01 € et 1000 €.');
      return;
    }
    this.busy.set(true);
    this.api.deposit(amount).subscribe({
      next: (account) => {
        this.auth.setAccount(account);
        this.depositForm.reset();
        this.toasts.success('Dépôt effectué.');
        this.busy.set(false);
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  protected pay(): void {
    const { email, description, amount } = this.payForm.getRawValue();
    if (this.payForm.invalid || amount === null) {
      this.toasts.error('Choisissez une relation, une description et un montant.');
      return;
    }
    this.busy.set(true);
    this.api.pay(email, description.trim(), amount).subscribe({
      next: (transaction) => {
        this.toasts.success(`Paiement de ${amount.toFixed(2).replace('.', ',')} € envoyé à ${transaction.counterpartName}.`);
        this.payForm.reset({ email: '', description: '', amount: null });
        this.auth.refreshAccount();
        this.loadHistory(0);
        this.busy.set(false);
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  private fail(err: unknown): void {
    this.busy.set(false);
    this.toasts.error(errorMessage(err));
  }
}
