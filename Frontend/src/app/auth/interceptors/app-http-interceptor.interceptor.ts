import { HttpInterceptorFn, HttpRequest, HttpHandlerFn, HttpEvent, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth.service';
import { Observable, throwError } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';
import { ConfirmationService, MessageService } from 'primeng/api';

/**
 * Forme du corps d'erreur renvoyé par le backend (voir `ErrorResponse` côté Spring) —
 * { status, error, message, traces, timestamp }.
 */
interface BackendErrorBody {
  status?: number;
  error?: string;
  message?: string;
}

const GENERIC_ERROR_MESSAGE = 'Une erreur est survenue. Veuillez réessayer.';
/** Libellé d'erreur (409) d'une action qui doit être confirmée : le backend renvoie `ConfirmationRequiseException`. */
const CONFIRMATION_REQUISE = 'Confirmation requise';
/** Clé de la boîte de confirmation unique de l'application (voir app.component.html). */
export const CLE_CONFIRMATION_REQUISE = 'confirmation-requise';
const SESSION_URLS = ['/auth/login', '/auth/refresh', '/auth/logout'];
/** Échecs gérés par AuthService lui-même : jamais de toast. */
const SILENT_URLS = ['/auth/refresh', '/auth/logout'];

/**
 * Interceptor unique pour : (1) renouveler la session en silence quand le jeton d'accès a expiré,
 * (2) gérer TOUTES les erreurs HTTP de façon centralisée — aucun service/composant ne doit
 * appeler `messageService.add({severity:'error', ...})` lui-même (voir CLAUDE.md frontend).
 *
 * Aucun jeton n'est manipulé ici : ils voyagent en cookies HttpOnly, envoyés seuls par le
 * navigateur (même origine). L'en-tête CSRF X-XSRF-TOKEN est ajouté par Angular (support natif).
 */
export const appHttpInterceptorInterceptor: HttpInterceptorFn = (req: HttpRequest<unknown>, next: HttpHandlerFn): Observable<HttpEvent<unknown>> => {
  const authService = inject(AuthService);
  const messageService = inject(MessageService);
  const confirmationService = inject(ConfirmationService);

  const isSessionRequest = SESSION_URLS.some(url => req.url.includes(url));
  const isSilent = SILENT_URLS.some(url => req.url.includes(url));

  const showError = (error: HttpErrorResponse): void => {
    // 403 (accès refusé), 400/404/409/500, échec /auth/login, erreur réseau...
    // — toast systématique avec le message réel du backend, sans déconnexion.
    const body = error.error as BackendErrorBody | null;
    messageService.add({
      severity: 'error',
      summary: body?.error || 'Erreur',
      detail: body?.message || GENERIC_ERROR_MESSAGE
    });
  };

  /**
   * Action à confirmer (409 « Confirmation requise ») : le message du backend est posé dans une boîte de confirmation ;
   * si l'utilisateur confirme, la même requête est rejouée avec `confirmerDepassement: true`, sinon l'action est abandonnée
   * sans message d'erreur. Aucun écran n'a à gérer ce cas.
   */
  const confirmerPuisRejouer = (error: HttpErrorResponse): Observable<HttpEvent<unknown>> =>
    new Observable<HttpEvent<unknown>>(subscriber => {
      confirmationService.confirm({
        key: CLE_CONFIRMATION_REQUISE,
        header: 'Confirmation requise',
        icon: 'pi pi-exclamation-triangle',
        message: (error.error as BackendErrorBody).message,
        acceptLabel: 'Confirmer',
        rejectLabel: 'Annuler',
        accept: () => {
          const corps = { ...(req.body as object), confirmerDepassement: true };
          next(req.clone({ body: corps })).pipe(
            catchError((retryError: HttpErrorResponse) => {
              showError(retryError);
              return throwError(() => retryError);
            })
          ).subscribe(subscriber);
        },
        reject: () => subscriber.error(error),
      });
    });

  const expireSession = (): void => {
    // Toast seulement si une session était ouverte (pas au démarrage d'un utilisateur non connecté).
    if (authService.isAuthenticated()) {
      messageService.add({
        severity: 'error',
        summary: 'Session expirée',
        detail: 'Votre session a expiré, veuillez vous reconnecter.'
      });
      authService.endSession();
    }
  };

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 409 && (error.error as BackendErrorBody | null)?.error === CONFIRMATION_REQUISE
          && req.body !== null && typeof req.body === 'object' && !('confirmerDepassement' in req.body)) {
        return confirmerPuisRejouer(error);
      }
      if (error.status !== 401 || isSessionRequest) {
        if (!isSilent) {
          showError(error);
        }
        return throwError(() => error);
      }

      // 401 : jeton d'accès expiré => un renouvellement, puis la requête est rejouée une seule fois.
      return authService.refreshSession().pipe(
        switchMap(refreshed => {
          if (!refreshed) {
            expireSession();
            return throwError(() => error);
          }
          return next(req).pipe(
            catchError((retryError: HttpErrorResponse) => {
              if (retryError.status === 401) {
                expireSession();
              } else {
                showError(retryError);
              }
              return throwError(() => retryError);
            })
          );
        })
      );
    })
  );
};
