import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, map, of, switchMap } from 'rxjs';

import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/api-error';
import { Connection, Frequency, LoanRole, ScheduleLine } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Icon } from '../../shared/icon';
import { addDays, isoDate } from '../../shared/labels';

@Component({
  selector: 'pmb-new-loan-page',
  imports: [ReactiveFormsModule, RouterLink, CurrencyPipe, DatePipe, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a routerLink="/prets" class="pmb-back"><pmb-icon name="arrow-left" />Mes prêts</a>
    <div class="pmb-page-head">
      <h1>Nouveau prêt</h1>
      <p>Votre relation recevra la proposition et pourra l’accepter ou la refuser.</p>
    </div>

    <div class="pmb-layout-2">
      <section class="pmb-card">
        @if (connections().length === 0) {
          <div class="pmb-empty">
            <span class="pmb-empty-icon"><pmb-icon name="users" /></span>
            <strong>Ajoutez d’abord une relation</strong>
            <p>Un prêt se fait uniquement avec une personne de vos relations.</p>
            <a routerLink="/relations" class="pmb-btn pmb-btn-primary pmb-btn-sm"><pmb-icon name="user-plus" />Ajouter une relation</a>
          </div>
        } @else {
          <form class="pmb-form-grid" [formGroup]="form" (ngSubmit)="submit()" novalidate>
            <fieldset class="pmb-field pmb-span-2" style="border: 0; padding: 0; margin: 0">
              <legend class="pmb-label" style="margin-bottom: 8px">Je souhaite</legend>
              <div class="pmb-segmented">
                <label><input type="radio" formControlName="myRole" value="LENDER" />Prêter de l’argent</label>
                <label><input type="radio" formControlName="myRole" value="BORROWER" />Emprunter de l’argent</label>
              </div>
            </fieldset>

            <div class="pmb-field">
              <label class="pmb-label" for="counterpart">{{ form.controls.myRole.value === 'LENDER' ? 'À qui ?' : 'Auprès de qui ?' }}</label>
              <select id="counterpart" class="pmb-select" formControlName="counterpartEmail">
                <option value="" disabled>Sélectionner une relation</option>
                @for (friend of connections(); track friend.id) {
                  <option [value]="friend.email">{{ friend.username }}</option>
                }
              </select>
            </div>
            <div class="pmb-field">
              <label class="pmb-label" for="principal">Montant</label>
              <div class="pmb-amount">
                <input id="principal" type="number" class="pmb-input" formControlName="principal" min="10" max="5000" step="0.01" placeholder="10 à 5000" />
              </div>
            </div>
            <div class="pmb-field pmb-span-2">
              <label class="pmb-label" for="purpose">Pour quoi ?</label>
              <input id="purpose" type="text" class="pmb-input" formControlName="purpose" maxlength="140"
                     placeholder="ex. Caution du nouvel appartement" />
            </div>
            <div class="pmb-field">
              <label class="pmb-label" for="count">Nombre d’échéances</label>
              <select id="count" class="pmb-select" formControlName="installmentCount">
                @for (n of counts; track n) { <option [ngValue]="n">{{ n === 1 ? 'En une fois' : n + ' fois' }}</option> }
              </select>
            </div>
            <div class="pmb-field">
              <label class="pmb-label" for="frequency">Rythme</label>
              <select id="frequency" class="pmb-select" formControlName="frequency">
                <option value="WEEKLY">Chaque semaine</option>
                <option value="MONTHLY">Chaque mois</option>
              </select>
            </div>
            <div class="pmb-field pmb-span-2">
              <label class="pmb-label" for="firstDueDate">Première échéance</label>
              <input id="firstDueDate" type="date" class="pmb-input" formControlName="firstDueDate" [min]="minDate" [max]="maxDate" />
              <span class="pmb-hint">Entre demain et dans 90 jours.</span>
            </div>

            @if (error()) {
              <div class="pmb-alert pmb-alert-error pmb-span-2" role="alert"><pmb-icon name="alert" /><p>{{ error() }}</p></div>
            }
            <div class="pmb-span-2 pmb-actions" style="margin-top: 0">
              <a routerLink="/prets" class="pmb-btn pmb-btn-ghost">Annuler</a>
              <button type="submit" class="pmb-btn pmb-btn-primary" [disabled]="busy()">
                <pmb-icon name="send" />Envoyer la proposition
              </button>
            </div>
          </form>
        }
      </section>

      <aside class="pmb-stack" style="padding: 0">
        <section class="pmb-card" aria-labelledby="apercu-titre">
          <div class="pmb-card-head">
            <h2 id="apercu-titre" class="pmb-card-title">Échéancier</h2>
          </div>
          @if (preview().length > 0) {
            <table class="pmb-table" aria-live="polite">
              <thead><tr><th scope="col">N°</th><th scope="col">Date</th><th scope="col" class="num">Montant</th></tr></thead>
              <tbody>
                @for (line of preview(); track line.number) {
                  <tr><td>{{ line.number }}</td><td>{{ line.dueDate | date: 'EEE d MMM y' }}</td><td class="num">{{ line.amount | currency }}</td></tr>
                }
              </tbody>
              <tfoot>
                <tr><td colspan="2"><strong>Total remboursé</strong></td><td class="num"><strong>{{ total() | currency }}</strong></td></tr>
              </tfoot>
            </table>
          } @else {
            <p class="pmb-note">Renseignez le montant, le nombre d’échéances et la première date pour voir le calendrier des remboursements.</p>
          }
        </section>
        <section class="pmb-card">
          <ul class="pmb-explain">
            <li><pmb-icon name="shield" />Sans frais ni intérêts : on aide un proche, on ne gagne pas d’argent sur lui.</li>
            <li><pmb-icon name="calendar" />Chaque échéance est prélevée automatiquement à sa date. Plus besoin de relancer.</li>
            <li><pmb-icon name="clock" />Un imprévu ? L’emprunteur peut demander un report (30 jours max), que le prêteur accepte ou non.</li>
            <li><pmb-icon name="file" />Une reconnaissance de dette prête à imprimer est générée à l’acceptation.</li>
          </ul>
        </section>
      </aside>
    </div>
  `,
})
export class NewLoanPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  private readonly fb = inject(NonNullableFormBuilder);

  /** ?a=email : relation présélectionnée depuis la page Relations. */
  readonly a = input<string>();

  protected readonly counts = Array.from({ length: 12 }, (_, i) => i + 1);
  protected readonly minDate = isoDate(addDays(new Date(), 1));
  protected readonly maxDate = isoDate(addDays(new Date(), 90));

  protected readonly connections = signal<Connection[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.group({
    myRole: this.fb.control<LoanRole>('LENDER'),
    counterpartEmail: ['', Validators.required],
    principal: this.fb.control<number | null>(null, [Validators.required, Validators.min(10), Validators.max(5000)]),
    purpose: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(140)]],
    installmentCount: this.fb.control(3),
    frequency: this.fb.control<Frequency>('MONTHLY'),
    firstDueDate: [isoDate(addDays(new Date(), 30)), Validators.required],
  });

  /**
   * Aperçu calculé par le serveur (une seule règle de calcul, pas de copie en JavaScript) :
   * debounceTime attend la fin de la saisie, switchMap annule la requête précédente devenue inutile.
   */
  protected readonly preview = toSignal(
    this.form.valueChanges.pipe(
      map(() => this.form.getRawValue()),
      debounceTime(300),
      map(({ principal, installmentCount, frequency, firstDueDate }) => ({ principal, installmentCount, frequency, firstDueDate })),
      distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
      switchMap((v) =>
        v.principal && v.principal >= 10 && v.principal <= 5000 && v.firstDueDate
          ? this.api.previewSchedule({ ...v, principal: v.principal }).pipe(catchError(() => of([] as ScheduleLine[])))
          : of([] as ScheduleLine[]),
      ),
      takeUntilDestroyed(),
    ),
    { initialValue: [] as ScheduleLine[] },
  );

  protected readonly total = computed(() => this.preview().reduce((sum, line) => sum + line.amount, 0));

  ngOnInit(): void {
    this.api.connections().subscribe((list) => {
      this.connections.set(list);
      const preset = this.a();
      if (preset && list.some((c) => c.email === preset)) {
        this.form.controls.counterpartEmail.setValue(preset);
      }
    });
  }

  protected submit(): void {
    this.error.set(null);
    const value = this.form.getRawValue();
    if (this.form.invalid || value.principal === null) {
      this.error.set('Choisissez une relation, un montant entre 10 € et 5000 € et décrivez l’objet du prêt (3 caractères minimum).');
      return;
    }
    this.busy.set(true);
    this.api
      .proposeLoan({ ...value, principal: value.principal, purpose: value.purpose.trim() })
      .subscribe({
        next: (loan) => {
          this.toasts.success(`Proposition envoyée à ${loan.counterpartName}.`);
          void this.router.navigate(['/prets', loan.id]);
        },
        error: (err: unknown) => {
          this.error.set(errorMessage(err));
          this.busy.set(false);
        },
      });
  }
}
