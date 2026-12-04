import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AdminOrder, OrderAdminApi } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { problemMessage } from '../shared/problem-details';
import { deliveryDay } from './order-labels';

/**
 * /orders/:id/packing-slip — printed for the parcel. The top part goes in the box (without prices when
 * the customer asked), the bottom part is the rider's copy with the cash to collect.
 */
@Component({
  selector: 'admin-packing-slip-page',
  template: `
    <div class="mx-auto max-w-2xl bg-white p-8 text-cocoa print:p-0">
      @if (problem(); as message) {
        <p role="alert">{{ message }}</p>
      } @else if (order(); as current) {
        <div class="mb-6 flex justify-end gap-3 print:hidden">
          <button type="button" class="rounded border border-cocoa px-4 py-2 text-sm" (click)="print()">Print</button>
        </div>

        <section class="border border-line p-6">
          <div class="flex items-baseline justify-between">
            <div class="font-serif text-3xl font-bold">Aachi<span class="text-rose">'s</span></div>
            <div class="text-sm">{{ current.orderNumber }}</div>
          </div>
          <p class="mt-1 text-xs text-muted">Chocolates, gifts &amp; little joys</p>

          <h1 class="mt-6 font-serif text-2xl">For {{ current.recipientName }}</h1>
          @if (current.giftMessage) {
            <p class="mt-3 border-l-2 border-gold pl-4 font-serif text-xl italic">“{{ current.giftMessage }}”</p>
          }

          <table class="mt-6 w-full text-sm">
            <thead>
              <tr class="border-b border-line text-left text-xs uppercase tracking-wide text-muted">
                <th class="py-1">Item</th>
                <th class="py-1 text-right">Qty</th>
                @if (!current.hidePrices) {
                  <th class="py-1 text-right">Price</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (line of current.lines; track $index) {
                <tr class="border-b border-line">
                  <td class="py-1.5">{{ line.productName }}</td>
                  <td class="py-1.5 text-right">{{ line.quantity }}</td>
                  @if (!current.hidePrices) {
                    <td class="py-1.5 text-right">{{ rupees(line.lineTotal) }}</td>
                  }
                </tr>
              }
            </tbody>
          </table>
          @if (!current.hidePrices) {
            <p class="mt-2 text-right text-sm font-semibold">Total {{ rupees(current.grandTotal) }}</p>
          }
          @if (current.giftWrap) {
            <p class="mt-4 text-xs text-muted">Gift wrapped with love.</p>
          }
        </section>

        <div class="my-6 border-t border-dashed border-cocoa/40 text-center text-[10px] uppercase tracking-widest text-muted print:my-4">
          cut here · rider's copy
        </div>

        <section class="border border-line p-6 text-sm">
          <div class="flex justify-between">
            <strong>{{ current.orderNumber }}</strong>
            <span>{{ deliveryDay(current.deliveryDate) }} · {{ current.deliveryWindowLabel ?? 'Any time' }}</span>
          </div>
          <p class="mt-3 leading-6">
            <strong>{{ current.recipientName }}</strong> · {{ current.recipientPhone }}<br />
            {{ address(current) }}
            @if (current.landmark) { <br />Landmark: {{ current.landmark }} }
          </p>
          @if (current.deliveryNotes) {
            <p class="mt-2">Note: {{ current.deliveryNotes }}</p>
          }
          <p class="mt-2">Ordered by {{ current.buyerName }} · {{ current.buyerPhone }}</p>
          <p class="mt-4 text-lg font-semibold">Collect in cash: {{ rupees(current.grandTotal) }}</p>
        </section>
      } @else {
        <p>Loading…</p>
      }
    </div>
  `,
})
export class PackingSlipPage implements OnInit {
  private readonly api = inject(OrderAdminApi);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  protected readonly order = signal<AdminOrder | null>(null);
  protected readonly problem = signal<string | null>(null);
  protected readonly rupees = formatRupees;
  protected readonly deliveryDay = deliveryDay;

  async ngOnInit(): Promise<void> {
    try {
      this.order.set(await firstValueFrom(this.api.get(this.id)));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The order could not be loaded.'));
    }
  }

  /** "12 Flower Road, Apartment 3, Colombo (Colombo 7)" */
  protected address(order: AdminOrder): string {
    const parts = [order.addressLine1, order.addressLine2, order.city].filter((part) => !!part);
    return `${parts.join(", ")} (${order.zoneName})`;
  }

  protected print(): void {
    window.print();
  }
}
