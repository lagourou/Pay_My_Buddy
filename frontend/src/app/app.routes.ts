import { Routes } from '@angular/router';

import { authGuard, guestGuard } from './core/guards';
import { Shell } from './layout/shell';

/**
 * Chaque page est chargée à la demande (loadComponent) : le premier affichage ne télécharge
 * que le code de la page ouverte, les autres arrivent quand on y navigue.
 */
export const routes: Routes = [
  {
    path: 'connexion',
    canActivate: [guestGuard],
    title: 'Connexion',
    loadComponent: () => import('./features/auth/login-page').then((m) => m.LoginPage),
  },
  {
    path: 'inscription',
    canActivate: [guestGuard],
    title: 'Inscription',
    loadComponent: () => import('./features/auth/register-page').then((m) => m.RegisterPage),
  },
  {
    // Page imprimable, sans le menu de l'application
    path: 'prets/:id/reconnaissance',
    canActivate: [authGuard],
    title: 'Reconnaissance de dette',
    loadComponent: () =>
      import('./features/loans/acknowledgement-page').then((m) => m.AcknowledgementPage),
  },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'transferer' },
      {
        path: 'transferer',
        title: 'Transférer',
        loadComponent: () => import('./features/transfer/transfer-page').then((m) => m.TransferPage),
      },
      {
        path: 'prets',
        title: 'Prêts entre amis',
        loadComponent: () => import('./features/loans/loans-page').then((m) => m.LoansPage),
      },
      {
        path: 'prets/nouveau',
        title: 'Nouveau prêt',
        loadComponent: () => import('./features/loans/new-loan-page').then((m) => m.NewLoanPage),
      },
      {
        path: 'prets/:id',
        title: 'Détail du prêt',
        loadComponent: () => import('./features/loans/loan-detail-page').then((m) => m.LoanDetailPage),
      },
      {
        path: 'relations',
        title: 'Relations',
        loadComponent: () =>
          import('./features/connections/connections-page').then((m) => m.ConnectionsPage),
      },
      {
        path: 'profil',
        title: 'Profil',
        loadComponent: () => import('./features/profile/profile-page').then((m) => m.ProfilePage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
