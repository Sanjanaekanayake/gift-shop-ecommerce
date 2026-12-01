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
      {
        path: 'categories',
        title: "Categories | Aachi's Admin",
        loadComponent: () =>
          import('./catalog/categories/category-list-page').then((page) => page.CategoryListPage),
      },
      {
        path: 'categories/new',
        title: "New category | Aachi's Admin",
        loadComponent: () =>
          import('./catalog/categories/category-form-page').then((page) => page.CategoryFormPage),
      },
      {
        path: 'categories/:id',
        title: "Edit category | Aachi's Admin",
        loadComponent: () =>
          import('./catalog/categories/category-form-page').then((page) => page.CategoryFormPage),
      },
      {
        path: 'occasions',
        title: "Occasions | Aachi's Admin",
        loadComponent: () =>
          import('./catalog/occasions/occasion-list-page').then((page) => page.OccasionListPage),
      },
      {
        path: 'occasions/new',
        title: "New occasion | Aachi's Admin",
        loadComponent: () =>
          import('./catalog/occasions/occasion-form-page').then((page) => page.OccasionFormPage),
      },
      {
        path: 'occasions/:id',
        title: "Edit occasion | Aachi's Admin",
        loadComponent: () =>
          import('./catalog/occasions/occasion-form-page').then((page) => page.OccasionFormPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
