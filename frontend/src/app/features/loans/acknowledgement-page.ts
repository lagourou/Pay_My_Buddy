import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/api-error';
import { Acknowledgement } from '../../core/models';
import { Icon } from '../../shared/icon';

/**
 * Reconnaissance de dette imprimable (bouton "Imprimer" -> "Enregistrer au format PDF").
 * Elle reprend les mentions de l'article 1376 du Code civil : identité des parties,
 * somme en chiffres et en lettres, signature, et une zone pour la mention manuscrite.
 */
@Component({
  selector: 'pmb-acknowledgement-page',
  imports: [RouterLink, CurrencyPipe, DatePipe, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; min-height: 100%; background: var(--bg); padding: 32px 16px; }
    .toolbar { max-width: 760px; margin: 0 auto 16px; display: flex; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
    .sheet { max-width: 760px; margin: 0 auto; background: #fff; padding: 56px 64px; border: 1px solid var(--line); border-radius: 8px; line-height: 1.7; font-size: 15px; }
    h1 { text-align: center; font-size: 22px; letter-spacing: .08em; text-transform: uppercase; margin: 0 0 32px; }
    .signatures { display: grid; grid-template-columns: 1fr 1fr; gap: 32px; margin-top: 40px; }
    .signature-box { border-top: 1px solid var(--ink); padding-top: 8px; min-height: 96px; font-size: 13px; }
    .handwritten { border: 1px dashed var(--line-strong); border-radius: 6px; padding: 12px; min-height: 72px; font-size: 13px; color: var(--ink-muted); margin-top: 8px; }
    .footer { margin-top: 32px; font-size: 12px; color: var(--ink-muted); text-align: center; }
    @media print {
      :host { background: #fff; padding: 0; }
      .toolbar { display: none; }
      .sheet { border: 0; padding: 0; max-width: none; }
    }
    @media (max-width: 640px) { .sheet { padding: 28px 20px; } .signatures { grid-template-columns: 1fr; } }
  `,
  template: `
    <div class="toolbar">
      <a class="pmb-back" [routerLink]="['/prets', id()]"><pmb-icon name="arrow-left" />Retour au prêt</a>
      @if (data()) {
        <button type="button" class="pmb-btn pmb-btn-primary" (click)="print()"><pmb-icon name="file" />Imprimer / Enregistrer en PDF</button>
      }
    </div>

    @if (data(); as d) {
      <article class="sheet">
        <h1>Reconnaissance de dette</h1>
        <p>
          Je soussigné(e) <strong>{{ d.borrowerName }}</strong> ({{ d.borrowerEmail }}), ci-après « l’emprunteur »,
          reconnais avoir reçu de <strong>{{ d.lenderName }}</strong> ({{ d.lenderEmail }}), ci-après « le prêteur »,
          le {{ d.agreementDate | date: 'd MMMM y' }}, par l’intermédiaire de l’application Pay My Buddy,
          la somme de <strong>{{ d.principal | currency }}</strong> (<strong>{{ d.principalInWords }}</strong>),
          au titre de : « {{ d.purpose }} ».
        </p>
        <p>
          Ce prêt est consenti sans intérêts ni frais. Je m’engage à rembourser cette somme au prêteur selon
          l’échéancier suivant :
        </p>
        <table class="pmb-table">
          <thead><tr><th scope="col">Échéance</th><th scope="col">Date</th><th scope="col" class="num">Montant</th></tr></thead>
          <tbody>
            @for (line of d.schedule; track line.number) {
              <tr><td>N° {{ line.number }}</td><td>{{ line.dueDate | date: 'd MMMM y' }}</td><td class="num">{{ line.amount | currency }}</td></tr>
            }
          </tbody>
        </table>

        <p style="margin-top: 24px">Mention manuscrite de l’emprunteur (somme en chiffres et en lettres) :</p>
        <div class="handwritten">« Bon pour la somme de {{ d.principal | currency }} ({{ d.principalInWords }}) »</div>

        <div class="signatures">
          <div class="signature-box">Fait le ……………… à ………………<br />Signature de l’emprunteur</div>
          <div class="signature-box">Signature du prêteur</div>
        </div>
        <p class="footer">Document n° PMB-{{ d.loanId }} généré par Pay My Buddy.</p>
      </article>
    } @else if (error()) {
      <div class="pmb-card pmb-empty" style="max-width: 760px; margin: 0 auto">
        <span class="pmb-empty-icon"><pmb-icon name="alert" /></span>
        <strong>Document indisponible</strong>
        {{ error() }}
      </div>
    }
  `,
})
export class AcknowledgementPage {
  private readonly api = inject(ApiService);

  readonly id = input.required<string>();

  protected readonly data = signal<Acknowledgement | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.api.acknowledgement(Number(this.id())).subscribe({
        next: (ack) => this.data.set(ack),
        error: (err: unknown) => this.error.set(errorMessage(err)),
      });
    });
  }

  protected print(): void {
    window.print();
  }
}
