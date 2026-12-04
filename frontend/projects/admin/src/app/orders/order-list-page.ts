import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButton } from '@angular/material/button';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminOrderPage, OrderAdminApi } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { catchError, map, of, startWith, switchMap } from 'rxjs';
import { problemMessage } from '../shared/problem-details';
import { DELIVERY_STATUS, ORDER_FILTERS, ORDER_STATUS, PAYMENT_STATUS, colomboToday, deliveryDay, moment } from './order-labels';

type ListState = { state: 'loading' } | { state: 'loaded'; page: AdminOrderPage } | { state: 'failed'; message: string };

/** /orders: orders to work on, filtered by status, delivery date and search. Filters live in the address. */
@Component({
  selector: 'admin-order-list-page',
  imports: [RouterLink, MatButton, MatFormField, MatLabel, MatInput, MatProgressBar],
  template: `
    <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Orders</div>
    <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">Orders</h1>
    <p class="mt-2 max-w-xl text-sm leading-relaxed text-muted">
      "To do" shows every order that is not completed or cancelled, by delivery date.
    </p>

    <div class="mt-5 flex flex-wrap gap-2" role="group" aria-label="Show orders by status">
      @for (filter of filters; track filter.value) {
        <a
          routerLink="."
          [queryParams]="{ status: filter.value === 'OPEN' ? null : filter.value, page: null }"
          queryParamsHandling="merge"
          class="rounded-full border px-3 py-1 text-sm no-underline"
          [class]="query().status === filter.value ? 'border-cocoa bg-cocoa text-white' : 'border-line bg-white text-cocoa hover:bg-cream'"
          [attr.aria-current]="query().status === filter.value ? 'true' : null"
          >{{ filter.label }}</a
        >
      }
    </div>

    <div class="mt-3 flex flex-wrap items-center gap-3">
      <mat-form-field class="w-full sm:w-72">
        <mat-label>Search number, name, phone or email</mat-label>
        <input matInput type="search" #search [value]="query().q" (keyup.enter)="setQuery({ q: search.value || null })" />
      </mat-form-field>
      <mat-form-field class="w-44">
        <mat-label>Delivery date</mat-label>
        <input matInput type="date" [value]="query().deliveryDate" (change)="setQuery({ deliveryDate: $any($event.target).value || null })" />
      </mat-form-field>
      <button matButton="outlined" type="button" (click)="setQuery({ deliveryDate: today })">Today</button>
      @if (query().deliveryDate || query().q) {
        <button matButton type="button" (click)="setQuery({ deliveryDate: null, q: null })">Clear</button>
      }
    </div>

    <div class="h-1">
      @if (result().state === 'loading') {
        <mat-progress-bar mode="indeterminate" aria-label="Loading" />
      }
    </div>

    @switch (result().state) {
      @case ('failed') {
        <p class="mt-3 rounded border border-line bg-white p-5 text-sm" role="alert">{{ failure() }}</p>
      }
      @case ('loaded') {
        @if (page(); as list) {
          @if (list.items.length === 0) {
            <p class="mt-3 rounded border border-dashed border-line bg-white p-8 text-center text-sm text-muted">No orders here.</p>
          } @else {
            <ul class="mt-3 divide-y divide-line overflow-hidden rounded border border-line bg-white" aria-label="Orders">
              @for (order of list.items; track order.id) {
                <li>
                  <a [routerLink]="['/orders', order.id]" class="grid gap-2 px-4 py-3 text-cocoa no-underline hover:bg-cream sm:grid-cols-[120px_1fr_auto] sm:items-center">
                    <div>
                      <strong class="block">{{ order.orderNumber }}</strong>
                      <span class="text-xs text-muted">{{ moment(order.placedAt) }}</span>
                    </div>
                    <div class="min-w-0">
                      <div class="truncate text-sm">
                        For <strong>{{ order.recipientName }}</strong> · {{ order.zoneName }} ·
                        {{ deliveryDay(order.deliveryDate) }}
                      </div>
                      <div class="truncate text-xs text-muted">From {{ order.buyerName }} · {{ order.itemCount }} {{ order.itemCount === 1 ? 'item' : 'items' }}</div>
                      <div class="mt-1 flex flex-wrap gap-1.5 text-[11px]">
                        <span class="rounded-sm px-1.5 py-0.5" [class]="orderStatus[order.status].badge">{{ orderStatus[order.status].label }}</span>
                        <span class="rounded-sm px-1.5 py-0.5" [class]="deliveryStatus[order.deliveryStatus].badge">{{ deliveryStatus[order.deliveryStatus].label }}</span>
                        <span class="rounded-sm px-1.5 py-0.5" [class]="paymentStatus[order.paymentStatus].badge">{{ paymentStatus[order.paymentStatus].label }}</span>
                      </div>
                    </div>
                    <strong class="text-sm sm:text-right">{{ rupees(order.grandTotal) }}</strong>
                  </a>
                </li>
              }
            </ul>
            @if (list.totalPages > 1) {
              <div class="mt-4 flex items-center justify-center gap-4 text-sm">
                <button matButton type="button" [disabled]="list.page === 0" (click)="setQuery({ page: list.page === 1 ? null : list.page })">← Previous</button>
                <span class="text-muted">Page {{ list.page + 1 }} of {{ list.totalPages }}</span>
                <button matButton type="button" [disabled]="list.page + 1 >= list.totalPages" (click)="setQuery({ page: list.page + 2 })">Next →</button>
              </div>
            }
          }
        }
      }
    }
  `,
})
export class OrderListPage {
  private readonly api = inject(OrderAdminApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly filters = ORDER_FILTERS;
  protected readonly orderStatus = ORDER_STATUS;
  protected readonly deliveryStatus = DELIVERY_STATUS;
  protected readonly paymentStatus = PAYMENT_STATUS;
  protected readonly rupees = formatRupees;
  protected readonly deliveryDay = deliveryDay;
  protected readonly moment = moment;
  protected readonly today = colomboToday();

  private readonly query$ = this.route.queryParamMap.pipe(
    map((params) => ({
      status: params.get('status') ?? 'OPEN',
      deliveryDate: params.get('deliveryDate') ?? '',
      q: params.get('q') ?? '',
      page: Math.max(0, (Number.parseInt(params.get('page') ?? '1', 10) || 1) - 1),
    })),
  );
  protected readonly query = toSignal(this.query$, { requireSync: true });

  protected readonly result = toSignal(
    this.query$.pipe(
      switchMap((query) =>
        this.api.list({ status: query.status, deliveryDate: query.deliveryDate, q: query.q, page: query.page }).pipe(
          map((page): ListState => ({ state: 'loaded', page })),
          catchError((error: unknown) =>
            of<ListState>({ state: 'failed', message: problemMessage(error, 'The orders could not be loaded. Please try again.') }),
          ),
          startWith<ListState>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as ListState },
  );

  protected page(): AdminOrderPage | null {
    const result = this.result();
    return result.state === 'loaded' ? result.page : null;
  }

  protected failure(): string {
    const result = this.result();
    return result.state === 'failed' ? result.message : '';
  }

  protected setQuery(changes: Record<string, string | number | null>): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { page: null, ...changes },
      queryParamsHandling: 'merge',
    });
  }
}
