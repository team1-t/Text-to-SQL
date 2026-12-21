import { isDevMode } from '@angular/core';
import { Routes } from '@angular/router';

export const authPreviewRoutes: Routes = isDevMode()
  ? [
      {
        path: '_preview/login',
        loadComponent: () => import('@pages/login').then(({ LoginPage }) => LoginPage),
      },
      {
        path: '_preview/otp',
        loadComponent: () => import('@pages/otp').then(({ OtpPage }) => OtpPage),
      },
      {
        path: '_preview/chat',
        loadComponent: () =>
          import('@pages/chat').then(({ ChatPage }) => ChatPage),
      }
    ]
  : [];

export function isAuthPreview(): boolean {
  const pathname = window.location.pathname.replace(/\/$/, '');

  return authPreviewRoutes.some(({ path }) => pathname === `/${path}`);
}
