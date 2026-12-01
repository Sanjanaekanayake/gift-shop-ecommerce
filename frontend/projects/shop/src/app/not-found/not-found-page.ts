import { Component, RESPONSE_INIT, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Any unknown address. Answers with HTTP 404 when rendered on the server. */
@Component({
  selector: 'shop-not-found-page',
  imports: [RouterLink],
  template: `
    <div class="py-20 text-center">
      <h1 class="font-serif text-4xl text-cocoa">This page has wandered off</h1>
      <p class="mt-3 text-sm text-muted">The link may be old, or the page has moved.</p>
      <a routerLink="/" class="mt-6 inline-block text-xs uppercase tracking-[0.1em] text-cocoa">Back to the shop</a>
    </div>
  `,
})
export class NotFoundPage {
  constructor() {
    const response = inject(RESPONSE_INIT, { optional: true });
    if (response) {
      response.status = 404;
    }
  }
}
