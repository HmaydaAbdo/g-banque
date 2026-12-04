import { APP_INITIALIZER, ApplicationConfig, inject, provideZoneChangeDetection, LOCALE_ID } from '@angular/core';
import { provideRouter, withRouterConfig } from '@angular/router';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';

import { routes } from './app.routes';
import { provideAnimationsAsync } from "@angular/platform-browser/animations/async";
import { provideHttpClient, withInterceptors } from "@angular/common/http";
import { appHttpInterceptorInterceptor } from "./auth/interceptors/app-http-interceptor.interceptor";
import { DatePipe } from "@angular/common";
import { ConfirmationService, MessageService } from "primeng/api";
import { AuthService } from "./auth/services/auth.service";
import { provideMoletteSansEffetSurLesMontants } from "./shared/saisie/molette-champs-numeriques";

// Enregistre la locale française pour Angular (DatePipe, DecimalPipe, etc.)
registerLocaleData(localeFr);

export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideHttpClient(withInterceptors([appHttpInterceptorInterceptor])),
    provideRouter(routes, withRouterConfig({ paramsInheritanceStrategy: 'always' })),
    provideAnimationsAsync(),
    MessageService,
    ConfirmationService,
    DatePipe,
    provideMoletteSansEffetSurLesMontants(),
    { provide: LOCALE_ID, useValue: 'fr' },
    // Session portée par les cookies HttpOnly : récupérée avant le premier routage (guards).
    {
      provide: APP_INITIALIZER,
      multi: true,
      useFactory: () => {
        const authService = inject(AuthService);
        return () => authService.restoreSession();
      }
    }
  ]
};
