import { Component, input } from '@angular/core';
import { CustomerOrder } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';

const DAY = new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
const MOMENT = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  hour: 'numeric',
  minute: '2-digit',
  timeZone: 'Asia/Colombo',
});

/** An order as its customer sees it: status, timeline, delivery, gifts and money. */
@Component({
  selector: 'shop-order-details',
  template: `
    @let order = this.order();
    <div class="grid items-start gap-6 lg:grid-cols-[1fr_340px]">
      <div class="grid gap-6">
        <section class="shop-panel" aria-labelledby="status-heading">
          <div class="shop-eyebrow">Order {{ order.orderNumber }}</div>
          <h2 id="status-heading" class="mt-2 font-serif text-[28px] font-medium text-cocoa">{{ order.statusLabel }}</h2>
          <ol class="mt-4 grid gap-3 border-l-2 border-line pl-5 text-sm">
            @for (step of order.timeline; track $index) {
              <li class="relative">
                <span class="absolute -left-[27px] top-1 size-3 rounded-full" [class]="$last ? 'bg-rose' : 'bg-[#d8c6bb]'" aria-hidden="true"></span>
                <strong class="font-medium text-cocoa">{{ step.label }}</strong>
                <span class="ml-2 text-xs text-muted">{{ moment(step.at) }}</span>
              </li>
            }
          </ol>
        </section>

        <section class="shop-panel" aria-labelledby="delivery-heading">
          <h2 id="delivery-heading" class="font-serif text-2xl text-cocoa">Delivery</h2>
          <p class="mt-2 text-sm leading-6 text-[#6e5750]">
            <strong class="text-cocoa">{{ order.recipientName }}</strong><br />
            {{ order.addressLine1 }}<br />
            @if (order.addressLine2) {
              {{ order.addressLine2 }}<br />
            }
            {{ order.city }} · {{ order.zoneName }}
          </p>
          <p class="mt-3 text-sm text-cocoa">
            {{ day(order.deliveryDate) }}
            @if (order.deliveryWindowLabel) {
              · {{ order.deliveryWindowLabel }}
            }
          </p>
          @if (order.giftWrap || order.giftMessage) {
            <p class="mt-3 text-sm text-[#6e5750]">
              @if (order.giftWrap) {
                Gift wrapped.
              }
              @if (order.giftMessage) {
                Message: “{{ order.giftMessage }}”
              }
            </p>
          }
        </section>
      </div>

      <aside class="shop-panel" aria-label="What you ordered">
        <h2 class="font-serif text-2xl text-cocoa">Gifts</h2>
        <ul class="mt-3 divide-y divide-line text-sm">
          @for (line of order.lines; track $index) {
            <li class="flex justify-between gap-3 py-2">
              <span>{{ line.quantity }} × {{ line.productName }}</span>
              <span class="whitespace-nowrap">{{ rupees(line.lineTotal) }}</span>
            </li>
          }
        </ul>
        <dl class="mt-3 grid gap-1.5 border-t border-line pt-3 text-sm">
          <div class="flex justify-between"><dt>Subtotal</dt><dd>{{ rupees(order.subtotal) }}</dd></div>
          @if (order.giftWrapFee > 0) {
            <div class="flex justify-between"><dt>Gift wrapping</dt><dd>{{ rupees(order.giftWrapFee) }}</dd></div>
          }
          <div class="flex justify-between"><dt>Delivery</dt><dd>{{ order.deliveryFee === 0 ? 'Free' : rupees(order.deliveryFee) }}</dd></div>
          <div class="mt-1 flex justify-between border-t border-line pt-2 text-base font-semibold"><dt>Total</dt><dd>{{ rupees(order.grandTotal) }}</dd></div>
        </dl>
        <p class="mt-2 text-xs text-muted">
          {{ order.paymentMethod }}
          @if (order.cancelled) {
            · nothing to pay
          } @else if (order.paid) {
            · paid, thank you
          } @else {
            · please have {{ rupees(order.grandTotal) }} ready
          }
        </p>
      </aside>
    </div>
  `,
})
export class OrderDetails {
  readonly order = input.required<CustomerOrder>();
  protected readonly rupees = formatRupees;

  protected day(isoDate: string): string {
    return DAY.format(new Date(isoDate + 'T00:00:00Z'));
  }

  protected moment(instant: string): string {
    return MOMENT.format(new Date(instant));
  }
}
