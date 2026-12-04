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
    path: 'occasion/:slug',
    loadComponent: () => import('./catalog/occasion-page').then((page) => page.OccasionPage),
  },
  {
    path: 'product/:slug',
    loadComponent: () => import('./catalog/product-page').then((page) => page.ProductPage),
  },
  {
    path: 'shop',
    loadComponent: () => import('./catalog/shop-page').then((page) => page.ShopPage),
  },
  {
    path: 'bag',
    title: "Your bag | Aachi's",
    loadComponent: () => import('./bag/bag-page').then((page) => page.BagPage),
  },
  {
    path: 'checkout',
    loadComponent: () => import('./checkout/checkout-page').then((page) => page.CheckoutPage),
  },
  {
    path: 'order/:orderNumber',
    loadComponent: () => import('./orders/order-page').then((page) => page.OrderPage),
  },
  {
    path: 'track',
    loadComponent: () => import('./orders/track-page').then((page) => page.TrackPage),
  },
  {
    path: '**',
    title: "Page not found | Aachi's",
    loadComponent: () => import('./not-found/not-found-page').then((page) => page.NotFoundPage),
  },
];
