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
    ]
  : [];

export function isAuthPreview(): boolean {
  const pathname = window.location.pathname.replace(/\/$/, '');

  return authPreviewRoutes.some(({ path }) => pathname === `/${path}`);
}
