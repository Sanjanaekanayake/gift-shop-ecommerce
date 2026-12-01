import { HttpInterceptorFn } from '@angular/common/http';
import { InjectionToken, inject } from '@angular/core';

/**
 * Where the backend is, for requests made while rendering on the server. In the browser it is
 * empty: "/api/..." goes to the same site (the dev-server proxy, or Nginx in production).
 */
export const API_ORIGIN = new InjectionToken<string>('API_ORIGIN', { factory: () => '' });

/** Prefixes "/api/..." with {@link API_ORIGIN} when one is set (server-side rendering). */
export const apiOriginInterceptor: HttpInterceptorFn = (request, next) => {
  const origin = inject(API_ORIGIN);
  if (origin && request.url.startsWith('/api/')) {
    return next(request.clone({ url: origin + request.url }));
  }
  return next(request);
};
