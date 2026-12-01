import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    title: "Aachi's | Chocolates, gifts and little joys",
    loadComponent: () => import('./home/home-page').then((page) => page.HomePage),
  },
  {
    path: 'category/:slug',
    loadComponent: () => import('./catalog/category-page').then((page) => page.CategoryPage),
  },
  {
    path: '**',
    title: "Page not found | Aachi's",
    loadComponent: () => import('./not-found/not-found-page').then((page) => page.NotFoundPage),
  },
];
