import { RenderMode, ServerRoute } from '@angular/ssr';

/**
 * Public pages are rendered on the server for each request: categories and products come from the API
 * and change without a new build. Personal pages (bag, checkout, orders) are rendered in the browser,
 * so the server renderer never sees a shopper's cookies or order details.
 */
export const serverRoutes: ServerRoute[] = [
  { path: 'bag', renderMode: RenderMode.Client },
  { path: 'checkout', renderMode: RenderMode.Client },
  { path: 'order/:orderNumber', renderMode: RenderMode.Client },
  { path: 'track', renderMode: RenderMode.Client },
  {
    path: '**',
    renderMode: RenderMode.Server,
  },
];
