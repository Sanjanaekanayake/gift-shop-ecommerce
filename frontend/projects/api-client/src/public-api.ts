/*
 * API client library: typed calls to the backend, shared by the shop and admin apps.
 * Written by hand for now; can be replaced by the OpenAPI-generated client (pnpm api:generate) later.
 */
export * from './catalog/shop-catalogue';
export * from './catalog/admin-catalogue';
export * from './catalog/admin-products';
