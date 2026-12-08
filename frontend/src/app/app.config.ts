import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import localeFr from '@angular/common/locales/fr';
import {
  ApplicationConfig,
  DEFAULT_CURRENCY_CODE,
  LOCALE_ID,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
  provideZonelessChangeDetection,
} from '@angular/core';
import {
  TitleStrategy,
  provideRouter,
  withComponentInputBinding,
  withInMemoryScrolling,
  withViewTransitions,
} from '@angular/router';

import { routes } from './app.routes';
import { AuthService } from './core/auth.service';
import { sessionExpiredInterceptor } from './core/session-expired.interceptor';
import { PageTitleStrategy } from './core/title-strategy';

// Montants et dates au format français : 1 250,50 €, 2 mars 2026
registerLocaleData(localeFr);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // Sans zone.js : Angular ne met à jour l'écran que lorsqu'un signal change (plus léger, plus rapide)
    provideZonelessChangeDetection(),
    provideRouter(
      routes,
      withComponentInputBinding(),
      withViewTransitions(),
      withInMemoryScrolling({ scrollPositionRestoration: 'top' }),
    ),
    // withFetch : API fetch du navigateur. La protection CSRF (cookie XSRF-TOKEN -> en-tête
    // X-XSRF-TOKEN) est activée par défaut et correspond à la configuration de Spring Security.
    provideHttpClient(withFetch(), withInterceptors([sessionExpiredInterceptor])),
    { provide: TitleStrategy, useClass: PageTitleStrategy },
    { provide: LOCALE_ID, useValue: 'fr-FR' },
    { provide: DEFAULT_CURRENCY_CODE, useValue: 'EUR' },
    // Avant le premier affichage : jeton CSRF + session éventuelle (évite un "clignotement" de la page de connexion)
    provideAppInitializer(() => inject(AuthService).init()),
  ],
};
