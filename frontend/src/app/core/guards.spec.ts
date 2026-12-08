import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';

import { AuthService } from './auth.service';
import { authGuard, guestGuard } from './guards';

describe('Gardes de navigation', () => {
  let loggedIn: boolean;

  beforeEach(() => {
    loggedIn = false;
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        { provide: AuthService, useValue: { isLoggedIn: () => loggedIn } },
      ],
    });
  });

  const run = (guard: typeof authGuard, url = '/prets/3') =>
    TestBed.runInInjectionContext(() =>
      guard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
    );

  it('renvoie vers la connexion en mémorisant la page demandée', () => {
    const result = run(authGuard) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/connexion?retour=%2Fprets%2F3');
  });

  it('laisse passer un utilisateur connecté', () => {
    loggedIn = true;
    expect(run(authGuard)).toBeTrue();
  });

  it('évite la page de connexion à un utilisateur déjà connecté', () => {
    loggedIn = true;
    expect(TestBed.inject(Router).serializeUrl(run(guestGuard) as UrlTree)).toBe('/transferer');
    loggedIn = false;
    expect(run(guestGuard)).toBeTrue();
  });
});
