import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Icon, IconName } from '../shared/icon';

interface NavItem {
  path: string;
  label: string;
  icon: IconName;
}

/** Cadre des pages connectées : menu de navigation + page courante. */
@Component({
  selector: 'pmb-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pmb-app">
      <a class="pmb-skip-link" href="#contenu">Aller au contenu</a>
      <header class="pmb-nav">
        <div class="pmb-nav-inner">
          <a class="pmb-logo" routerLink="/transferer">
            <span class="pmb-logo-mark"><pmb-icon name="logo" /></span>Pay My Buddy
          </a>
          <nav class="pmb-nav-links" aria-label="Navigation principale">
            @for (item of navItems; track item.path) {
              <a
                class="pmb-nav-link"
                [routerLink]="item.path"
                routerLinkActive
                #rla="routerLinkActive"
                [attr.aria-current]="rla.isActive ? 'page' : null"
              >
                <pmb-icon [name]="item.icon" />{{ item.label }}
                @if (item.path === '/prets' && pendingLoans() > 0) {
                  <span class="pmb-nav-badge" [attr.aria-label]="pendingLoans() + ' proposition(s) à traiter'">
                    {{ pendingLoans() }}
                  </span>
                }
              </a>
            }
            <span class="pmb-nav-sep"></span>
            <button type="button" class="pmb-nav-link pmb-nav-button" (click)="logout()">
              <pmb-icon name="logout" />Se déconnecter
            </button>
          </nav>
        </div>
      </header>
      <main id="contenu" class="pmb-main">
        <router-outlet (activate)="refreshBadge()" />
      </main>
    </div>
  `,
})
export class Shell {
  private readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);

  protected readonly navItems: NavItem[] = [
    { path: '/transferer', label: 'Transférer', icon: 'send' },
    { path: '/prets', label: 'Prêts', icon: 'loan' },
    { path: '/relations', label: 'Relations', icon: 'user-plus' },
    { path: '/profil', label: 'Profil', icon: 'user' },
  ];

  /** Nombre de propositions de prêt qui attendent ma réponse (pastille du menu). */
  protected readonly pendingLoans = signal(0);

  /** Recalculée à chaque changement de page. */
  protected refreshBadge(): void {
    this.api.loans().subscribe({
      next: (overview) => this.pendingLoans.set(overview.awaitingMyAnswer),
      error: () => undefined,
    });
  }

  protected logout(): void {
    this.auth.logout().subscribe(() => void this.router.navigate(['/connexion']));
  }
}
