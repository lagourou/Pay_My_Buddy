import { LoanRole, LoanStatus, TransactionKind } from '../core/models';

/** Libellés et petites fonctions d'affichage partagés par plusieurs pages. */

export const STATUS_LABELS: Record<LoanStatus, string> = {
  PROPOSED: 'En attente de réponse',
  ACTIVE: 'En cours',
  COMPLETED: 'Remboursé',
  DECLINED: 'Refusé',
  CANCELLED: 'Annulé',
};

export const STATUS_TONES: Record<LoanStatus, string> = {
  PROPOSED: 'warning',
  ACTIVE: 'info',
  COMPLETED: 'success',
  DECLINED: 'muted',
  CANCELLED: 'muted',
};

export const ROLE_LABELS: Record<LoanRole, string> = {
  LENDER: 'Je prête',
  BORROWER: "J'emprunte",
};

export const KIND_LABELS: Record<TransactionKind, string> = {
  PAYMENT: 'Paiement',
  LOAN_DISBURSEMENT: 'Prêt',
  LOAN_REPAYMENT: 'Remboursement',
};

/** Initiales pour l'avatar : "Alice Martin" -> "AM". */
export function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase();
}

/**
 * Frais de 0,5 % arrondis au centime supérieur à partir de 0,5 (même règle HALF_UP que le
 * serveur). Calcul en centimes entiers : les nombres à virgule de JavaScript donneraient
 * parfois 1 centime d'écart (33,33 € x 0,005 = 0,16665 -> 0,17 €).
 */
export function paymentFee(amount: number): number {
  const cents = Math.round(amount * 100);
  return Math.floor((cents * 5 + 500) / 1000) / 100;
}

/** Date locale au format AAAA-MM-JJ (attendu par l'API), sans décalage de fuseau. */
export function isoDate(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}`;
}

export function addDays(date: Date, days: number): Date {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

/** "2026-03-10" -> date locale (sans passer par UTC, qui décalerait d'un jour selon le fuseau). */
export function parseIsoDate(value: string): Date {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
}
