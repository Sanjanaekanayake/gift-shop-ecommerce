import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../auth/auth.service';

/** Landing page after sign-in. Orders and delivery screens are added in later stages. */
@Component({
  selector: 'admin-dashboard-page',
  imports: [RouterLink],
  template: `
    <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Dashboard</div>
    <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">
      Welcome, {{ user()?.firstName }}.
    </h1>
    <p class="mt-3 max-w-xl text-sm leading-relaxed text-muted">
      Manage what the shop sells and how it is organised. Orders and delivery management will appear here as they are built.
    </p>

    <div class="mt-8 grid gap-4 sm:grid-cols-3">
      <a routerLink="/products" class="block rounded border border-line bg-white p-5 text-cocoa no-underline hover:bg-cream">
        <strong class="font-serif text-xl font-semibold">Products</strong>
        <span class="mt-1 block text-sm text-muted">What the shop sells: prices, pictures and stock.</span>
      </a>
      <a routerLink="/categories" class="block rounded border border-line bg-white p-5 text-cocoa no-underline hover:bg-cream">
        <strong class="font-serif text-xl font-semibold">Categories</strong>
        <span class="mt-1 block text-sm text-muted">Shop sections on the home page and in the menu.</span>
      </a>
      <a routerLink="/occasions" class="block rounded border border-line bg-white p-5 text-cocoa no-underline hover:bg-cream">
        <strong class="font-serif text-xl font-semibold">Occasions</strong>
        <span class="mt-1 block text-sm text-muted">Birthdays, anniversaries and other reasons to give.</span>
      </a>
    </div>
  `,
})
export class DashboardPage {
  protected readonly user = inject(AuthService).signedInUser;
}
