import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { providePrimeNG } from 'primeng/config';
import Aura from '@primeuix/themes/aura';
import { routes } from './app.routes';
import { sessionExpiryInterceptor } from './auth/session-expiry.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // Angular copies the XSRF-TOKEN cookie into the X-XSRF-TOKEN header on POST/PUT/DELETE.
    provideHttpClient(withFetch(), withInterceptors([sessionExpiryInterceptor])),
    // Default Aura preset for now; a brand preset (cocoa/rose/gold) comes later.
    providePrimeNG({
      theme: {
        preset: Aura,
        options: { cssLayer: { name: 'primeng', order: 'theme, base, primeng, components, utilities' } },
      },
    }),
  ],
};
