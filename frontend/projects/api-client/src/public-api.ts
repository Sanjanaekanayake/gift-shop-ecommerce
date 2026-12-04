/*
 * API client library: typed calls to the backend, shared by the shop and admin apps.
 * Written by hand for now; can be replaced by the OpenAPI-generated client (pnpm api:generate) later.
 */
export * from './catalog/shop-catalogue';
export * from './catalog/admin-catalogue';
export * from './catalog/admin-products';
export * from './ordering/shop-ordering';
export * from './ordering/admin-orders';
export * from './ordering/admin-delivery';
export * from './content/admin-banners';
