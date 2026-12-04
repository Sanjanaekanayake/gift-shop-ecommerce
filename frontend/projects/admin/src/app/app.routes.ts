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
    // Printed without the admin frame.
    path: 'orders/:id/packing-slip',
    title: "Packing slip | Aachi's Admin",
    canActivate: [signedInAdminGuard],
    loadComponent: () => import('./orders/packing-slip-page').then((page) => page.PackingSlipPage),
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
        path: 'orders',
        title: "Orders | Aachi's Admin",
        loadComponent: () => import('./orders/order-list-page').then((page) => page.OrderListPage),
      },
      {
        path: 'orders/:id',
        title: "Order | Aachi's Admin",
        loadComponent: () => import('./orders/order-detail-page').then((page) => page.OrderDetailPage),
      },
      {
        path: 'delivery',
        title: "Delivery | Aachi's Admin",
        loadComponent: () => import('./delivery/delivery-page').then((page) => page.DeliveryPage),
      },
      {
        path: 'settings',
        title: "Settings | Aachi's Admin",
        loadComponent: () => import('./settings/settings-page').then((page) => page.SettingsPage),
      },
      {
        path: 'banners',
        title: "Banners | Aachi's Admin",
        loadComponent: () => import('./content/banner-list-page').then((page) => page.BannerListPage),
      },
      {
        path: 'banners/new',
        title: "New banner | Aachi's Admin",
        loadComponent: () => import('./content/banner-form-page').then((page) => page.BannerFormPage),
      },
      {
        path: 'banners/:id',
        title: "Edit banner | Aachi's Admin",
        loadComponent: () => import('./content/banner-form-page').then((page) => page.BannerFormPage),
      },
      {
        path: 'products',
        title: "Products | Aachi's Admin",
        loadComponent: () => import('./catalog/products/product-list-page').then((page) => page.ProductListPage),
      },
      {
        path: 'products/new',
        title: "New product | Aachi's Admin",
        loadComponent: () => import('./catalog/products/product-form-page').then((page) => page.ProductFormPage),
      },
      {
        path: 'products/:id',
        title: "Edit product | Aachi's Admin",
        loadComponent: () => import('./catalog/products/product-form-page').then((page) => page.ProductFormPage),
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
