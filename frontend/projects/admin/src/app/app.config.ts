import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { sessionExpiryInterceptor } from './auth/session-expiry.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // Angular copies the XSRF-TOKEN cookie into the X-XSRF-TOKEN header on POST/PUT/DELETE.
    provideHttpClient(withFetch(), withInterceptors([sessionExpiryInterceptor])),
  ],
};
