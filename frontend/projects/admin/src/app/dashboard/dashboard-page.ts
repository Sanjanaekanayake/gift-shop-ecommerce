import { Component, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';

/** Landing page after sign-in. Catalogue and order screens are added in later stages. */
@Component({
  selector: 'admin-dashboard-page',
  template: `
    <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Dashboard</div>
    <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">
      Welcome, {{ user()?.firstName }}.
    </h1>
    <p class="mt-3 max-w-xl text-sm leading-relaxed text-muted">
      Catalogue, orders and delivery management will appear here as they are built.
    </p>
  `,
})
export class DashboardPage {
  protected readonly user = inject(AuthService).signedInUser;
}
