import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CheckoutApi, CustomerOrder } from '@giftshop/api-client';
import { catchError, combineLatest, map, of, switchMap } from 'rxjs';
import { OrderDetails } from './order-details';

type OrderLookup =
  | { state: 'loading' }
  | { state: 'found'; order: CustomerOrder; justPlaced: boolean }
  | { state: 'not-found' }
  | { state: 'unavailable' };

/**
 * /order/AC-10001?t=… : the private order link from checkout and the emails. With ?placed=1 it also
 * thanks the customer. Rendered in the browser (personal data never goes through the server renderer).
 */
@Component({
  selector: 'shop-order-page',
  imports: [RouterLink, OrderDetails],
  template: `
    @switch (lookup().state) {
      @case ('found') {
        @if (found(); as result) {
          @if (result.justPlaced) {
            <div class="mt-8 text-center">
              <div class="text-4xl" aria-hidden="true">🎁</div>
              <h1 class="mt-2 font-serif text-[36px] font-medium text-cocoa md:text-[44px]">Thank you!</h1>
              <p class="mt-2 text-sm text-muted">
                Your order {{ result.order.orderNumber }} is placed. We've emailed you a confirmation with a link to this page.
              </p>
            </div>
          } @else {
            <h1 class="mt-8 font-serif text-[36px] font-medium text-cocoa">Your order</h1>
          }
          <div class="mt-6"><shop-order-details [order]="result.order" /></div>
        }
      }
      @case ('not-found') {
        <div class="py-16 text-center">
          <h1 class="font-serif text-4xl text-cocoa">We couldn't open this order</h1>
          <p class="mt-3 text-sm text-muted">The link may be incomplete. You can still find it with your order number.</p>
          <a routerLink="/track" class="shop-button mt-6">Track an order</a>
        </div>
      }
      @case ('unavailable') {
        <p class="shop-panel my-16 text-sm text-muted">This page is taking a little break. Please try again in a moment.</p>
      }
      @default {
        <p class="mt-8 text-sm text-muted">Opening your order…</p>
      }
    }
  `,
})
export class OrderPage {
  private readonly api = inject(CheckoutApi);
  private readonly route = inject(ActivatedRoute);

  protected readonly lookup = toSignal(
    combineLatest([this.route.paramMap, this.route.queryParamMap]).pipe(
      switchMap(([params, query]) =>
        this.api.orderByLink(params.get('orderNumber') ?? '', query.get('t') ?? '').pipe(
          map((order): OrderLookup => ({ state: 'found', order, justPlaced: query.get('placed') === '1' })),
          catchError((error: unknown) =>
            of<OrderLookup>(
              error instanceof HttpErrorResponse && (error.status === 404 || error.status === 400)
                ? { state: 'not-found' }
                : { state: 'unavailable' },
            ),
          ),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as OrderLookup },
  );

  protected found(): Extract<OrderLookup, { state: 'found' }> | null {
    const lookup = this.lookup();
    return lookup.state === 'found' ? lookup : null;
  }

  constructor() {
    inject(Title).setTitle("Your order | Aachi's");
  }
}
