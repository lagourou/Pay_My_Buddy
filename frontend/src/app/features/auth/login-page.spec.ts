import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { AuthService } from '../../core/auth.service';
import { LoginPage } from './login-page';

describe('LoginPage', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LoginPage],
      providers: [provideZonelessChangeDetection(), provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  async function render(demoMode: boolean) {
    const auth = TestBed.inject(AuthService);
    const init = auth.init();
    http.expectOne('/api/auth/csrf').flush({ demoMode });
    http.expectOne('/api/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    await init;
    const fixture = TestBed.createComponent(LoginPage);
    await fixture.whenStable();
    return fixture;
  }

  it('affiche les comptes de démonstration seulement en mode démo', async () => {
    let fixture = await render(false);
    expect(fixture.nativeElement.querySelector('.pmb-demo')).toBeNull();

    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({
      imports: [LoginPage],
      providers: [provideZonelessChangeDetection(), provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = await render(true);
    const buttons = fixture.nativeElement.querySelectorAll('.pmb-demo button');
    expect(buttons.length).toBe(3);
  });

  it('affiche le message du serveur en cas d’identifiants incorrects', async () => {
    const fixture = await render(false);
    const element: HTMLElement = fixture.nativeElement;
    (element.querySelector('#email') as HTMLInputElement).value = 'alice@demo.fr';
    element.querySelector('#email')!.dispatchEvent(new Event('input'));
    (element.querySelector('#password') as HTMLInputElement).value = 'mauvais';
    element.querySelector('#password')!.dispatchEvent(new Event('input'));
    (element.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    http.expectOne('/api/auth/login').flush(
      { status: 401, detail: 'Email ou mot de passe incorrect.' },
      { status: 401, statusText: 'Unauthorized' },
    );
    await fixture.whenStable();
    expect(element.querySelector('.pmb-alert-error')?.textContent).toContain('Email ou mot de passe incorrect.');
  });

  it('redirige vers la page demandée après connexion, mais jamais vers un autre site', async () => {
    const fixture = await render(true);
    const router = TestBed.inject(Router);
    const navigate = spyOn(router, 'navigateByUrl').and.resolveTo(true);
    fixture.componentRef.setInput('retour', '//site-malveillant.com');
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.pmb-demo button') as HTMLButtonElement).click();
    http.expectOne('/api/auth/login').flush({ id: 1, username: 'Alice', email: 'alice@demo.fr', balance: 0 });
    expect(navigate).toHaveBeenCalledWith('/transferer');
  });
});
