import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ApiService } from '../../core/api.service';
import { LoanSummary, LoansOverview } from '../../core/models';
import { Icon } from '../../shared/icon';
import { ROLE_LABELS, STATUS_LABELS, STATUS_TONES, initials } from '../../shared/labels';

type Tab = 'todo' | 'active' | 'closed';

@Component({
  selector: 'pmb-loans-page',
  imports: [RouterLink, CurrencyPipe, DatePipe, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pmb-head-row">
      <div class="pmb-page-head">
        <h1>Prêts entre amis</h1>
        <p>Prêtez ou empruntez sans gêne : un échéancier clair, des remboursements automatiques.</p>
      </div>
      <a routerLink="/prets/nouveau" class="pmb-btn pmb-btn-primary"><pmb-icon name="plus" />Nouveau prêt</a>
    </div>

    @if (overview(); as data) {
      <div class="pmb-stats">
        <section class="pmb-card pmb-stat">
          <span class="pmb-stat-label"><pmb-icon name="wallet" />On me doit</span>
          <p class="pmb-stat-value">{{ data.toReceive | currency }}</p>
        </section>
        <section class="pmb-card pmb-stat">
          <span class="pmb-stat-label"><pmb-icon name="loan" />Je dois</span>
          <p class="pmb-stat-value">{{ data.toRepay | currency }}</p>
        </section>
        <section class="pmb-card pmb-stat">
          <span class="pmb-stat-label"><pmb-icon name="inbox" />À traiter</span>
          <p class="pmb-stat-value">{{ data.awaitingMyAnswer }}</p>
        </section>
      </div>

      <section class="pmb-card">
        <div class="pmb-tabs" role="tablist" aria-label="Filtrer les prêts">
          @for (t of tabs; track t.id) {
            <button type="button" role="tab" class="pmb-tab" [attr.aria-selected]="tab() === t.id" (click)="tab.set(t.id)">
              {{ t.label }} ({{ count(t.id) }})
            </button>
          }
        </div>

        @if (visible().length === 0) {
          <div class="pmb-empty">
            <span class="pmb-empty-icon"><pmb-icon name="loan" /></span>
            <strong>Rien ici pour l’instant</strong>
            @if (tab() === 'todo') { Les propositions en attente apparaîtront ici. }
            @else if (tab() === 'active') { Proposez un prêt à une relation pour commencer. }
            @else { Les prêts remboursés, refusés ou annulés apparaîtront ici. }
          </div>
        } @else {
          <ul class="pmb-loan-list">
            @for (loan of visible(); track loan.id) {
              <li>
                <a class="pmb-loan-item" [routerLink]="['/prets', loan.id]">
                  <span class="pmb-avatar">{{ initials(loan.counterpartName) }}</span>
                  <span class="pmb-loan-main">
                    <span class="pmb-loan-title">{{ loan.purpose }}</span>
                    <span class="pmb-loan-meta">
                      <span>{{ roleLabels[loan.myRole] }} · {{ loan.counterpartName }}</span>
                      <span class="pmb-badge pmb-badge-{{ statusTones[loan.status] }}">{{ statusLabels[loan.status] }}</span>
                      @if (loan.awaitingMyAnswer) { <span class="pmb-badge pmb-badge-warning">Votre réponse est attendue</span> }
                      @if (loan.late) { <span class="pmb-badge pmb-badge-danger">Échéance en retard</span> }
                    </span>
                    @if (loan.status === 'ACTIVE') {
                      <span class="pmb-progress" role="progressbar" [attr.aria-valuenow]="loan.paidCount"
                            aria-valuemin="0" [attr.aria-valuemax]="loan.installmentCount"
                            [attr.aria-label]="loan.paidCount + ' échéance(s) payée(s) sur ' + loan.installmentCount">
                        <span [style.width.%]="(loan.paidCount / loan.installmentCount) * 100"></span>
                      </span>
                    }
                  </span>
                  <span class="pmb-loan-amount">
                    <strong>{{ loan.principal | currency }}</strong>
                    @if (loan.status === 'ACTIVE' && loan.nextDueDate) {
                      <span>Prochaine : {{ loan.nextDueAmount | currency }} le {{ loan.nextDueDate | date: 'd MMM' }}</span>
                    } @else {
                      <span>{{ loan.installmentCount }} échéance{{ loan.installmentCount > 1 ? 's' : '' }}</span>
                    }
                  </span>
                </a>
              </li>
            }
          </ul>
        }
      </section>
    } @else {
      <div class="pmb-card pmb-stack" aria-busy="true">
        <div class="pmb-skeleton"></div><div class="pmb-skeleton"></div><div class="pmb-skeleton"></div>
      </div>
    }
  `,
})
export class LoansPage implements OnInit {
  private readonly api = inject(ApiService);

  protected readonly initials = initials;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly statusTones = STATUS_TONES;
  protected readonly tabs: { id: Tab; label: string }[] = [
    { id: 'active', label: 'En cours' },
    { id: 'todo', label: 'Propositions' },
    { id: 'closed', label: 'Terminés' },
  ];

  protected readonly overview = signal<LoansOverview | null>(null);
  protected readonly tab = signal<Tab>('active');
  protected readonly visible = computed(() => this.filter(this.tab()));

  ngOnInit(): void {
    this.api.loans().subscribe((data) => {
      this.overview.set(data);
      // S'il y a des propositions à traiter, on les montre en premier
      if (data.awaitingMyAnswer > 0) {
        this.tab.set('todo');
      }
    });
  }

  protected count(tab: Tab): number {
    return this.filter(tab).length;
  }

  private filter(tab: Tab): LoanSummary[] {
    const loans = this.overview()?.loans ?? [];
    switch (tab) {
      case 'todo':
        return loans.filter((l) => l.status === 'PROPOSED');
      case 'active':
        return loans.filter((l) => l.status === 'ACTIVE');
      default:
        return loans.filter((l) => l.status !== 'PROPOSED' && l.status !== 'ACTIVE');
    }
  }
}
