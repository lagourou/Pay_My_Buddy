import { HttpErrorResponse } from '@angular/common/http';

import { errorMessage, fieldErrors } from './api-error';

describe('api-error (lecture des erreurs Problem Details)', () => {
  it('affiche le message "detail" envoyé par le serveur', () => {
    const error = new HttpErrorResponse({ status: 422, error: { detail: 'Solde insuffisant : il manque 0,05 €.' } });
    expect(errorMessage(error)).toBe('Solde insuffisant : il manque 0,05 €.');
  });

  it('explique une coupure réseau', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toContain('injoignable');
  });

  it('a un message par défaut pour les erreurs inconnues', () => {
    expect(errorMessage(new Error('boom'))).toBe('Une erreur inattendue est survenue.');
    expect(errorMessage(new HttpErrorResponse({ status: 500, error: 'texte' }))).toBe(
      'Une erreur inattendue est survenue.',
    );
  });

  it('extrait les erreurs par champ', () => {
    const error = new HttpErrorResponse({ status: 400, error: { detail: 'x', errors: { email: 'Email invalide' } } });
    expect(fieldErrors(error)).toEqual({ email: 'Email invalide' });
    expect(fieldErrors(new HttpErrorResponse({ status: 400, error: { detail: 'x' } }))).toEqual({});
    expect(fieldErrors('autre')).toEqual({});
  });
});
