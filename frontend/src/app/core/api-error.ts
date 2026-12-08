import { HttpErrorResponse } from '@angular/common/http';

/**
 * Lecture des erreurs renvoyées par l'API au format "Problem Details" (RFC 9457) :
 * { "status": 422, "detail": "Solde insuffisant...", "errors": { "champ": "message" } }.
 */
export interface ProblemDetail {
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}

const NETWORK_ERROR = 'Le serveur est injoignable. Vérifiez votre connexion puis réessayez.';
const UNKNOWN_ERROR = 'Une erreur inattendue est survenue.';

/** Message à afficher à l'utilisateur pour une erreur HTTP. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return NETWORK_ERROR;
    }
    const problem = error.error as ProblemDetail | null;
    if (problem && typeof problem.detail === 'string' && problem.detail.length > 0) {
      return problem.detail;
    }
  }
  return UNKNOWN_ERROR;
}

/** Erreurs de validation par champ (vide si l'erreur n'en contient pas). */
export function fieldErrors(error: unknown): Record<string, string> {
  if (error instanceof HttpErrorResponse) {
    const problem = error.error as ProblemDetail | null;
    if (problem?.errors && typeof problem.errors === 'object') {
      return problem.errors;
    }
  }
  return {};
}
