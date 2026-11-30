import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Admin pages: signed-out visitors go to /login and come back here after signing in. */
export const signedInAdminGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const user = await auth.restoreSession();
  if (user?.role === 'ADMIN') {
    return true;
  }
  return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

/** The login page: an admin who is already signed in goes straight to the dashboard. */
export const signedOutGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const user = await auth.restoreSession();
  return user?.role === 'ADMIN' ? router.createUrlTree(['/']) : true;
};

/** Only allows in-app paths, so a crafted link cannot send the admin to another site. */
export function safeReturnUrl(returnUrl: string | null | undefined): string {
  return returnUrl && returnUrl.startsWith('/') && !returnUrl.startsWith('//') ? returnUrl : '/';
}
