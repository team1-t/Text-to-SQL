import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';

import { AuthService } from '@entities/session';

export const authGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);

  if (auth.isAuthenticated()) {
    return true;
  }

  await auth.login();
  return false;
};
