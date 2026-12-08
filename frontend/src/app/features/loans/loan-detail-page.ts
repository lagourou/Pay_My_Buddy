import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';

import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/api-error';
import { AuthService } from '../../core/auth.service';
import { Installment, LoanDetail } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Icon } from '../../shared/icon';
import { ROLE_LABELS, STATUS_LABELS, STATUS_TONES, addDays, isoDate, parseIsoDate } from '../../shared/labels';

/** Action en attente de confirmation (celles qui déplacent de l'argent ou sont définitives). */
type PendingAction = 'accept' | 'decline' | 'cancel' | 'repay' | null;

@Component({
  selector: 'pmb-loan-detail-page',
  imports: [RouterLink, CurrencyPipe, DatePipe, FormsModule, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a routerLink="/prets" class="pmb-back"><pmb-icon name="arrow-left" />Mes prêts</a>

    @if (loan(); as l) {
      <div class="pmb-head-row">
        <div class="pmb-page-head">
          <h1>{{ l.purpose }}</h1>
          <p>
            {{ l.myRole === 'LENDER' ? 'Prêt à' : 'Emprunt auprès de' }} <strong>{{ l.counterpartName }}</strong>
            · {{ roleLabels[l.myRole] }}
            · {{ l.installmentCount }} échéance{{ l.installmentCount > 1 ? 's' : '' }} {{ l.frequency === 'WEEKLY' ? 'hebdomadaires' : 'mensuelles' }}
          </p>
        </div>
        <span class="pmb-badge pmb-badge-{{ statusTones[l.status] }}">{{ statusLabels[l.status] }}</span>
      </div>

      <div class="pmb-layout-2">
        <div class="pmb-stack" style="padding: 0">
          <section class="pmb-card" aria-labelledby="montants-titre">
            <h2 id="montants-titre" class="pmb-sr-only">Montants</h2>
            <dl class="pmb-amounts">
              <div><dt>Montant prêté</dt><dd>{{ l.principal | currency }}</dd></div>
              <div><dt>Déjà remboursé</dt><dd>{{ l.repaid | currency }}</dd></div>
              <div><dt>Reste dû</dt><dd>{{ l.remaining | currency }}</dd></div>
            </dl>
            @if (l.status === 'ACTIVE' || l.status === 'COMPLETED') {
              <div class="pmb-progress" role="progressbar" aria-valuemin="0" aria-valuemax="100" [attr.aria-valuenow]="progress()"
                   [attr.aria-label]="progress() + ' % remboursé'">
                <span [style.width.%]="progress()"></span>
              </div>
            }

            @if (statusMessage(); as message) {
              <p class="pmb-note" style="margin-top: 16px">{{ message }}</p>
            }

            @if (pending(); as action) {
              <div class="pmb-confirm" style="margin-top: 16px" role="alertdialog" aria-labelledby="confirm-text">
                <p id="confirm-text">{{ confirmText(action, l) }}</p>
                <div class="pmb-action-bar">
                  <button type="button" class="pmb-btn pmb-btn-primary pmb-btn-sm" [disabled]="busy()" (click)="run(action)">Confirmer</button>
                  <button type="button" class="pmb-btn pmb-btn-ghost pmb-btn-sm" [disabled]="busy()" (click)="pending.set(null)">Retour</button>
                </div>
              </div>
            } @else if (hasActions()) {
              <div class="pmb-action-bar" style="margin-top: 16px">
                @if (l.actions.accept) {
                  <button type="button" class="pmb-btn pmb-btn-primary" (click)="pending.set('accept')"><pmb-icon name="check" />Accepter</button>
                }
                @if (l.actions.decline) {
                  <button type="button" class="pmb-btn pmb-btn-danger" (click)="pending.set('decline')"><pmb-icon name="x" />Refuser</button>
                }
                @if (l.actions.cancel) {
                  <button type="button" class="pmb-btn pmb-btn-danger" (click)="pending.set('cancel')"><pmb-icon name="x" />Annuler la proposition</button>
                }
                @if (l.actions.repayNext) {
                  <button type="button" class="pmb-btn pmb-btn-primary" (click)="pending.set('repay')"><pmb-icon name="wallet" />Rembourser la prochaine échéance</button>
                }
                @if (l.actions.acknowledgement) {
                  <a class="pmb-btn pmb-btn-ghost" [routerLink]="['/prets', l.id, 'reconnaissance']"><pmb-icon name="file" />Reconnaissance de dette</a>
                }
                @if (l.status === 'ACTIVE') {
                  <a class="pmb-btn pmb-btn-ghost" [href]="calendarUrl()" download><pmb-icon name="calendar" />Ajouter à mon agenda</a>
                }
              </div>
            }
          </section>

          <section class="pmb-card" aria-labelledby="echeances-titre">
            <div class="pmb-card-head">
              <h2 id="echeances-titre" class="pmb-card-title">{{ l.status === 'PROPOSED' ? 'Échéancier proposé' : 'Échéances' }}</h2>
            </div>
            @if (l.status === 'PROPOSED') {
              <table class="pmb-table">
                <thead><tr><th scope="col">N°</th><th scope="col">Date</th><th scope="col" class="num">Montant</th></tr></thead>
                <tbody>
                  @for (line of l.plannedSchedule; track line.number) {
                    <tr><td>{{ line.number }}</td><td>{{ line.dueDate | date: 'EEE d MMM y' }}</td><td class="num">{{ line.amount | currency }}</td></tr>
                  }
                </tbody>
              </table>
            } @else if (l.installments.length === 0) {
              <p class="pmb-note">Aucune échéance : la proposition n’a pas été acceptée.</p>
            } @else {
              <table class="pmb-table">
                <thead><tr><th scope="col">N°</th><th scope="col">Date</th><th scope="col">État</th><th scope="col" class="num">Montant</th></tr></thead>
                <tbody>
                  @for (i of l.installments; track i.number) {
                    <tr>
                      <td>{{ i.number }}</td>
                      <td>
                        {{ i.dueDate | date: 'd MMM y' }}
                        @if (i.postponed) { <span class="pmb-note">reportée (initialement le {{ i.originalDueDate | date: 'd MMM' }})</span> }
                      </td>
                      <td>
                        @switch (i.state) {
                          @case ('PAID') { <span class="pmb-badge pmb-badge-success">Payée le {{ i.paidAt | date: 'd MMM' }}</span> }
                          @case ('LATE') { <span class="pmb-badge pmb-badge-danger">En retard</span> }
                          @default { <span class="pmb-badge">À venir</span> }
                        }
                        @if (i.postponeRequestedDate) {
                          <span class="pmb-badge pmb-badge-warning">Report demandé au {{ i.postponeRequestedDate | date: 'd MMM' }}</span>
                        }
                      </td>
                      <td class="num">{{ i.amount | currency }}</td>
                    </tr>
                    @if (i.canAnswerPostponement || (i.canRequestPostponement && postponing() === i.number)) {
                      <tr>
                        <td colspan="4">
                          <div class="pmb-inline-actions">
                            @if (i.canAnswerPostponement) {
                              <span class="pmb-note">{{ l.counterpartName }} demande à repousser cette échéance au {{ i.postponeRequestedDate | date: 'EEEE d MMMM' }}.</span>
                              <button type="button" class="pmb-btn pmb-btn-primary pmb-btn-sm" [disabled]="busy()" (click)="answer(i, true)">Accepter le report</button>
                              <button type="button" class="pmb-btn pmb-btn-danger pmb-btn-sm" [disabled]="busy()" (click)="answer(i, false)">Refuser</button>
                            } @else {
                              <label class="pmb-note" [for]="'report-' + i.number">Nouvelle date (30 jours max)</label>
                              <input type="date" class="pmb-input" [id]="'report-' + i.number" [(ngModel)]="postponeDate"
                                     [min]="minPostpone(i)" [max]="maxPostpone(i)" />
                              <button type="button" class="pmb-btn pmb-btn-primary pmb-btn-sm" [disabled]="busy() || !postponeDate" (click)="requestPostponement(i)">Envoyer la demande</button>
                              <button type="button" class="pmb-btn pmb-btn-ghost pmb-btn-sm" (click)="postponing.set(null)">Annuler</button>
                            }
                          </div>
                        </td>
                      </tr>
                    }
                  }
                </tbody>
              </table>
              @if (nextPostponable(); as next) {
                @if (postponing() === null) {
                  <button type="button" class="pmb-btn pmb-btn-ghost pmb-btn-sm" style="margin-top: 16px" (click)="startPostponement(next)">
                    <pmb-icon name="clock" />Demander un report de l’échéance n° {{ next.number }}
                  </button>
                }
              }
            }
          </section>
        </div>

        <aside class="pmb-stack" style="padding: 0">
          <section class="pmb-card" aria-labelledby="fiabilite-titre">
            <h2 id="fiabilite-titre" class="pmb-card-title" style="margin-bottom: 12px">
              Fiabilité {{ l.myRole === 'BORROWER' ? 'de mes remboursements' : 'de ' + l.counterpartName }}
            </h2>
            @if (l.borrowerReliability.percent !== null) {
              <div class="pmb-reliability">
                <pmb-icon name="shield" />
                <div>
                  <strong>{{ l.borrowerReliability.percent }} %</strong>
                  <span class="pmb-note">des échéances payées à temps ({{ l.borrowerReliability.onTime }} sur {{ l.borrowerReliability.total }})</span>
                </div>
              </div>
            } @else {
              <p class="pmb-note">Pas encore d’historique de remboursement. Le score apparaîtra après les premières échéances.</p>
            }
          </section>
          <section class="pmb-card">
            <ul class="pmb-explain">
              <li><pmb-icon name="calendar" />Proposé le {{ l.createdAt | date: 'd MMMM y' }}</li>
              @if (l.respondedAt) {
                <li><pmb-icon name="check" />{{ l.status === 'ACTIVE' || l.status === 'COMPLETED' ? 'Accepté' : 'Clôturé' }} le {{ l.respondedAt | date: 'd MMMM y' }}</li>
              }
              @if (l.completedAt) { <li><pmb-icon name="shield" />Entièrement remboursé le {{ l.completedAt | date: 'd MMMM y' }}</li> }
              <li><pmb-icon name="mail" />{{ l.counterpartEmail }}</li>
            </ul>
          </section>
        </aside>
      </div>
    } @else if (notFound()) {
      <div class="pmb-card pmb-empty">
        <span class="pmb-empty-icon"><pmb-icon name="alert" /></span>
        <strong>Prêt introuvable</strong>
        Il n’existe pas ou ne vous concerne pas.
      </div>
    } @else {
      <div class="pmb-card pmb-stack" aria-busy="true"><div class="pmb-skeleton"></div><div class="pmb-skeleton"></div></div>
    }
  `,
})
export class LoanDetailPage {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly toasts = inject(ToastService);

  /** Identifiant dans l'URL /prets/:id. */
  readonly id = input.required<string>();

  protected readonly roleLabels = ROLE_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly statusTones = STATUS_TONES;

  protected readonly loan = signal<LoanDetail | null>(null);
  protected readonly notFound = signal(false);
  protected readonly busy = signal(false);
  protected readonly pending = signal<PendingAction>(null);
  protected readonly postponing = signal<number | null>(null);
  protected postponeDate = '';

  protected readonly progress = computed(() => {
    const l = this.loan();
    return l && l.principal > 0 ? Math.round((l.repaid / l.principal) * 100) : 0;
  });

  protected readonly hasActions = computed(() => {
    const l = this.loan();
    return !!l && (Object.values(l.actions).some(Boolean) || l.status === 'ACTIVE');
  });

  /** Première échéance que l'emprunteur peut encore demander à reporter. */
  protected readonly nextPostponable = computed(() =>
    this.loan()?.installments.find((i) => i.canRequestPostponement) ?? null,
  );

  protected readonly statusMessage = computed(() => {
    const l = this.loan();
    if (!l) {
      return null;
    }
    switch (l.status) {
      case 'PROPOSED':
        return l.proposedByMe
          ? `En attente de la réponse de ${l.counterpartName}.`
          : `${l.counterpartName} vous propose ce prêt. En acceptant, ${l.myRole === 'LENDER' ? 'la somme sera versée depuis votre compte' : 'vous recevrez la somme immédiatement'}.`;
      case 'DECLINED':
        return 'Cette proposition a été refusée.';
      case 'CANCELLED':
        return 'Cette proposition a été annulée.';
      case 'COMPLETED':
        return 'Ce prêt est entièrement remboursé. Merci pour votre confiance mutuelle !';
      default:
        return l.myRole === 'BORROWER'
          ? 'Chaque échéance est prélevée automatiquement sur votre solde à sa date. Gardez assez d’argent sur votre compte.'
          : 'Chaque échéance vous est versée automatiquement à sa date.';
    }
  });

  constructor() {
    // Recharge le prêt quand l'identifiant de l'URL change
    effect(() => this.load(this.id()));
  }

  protected calendarUrl(): string {
    return this.api.calendarUrl(Number(this.id()));
  }

  protected confirmText(action: Exclude<PendingAction, null>, l: LoanDetail): string {
    const amount = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(l.principal);
    switch (action) {
      case 'accept':
        return l.myRole === 'LENDER'
          ? `${amount} vont être versés maintenant de votre compte à ${l.counterpartName}.`
          : `Vous allez recevoir ${amount} de ${l.counterpartName} et vous engager à rembourser selon l’échéancier.`;
      case 'decline':
        return `Refuser la proposition de ${l.counterpartName} ? Ce choix est définitif.`;
      case 'cancel':
        return 'Annuler cette proposition ? Elle ne pourra plus être acceptée.';
      default: {
        const next = l.installments.find((i) => i.state !== 'PAID');
        const due = next ? new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(next.amount) : '';
        return `${due} vont être versés maintenant à ${l.counterpartName} (échéance n° ${next?.number}).`;
      }
    }
  }

  protected run(action: Exclude<PendingAction, null>): void {
    const messages = {
      accept: 'Prêt accepté. Les remboursements sont programmés.',
      decline: 'Proposition refusée.',
      cancel: 'Proposition annulée.',
      repay: 'Échéance remboursée. Merci !',
    };
    this.execute(this.api.loanAction(Number(this.id()), action), messages[action]);
  }

  protected startPostponement(installment: Installment): void {
    this.postponeDate = this.minPostpone(installment);
    this.postponing.set(installment.number);
  }

  protected minPostpone(installment: Installment): string {
    return isoDate(addDays(parseIsoDate(installment.dueDate), 1));
  }

  protected maxPostpone(installment: Installment): string {
    return isoDate(addDays(parseIsoDate(installment.dueDate), 30));
  }

  protected requestPostponement(installment: Installment): void {
    this.execute(
      this.api.requestPostponement(Number(this.id()), installment.number, this.postponeDate),
      'Demande de report envoyée.',
    );
  }

  protected answer(installment: Installment, accepted: boolean): void {
    this.execute(
      this.api.answerPostponement(Number(this.id()), installment.number, accepted),
      accepted ? 'Report accepté : la date a été modifiée.' : 'Report refusé.',
    );
  }

  private load(id: string): void {
    this.api.loan(Number(id)).subscribe({
      next: (loan) => this.loan.set(loan),
      error: () => this.notFound.set(true),
    });
  }

  private execute(request: Observable<LoanDetail>, success: string): void {
    this.busy.set(true);
    request.subscribe({
      next: (loan) => {
        this.loan.set(loan);
        this.pending.set(null);
        this.postponing.set(null);
        this.busy.set(false);
        this.auth.refreshAccount();
        this.toasts.success(success);
      },
      error: (err: unknown) => {
        this.busy.set(false);
        this.pending.set(null);
        this.toasts.error(errorMessage(err));
      },
    });
  }
}
