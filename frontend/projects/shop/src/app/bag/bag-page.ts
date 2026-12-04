import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BagItem, CheckoutApi, ShopSettings } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { catchError, of } from 'rxjs';
import { BagStore } from './bag-store';

/** /bag: what the shopper has chosen, quantities, and the way to checkout. Rendered in the browser (it is personal). */
@Component({
  selector: 'shop-bag-page',
  imports: [RouterLink],
  template: `
    <h1 class="mt-8 font-serif text-[36px] font-medium text-cocoa md:text-[44px]">Your bag</h1>

    @if (bag(); as current) {
      @if (current.items.length === 0) {
        <div class="shop-panel mt-6 text-center">
          <p class="font-serif text-2xl text-cocoa">Your bag is empty</p>
          <p class="mt-1 text-sm text-muted">Find something lovely for someone special.</p>
          <a routerLink="/shop" class="shop-button mt-5">Browse gifts</a>
        </div>
      } @else {
        <div class="mt-6 grid items-start gap-6 lg:grid-cols-[1fr_340px]">
          <ul class="shop-panel divide-y divide-line !p-0" aria-label="Gifts in your bag">
            @for (item of current.items; track item.id) {
              <li class="flex gap-4 p-4 sm:p-5">
                <a [routerLink]="['/product', item.slug]" class="grid size-20 shrink-0 place-items-center overflow-hidden rounded bg-cream text-3xl no-underline">
                  @if (item.imageUrl) {
                    <img [src]="item.imageUrl" [alt]="item.name" width="80" height="80" class="size-full object-cover" />
                  } @else {
                    <span aria-hidden="true">🎁</span>
                  }
                </a>
                <div class="min-w-0 flex-1">
                  <a [routerLink]="['/product', item.slug]" class="font-serif text-lg text-cocoa no-underline hover:text-rose">{{ item.name }}</a>
                  <p class="text-sm text-muted">{{ rupees(item.price) }} each</p>
                  @if (item.problem) {
                    <p class="mt-1 text-sm text-[#8a3a3a]" role="alert">{{ item.problem }}</p>
                  }
                  <div class="mt-2 flex flex-wrap items-center gap-3">
                    @if (item.maxQuantity > 0) {
                      <label class="flex items-center gap-2 text-xs text-muted">
                        Quantity
                        <select class="shop-input !w-20 !py-1.5" [disabled]="busy()"
                          (change)="changeQuantity(item, +$any($event.target).value)">
                          @for (choice of choicesFor(item); track choice) {
                            <option [value]="choice" [selected]="choice === item.quantity">{{ choice }}</option>
                          }
                        </select>
                      </label>
                    }
                    <button type="button" class="text-xs text-muted underline hover:text-rose" [disabled]="busy()" (click)="remove(item)">
                      Remove
                    </button>
                  </div>
                </div>
                <div class="text-right text-sm font-semibold text-cocoa">{{ rupees(item.lineTotal) }}</div>
              </li>
            }
          </ul>

          <aside class="shop-panel" aria-label="Summary">
            <div class="flex justify-between text-sm"><span>Subtotal</span><strong>{{ rupees(current.subtotal) }}</strong></div>
            <p class="mt-2 text-xs leading-5 text-muted">
              @if (freeDeliveryGap(); as gap) {
                Add {{ rupees(gap) }} more for free delivery.
              } @else if (settings()?.freeDeliveryThreshold) {
                Your order qualifies for free delivery.
              }
              Delivery fee and gift wrapping are added at checkout. Pay in cash when your gift arrives.
            </p>
            @if (problem(); as message) {
              <p class="mt-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</p>
            }
            @if (current.readyForCheckout && settings()?.orderingOpen !== false) {
              <a routerLink="/checkout" class="shop-button mt-5 w-full">Checkout</a>
            } @else if (settings()?.orderingOpen === false) {
              <p class="mt-4 text-sm text-[#8a3a3a]">We're not taking orders right now. Please come back soon.</p>
            } @else {
              <button type="button" class="shop-button mt-5 w-full" disabled>Checkout</button>
              <p class="mt-2 text-xs text-muted">Please fix the items marked above first.</p>
            }
            <a routerLink="/shop" class="mt-3 block text-center text-xs text-muted hover:text-rose">Continue shopping</a>
          </aside>
        </div>
      }
    } @else {
      <p class="mt-6 text-sm text-muted">Opening your bag…</p>
    }
  `,
})
export class BagPage {
  private readonly store = inject(BagStore);
  protected readonly bag = this.store.bag;
  protected readonly busy = signal(false);
  protected readonly problem = signal<string | null>(null);
  protected readonly rupees = formatRupees;

  protected readonly settings = toSignal<ShopSettings | null>(
    inject(CheckoutApi).shopSettings().pipe(catchError(() => of(null))),
    { initialValue: null },
  );

  protected readonly freeDeliveryGap = computed(() => {
    const threshold = this.settings()?.freeDeliveryThreshold ?? 0;
    const subtotal = this.bag()?.subtotal ?? 0;
    return threshold > 0 && subtotal < threshold ? threshold - subtotal : null;
  });

  constructor() {
    // Fresh prices and stock every time the bag is opened.
    void this.store.load();
  }

  protected choicesFor(item: BagItem): number[] {
    const most = Math.max(item.maxQuantity, item.quantity);
    return Array.from({ length: most }, (_, index) => index + 1);
  }

  protected changeQuantity(item: BagItem, quantity: number): Promise<void> {
    return this.run(() => this.store.changeQuantity(item.id, quantity));
  }

  protected remove(item: BagItem): Promise<void> {
    return this.run(() => this.store.remove(item.id));
  }

  private async run(change: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    this.problem.set(null);
    try {
      await change();
    } catch (error) {
      this.problem.set((error as Error).message);
      await this.store.load();
    } finally {
      this.busy.set(false);
    }
  }
}
