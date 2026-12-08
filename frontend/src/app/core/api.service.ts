import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import {
  Account,
  Acknowledgement,
  Connection,
  Frequency,
  LoanDetail,
  LoanProposal,
  LoansOverview,
  Page,
  ScheduleLine,
  Transaction,
} from './models';

/**
 * Accès à l'API REST. Les URL sont relatives (/api/...) : en développement le serveur
 * Angular les relaie vers Spring Boot (proxy.conf.json), en production c'est nginx.
 * Le jeton CSRF est ajouté automatiquement par HttpClient sur les POST/PUT.
 */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  // ---- Compte ----

  updateProfile(body: {
    username: string;
    email: string;
    currentPassword: string | null;
    newPassword: string | null;
  }): Observable<Account> {
    return this.http.put<Account>('/api/account', body);
  }

  deposit(amount: number): Observable<Account> {
    return this.http.post<Account>('/api/account/deposit', { amount });
  }

  // ---- Relations ----

  connections(): Observable<Connection[]> {
    return this.http.get<Connection[]>('/api/connections');
  }

  addConnection(email: string): Observable<Connection> {
    return this.http.post<Connection>('/api/connections', { email });
  }

  // ---- Paiements ----

  transactions(page: number, size = 8): Observable<Page<Transaction>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<Transaction>>('/api/transactions', { params });
  }

  pay(email: string, description: string, amount: number): Observable<Transaction> {
    return this.http.post<Transaction>('/api/transactions', { email, description, amount });
  }

  // ---- Prêts ----

  loans(): Observable<LoansOverview> {
    return this.http.get<LoansOverview>('/api/loans');
  }

  loan(id: number): Observable<LoanDetail> {
    return this.http.get<LoanDetail>(`/api/loans/${id}`);
  }

  previewSchedule(body: {
    principal: number;
    installmentCount: number;
    frequency: Frequency;
    firstDueDate: string;
  }): Observable<ScheduleLine[]> {
    return this.http.post<ScheduleLine[]>('/api/loans/preview', body);
  }

  proposeLoan(body: LoanProposal): Observable<LoanDetail> {
    return this.http.post<LoanDetail>('/api/loans', body);
  }

  loanAction(id: number, action: 'accept' | 'decline' | 'cancel' | 'repay'): Observable<LoanDetail> {
    return this.http.post<LoanDetail>(`/api/loans/${id}/${action}`, null);
  }

  requestPostponement(id: number, installment: number, newDate: string): Observable<LoanDetail> {
    return this.http.post<LoanDetail>(`/api/loans/${id}/installments/${installment}/postpone`, {
      newDate,
    });
  }

  answerPostponement(id: number, installment: number, accepted: boolean): Observable<LoanDetail> {
    return this.http.post<LoanDetail>(
      `/api/loans/${id}/installments/${installment}/postpone/answer`,
      { accepted },
    );
  }

  acknowledgement(id: number): Observable<Acknowledgement> {
    return this.http.get<Acknowledgement>(`/api/loans/${id}/acknowledgement`);
  }

  /** Lien direct (téléchargement du fichier agenda par le navigateur, cookie de session inclus). */
  calendarUrl(id: number): string {
    return `/api/loans/${id}/calendar.ics`;
  }
}
