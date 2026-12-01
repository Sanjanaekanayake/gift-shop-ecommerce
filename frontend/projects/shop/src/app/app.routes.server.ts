import { RenderMode, ServerRoute } from '@angular/ssr';

/**
 * Pages are rendered on the server for each request: categories and products come from the API
 * and change without a new build.
 */
export const serverRoutes: ServerRoute[] = [
  {
    path: '**',
    renderMode: RenderMode.Server,
  },
];
