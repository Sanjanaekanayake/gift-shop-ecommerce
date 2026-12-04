import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { OrderAdminApi, OrderOverview } from '@giftshop/api-client';
import { catchError, of } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { colomboToday } from '../orders/order-labels';

/** Landing page after sign-in: what needs doing today, and the way to each section. */
@Component({
  selector: 'admin-dashboard-page',
  imports: [RouterLink],
  template: `
    <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Dashboard</div>
    <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">Welcome, {{ user()?.firstName }}.</h1>

    @if (overview(); as counts) {
      <div class="mt-6 grid grid-cols-2 gap-3 md:grid-cols-4">
        <a routerLink="/orders" [queryParams]="{ status: 'PLACED' }" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums" [class.text-rose]="counts.newOrders > 0">{{ counts.newOrders }}</strong>
          <span class="text-sm text-muted">New orders to confirm</span>
        </a>
        <a routerLink="/orders" [queryParams]="{ status: 'CONFIRMED' }" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums">{{ counts.toPack }}</strong>
          <span class="text-sm text-muted">To pack</span>
        </a>
        <a routerLink="/orders" [queryParams]="{ deliveryDate: today }" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums">{{ counts.toDeliverToday }}</strong>
          <span class="text-sm text-muted">To deliver today</span>
        </a>
        <a routerLink="/orders" [queryParams]="{ status: 'PACKED' }" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums">{{ counts.waitingForRider }}</strong>
          <span class="text-sm text-muted">Packed, waiting for a rider</span>
        </a>
        <a routerLink="/orders" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums">{{ counts.outForDelivery }}</strong>
          <span class="text-sm text-muted">Out for delivery</span>
        </a>
        <a routerLink="/orders" [queryParams]="{ status: 'ALL' }" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums" [class.text-rose]="counts.cashToFollowUp > 0">{{ counts.cashToFollowUp }}</strong>
          <span class="text-sm text-muted">Cash to collect or hand in</span>
        </a>
        <a routerLink="/products" class="rounded border border-line bg-white p-4 text-cocoa no-underline hover:bg-cream">
          <strong class="block text-3xl font-semibold tabular-nums" [class.text-rose]="counts.productsRunningLow > 0">{{ counts.productsRunningLow }}</strong>
          <span class="text-sm text-muted">Products running low</span>
        </a>
      </div>
    } @else if (overviewFailed()) {
      <p class="mt-6 rounded border border-line bg-white p-4 text-sm text-muted">Today's numbers could not be loaded.</p>
    }

    <div class="mt-8 grid gap-4 sm:grid-cols-3">
      @for (section of sections; track section.path) {
        <a [routerLink]="section.path" class="block rounded border border-line bg-white p-5 text-cocoa no-underline hover:bg-cream">
          <strong class="font-serif text-xl font-semibold">{{ section.title }}</strong>
          <span class="mt-1 block text-sm text-muted">{{ section.text }}</span>
        </a>
      }
    </div>
  `,
})
export class DashboardPage {
  protected readonly user = inject(AuthService).signedInUser;
  protected readonly today = colomboToday();
  private readonly loaded = toSignal<OrderOverview | null | 'failed'>(
    inject(OrderAdminApi).overview().pipe(catchError(() => of('failed' as const))),
    { initialValue: null },
  );
  protected overview(): OrderOverview | null {
    const loaded = this.loaded();
    return loaded && loaded !== 'failed' ? loaded : null;
  }
  protected overviewFailed(): boolean {
    return this.loaded() === 'failed';
  }

  protected readonly sections = [
    { path: '/orders', title: 'Orders', text: 'Confirm, pack, deliver and record the cash.' },
    { path: '/products', title: 'Products', text: 'What the shop sells: prices, pictures and stock.' },
    { path: '/categories', title: 'Categories', text: 'Shop sections on the home page and in the menu.' },
    { path: '/occasions', title: 'Occasions', text: 'Birthdays, anniversaries and other reasons to give.' },
    { path: '/banners', title: 'Banners', text: 'The welcome and offers on the home page.' },
    { path: '/delivery', title: 'Delivery', text: 'Areas, fees and days without delivery.' },
  ];
}
