import {
  AngularNodeAppEngine,
  createNodeRequestHandler,
  isMainModule,
  writeResponseToNodeResponse,
} from '@angular/ssr/node';
import express from 'express';
import { join } from 'node:path';

const browserDistFolder = join(import.meta.dirname, '../browser');

const app = express();

/** Pages with a shopper's own data (rendered in the browser); never cached by a CDN. */
const PERSONAL_PAGES = /^\/(bag|checkout|order|track)(\/|$)/;
const angularApp = new AngularNodeAppEngine();

/**
 * Health check for the SSR server (used by monitoring and the reverse proxy).
 */
app.get('/health', (_request, response) => {
  response.json({ status: 'UP' });
});

/**
 * Serve static files from /browser
 */
app.use(
  express.static(browserDistFolder, {
    maxAge: '1y',
    index: false,
    redirect: false,
  }),
);

/**
 * Handle all other requests by rendering the Angular application.
 */
app.use((req, res, next) => {
  angularApp
    .handle(req)
    .then((response) => {
      if (!response) {
        return next();
      }
      // Public pages are the same for everyone, so a CDN (Cloudflare) may keep them for a minute;
      // admin changes show within a minute. Personal pages and errors are never shared.
      const shared = response.status === 200 && !PERSONAL_PAGES.test(req.path);
      response.headers.set('Cache-Control', shared ? 'public, max-age=0, s-maxage=60, stale-while-revalidate=300' : 'no-store');
      return writeResponseToNodeResponse(response, res);
    })
    .catch(next);
});

/**
 * Start the server if this module is the main entry point, or it is ran via PM2.
 * The server listens on the port defined by the `PORT` environment variable, or defaults to 4000.
 */
if (isMainModule(import.meta.url) || process.env['pm_id']) {
  const port = process.env['PORT'] || 4000;
  app.listen(port, (error) => {
    if (error) {
      throw error;
    }

    console.log(`Node Express server listening on http://localhost:${port}`);
  });
}

/**
 * Request handler used by the Angular CLI (for dev-server and during build) or Firebase Cloud Functions.
 */
export const reqHandler = createNodeRequestHandler(app);
