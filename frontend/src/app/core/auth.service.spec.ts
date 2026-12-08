import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { AuthService } from './auth.service';
import { Account } from './models';

const ALICE: Account = { id: 1, username: 'Alice Martin', email: 'alice@demo.fr', balance: 420 };

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('au démarrage : récupère le jeton CSRF puis la session existante', async () => {
    const done = service.init();
    http.expectOne('/api/auth/csrf').flush({ demoMode: true });
    http.expectOne('/api/auth/me').flush(ALICE);
    await done;

    expect(service.isLoggedIn()).toBeTrue();
    expect(service.firstName()).toBe('Alice');
    expect(service.demoMode()).toBeTrue();
  });

  it('au démarrage sans session : reste déconnecté, sans erreur', async () => {
    const done = service.init();
    http.expectOne('/api/auth/csrf').flush({ demoMode: false });
    http.expectOne('/api/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    await done;

    expect(service.isLoggedIn()).toBeFalse();
  });

  it('connexion puis déconnexion : un nouveau jeton CSRF est demandé après la déconnexion', () => {
    service.login('alice@demo.fr', 'demo1234').subscribe();
    const login = http.expectOne('/api/auth/login');
    expect(login.request.body).toEqual({ email: 'alice@demo.fr', password: 'demo1234' });
    login.flush(ALICE);
    expect(service.account()?.id).toBe(1);

    service.logout().subscribe();
    http.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne('/api/auth/csrf').flush({ demoMode: false });
    expect(service.isLoggedIn()).toBeFalse();
  });
});
