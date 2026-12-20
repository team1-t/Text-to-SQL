import { Routes } from '@angular/router';

import { authGuard } from '@app/auth/auth.guard';

import { authPreviewRoutes } from './auth-preview.routes';

export const routes: Routes = [
  ...authPreviewRoutes,
  { path: '', pathMatch: 'full', redirectTo: 'chat' },
  {
    path: 'chat',
    canActivate: [authGuard],
    loadComponent: () => import('@pages/chat').then(({ ChatPage }) => ChatPage),
  },
];
