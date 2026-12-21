import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideTaiga } from '@taiga-ui/core';
import { provideTanStackQuery, QueryClient } from '@tanstack/angular-query';
import { AuthService } from '@entities/session';

import { authInterceptor } from './auth/auth.interceptor';
import { routes } from './router/app.routes';
import { isAuthPreview } from './router/auth-preview.routes';
import { provideApi } from './api/generated';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideAppInitializer(() => (isAuthPreview() ? undefined : inject(AuthService).initialize())),
    provideRouter(routes),
    provideHttpClient(withInterceptors([authInterceptor])),
    provideTanStackQuery(() => new QueryClient()),
    provideTaiga(),
    provideApi('/api/v1'),
  ],
};
