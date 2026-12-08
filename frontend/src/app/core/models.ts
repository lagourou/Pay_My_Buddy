/**
 * Types des données échangées avec l'API Spring Boot.
 * Ils reprennent exactement les "records" Java du package dto : une erreur de nom
 * de champ est détectée à la compilation plutôt qu'à l'exécution.
 */

export interface Account {
  id: number;
  username: string;
  email: string;
  balance: number;
}

export interface SessionConfig {
  demoMode: boolean;
}

export interface Connection {
  id: number;
  username: string;
  email: string;
}

export type TransactionKind = 'PAYMENT' | 'LOAN_DISBURSEMENT' | 'LOAN_REPAYMENT';

export interface Transaction {
  id: number;
  direction: 'SENT' | 'RECEIVED';
  counterpartName: string;
  description: string;
  amount: number;
  fee: number;
  kind: TransactionKind;
  loanId: number | null;
  createdAt: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type LoanRole = 'LENDER' | 'BORROWER';
export type LoanStatus = 'PROPOSED' | 'ACTIVE' | 'COMPLETED' | 'DECLINED' | 'CANCELLED';
export type Frequency = 'WEEKLY' | 'MONTHLY';

export interface ScheduleLine {
  number: number;
  dueDate: string;
  amount: number;
}

export interface LoanSummary {
  id: number;
  myRole: LoanRole;
  counterpartName: string;
  purpose: string;
  principal: number;
  remaining: number;
  status: LoanStatus;
  awaitingMyAnswer: boolean;
  installmentCount: number;
  paidCount: number;
  nextDueDate: string | null;
  nextDueAmount: number | null;
  late: boolean;
  createdAt: string;
}

export interface LoansOverview {
  toReceive: number;
  toRepay: number;
  awaitingMyAnswer: number;
  loans: LoanSummary[];
}

export interface Reliability {
  onTime: number;
  total: number;
  percent: number | null;
}

export interface Installment {
  number: number;
  dueDate: string;
  originalDueDate: string;
  amount: number;
  state: 'PAID' | 'LATE' | 'PENDING';
  paidAt: string | null;
  paidOnTime: boolean;
  postponed: boolean;
  postponeRequestedDate: string | null;
  canRequestPostponement: boolean;
  canAnswerPostponement: boolean;
}

export interface LoanDetail {
  id: number;
  myRole: LoanRole;
  counterpartName: string;
  counterpartEmail: string;
  purpose: string;
  principal: number;
  repaid: number;
  remaining: number;
  status: LoanStatus;
  frequency: Frequency;
  installmentCount: number;
  firstDueDate: string;
  createdAt: string;
  respondedAt: string | null;
  completedAt: string | null;
  proposedByMe: boolean;
  actions: {
    accept: boolean;
    decline: boolean;
    cancel: boolean;
    repayNext: boolean;
    acknowledgement: boolean;
  };
  borrowerReliability: Reliability;
  plannedSchedule: ScheduleLine[];
  installments: Installment[];
}

export interface LoanProposal {
  counterpartEmail: string;
  myRole: LoanRole;
  principal: number;
  purpose: string;
  installmentCount: number;
  frequency: Frequency;
  firstDueDate: string;
}

export interface Acknowledgement {
  loanId: number;
  lenderName: string;
  lenderEmail: string;
  borrowerName: string;
  borrowerEmail: string;
  principal: number;
  principalInWords: string;
  purpose: string;
  agreementDate: string;
  schedule: ScheduleLine[];
}
