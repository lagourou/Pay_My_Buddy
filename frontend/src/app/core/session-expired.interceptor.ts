import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { AuthService } from './auth.service';

/**
 * Si le serveur répond 401 alors qu'on pensait être connecté (session expirée après
 * 30 minutes d'inactivité), on renvoie vers l'écran de connexion au lieu d'afficher
 * une erreur incompréhensible. Les appels /api/auth/* gèrent eux-mêmes leurs erreurs.
 */
export const sessionExpiredInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  return next(request).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !request.url.startsWith('/api/auth/') &&
        auth.isLoggedIn()
      ) {
        auth.clear();
        void router.navigate(['/connexion'], { queryParams: { expiree: 1 } });
      }
      return throwError(() => error);
    }),
  );
};
