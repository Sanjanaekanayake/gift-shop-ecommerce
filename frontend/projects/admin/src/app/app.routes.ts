import { Routes } from '@angular/router';
import { signedInAdminGuard, signedOutGuard } from './auth/auth.guards';

export const routes: Routes = [
  {
    path: 'login',
    title: "Sign in | Aachi's Admin",
    canActivate: [signedOutGuard],
    loadComponent: () => import('./login/login-page').then((page) => page.LoginPage),
  },
  {
    path: '',
    canActivate: [signedInAdminGuard],
    loadComponent: () => import('./layout/admin-layout').then((layout) => layout.AdminLayout),
    children: [
      {
        path: '',
        title: "Dashboard | Aachi's Admin",
        loadComponent: () => import('./dashboard/dashboard-page').then((page) => page.DashboardPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
