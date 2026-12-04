import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AdminOrder, OrderAction, OrderAdminApi } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { Observable, firstValueFrom } from 'rxjs';
import { problemMessage } from '../shared/problem-details';
import { openCourier, openOrderStep } from './order-dialogs';
import { DELIVERY_STATUS, ORDER_STATUS, PAYMENT_STATUS, deliveryDay, historyLabel, moment } from './order-labels';

/** Buttons for the next steps, in the order they usually happen. */
const ACTION_BUTTONS: { action: OrderAction; label: string; primary?: boolean }[] = [
  { action: 'CONFIRM', label: 'Confirm order', primary: true },
  { action: 'PACK', label: 'Mark packed', primary: true },
  { action: 'DISPATCH', label: 'Send out for delivery', primary: true },
  { action: 'MARK_DELIVERED', label: 'Mark delivered', primary: true },
  { action: 'CASH_COLLECTED', label: 'Cash collected', primary: true },
  { action: 'CASH_SETTLED', label: 'Cash received by the shop', primary: true },
  { action: 'ARRANGE_COURIER', label: 'Rider / courier details' },
  { action: 'MARK_FAILED', label: 'Delivery failed' },
  { action: 'MARK_RETURNED', label: 'Returned to shop' },
  { action: 'WRITE_OFF', label: 'Write off' },
  { action: 'CANCEL', label: 'Cancel order' },
];

/** /orders/:id — everything about one order, and the buttons to move it along. */
@Component({
  selector: 'admin-order-detail-page',
  imports: [RouterLink, MatButton, MatProgressBar],
  template: `
    <a routerLink="/orders" class="text-sm text-muted no-underline hover:text-cocoa">← All orders</a>

    <div class="mt-4 h-1">
      @if (working()) {
        <mat-progress-bar mode="indeterminate" aria-label="Working" />
      }
    </div>

    @if (loadFailed(); as message) {
      <div class="mt-4 rounded border border-line bg-white p-5 text-sm" role="alert">{{ message }}</div>
    } @else if (order(); as current) {
      <div class="mt-2 flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 class="font-serif text-4xl font-semibold text-cocoa">{{ current.orderNumber }}</h1>
          <p class="mt-1 text-sm text-muted">Placed {{ moment(current.placedAt) }}</p>
          <div class="mt-2 flex flex-wrap gap-1.5 text-xs">
            <span class="rounded-sm px-2 py-0.5" [class]="orderStatus[current.status].badge">{{ orderStatus[current.status].label }}</span>
            <span class="rounded-sm px-2 py-0.5" [class]="deliveryStatus[current.delivery.status].badge">{{ deliveryStatus[current.delivery.status].label }}</span>
            <span class="rounded-sm px-2 py-0.5" [class]="paymentStatus[current.payment.status].badge">{{ paymentStatus[current.payment.status].label }}</span>
          </div>
        </div>
        <a matButton="outlined" [routerLink]="['/orders', current.id, 'packing-slip']" target="_blank">Packing slip</a>
      </div>

      @if (current.cancelReason) {
        <p class="mt-4 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]">Cancelled: {{ current.cancelReason }}</p>
      }
      @if (problem(); as message) {
        <p class="mt-4 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</p>
      }

      @if (current.actions.length > 0) {
        <div class="mt-5 flex flex-wrap gap-2" aria-label="Next steps">
          @for (button of buttonsFor(current); track button.action) {
            @if (button.primary) {
              <button matButton="filled" type="button" [disabled]="working()" (click)="run(button.action, current)">{{ button.label }}</button>
            } @else {
              <button matButton="outlined" type="button" [disabled]="working()" (click)="run(button.action, current)">{{ button.label }}</button>
            }
          }
        </div>
      }

      <div class="mt-6 grid items-start gap-6 lg:grid-cols-[1fr_340px]">
        <div class="grid gap-6">
          <section class="rounded border border-line bg-white p-5">
            <h2 class="font-serif text-2xl text-cocoa">Delivery</h2>
            <div class="mt-3 grid gap-4 text-sm sm:grid-cols-2">
              <div>
                <div class="text-xs uppercase tracking-wide text-muted">Recipient</div>
                <p class="mt-1 leading-6">
                  <strong>{{ current.recipientName }}</strong> · <a [href]="'tel:' + current.recipientPhone">{{ current.recipientPhone }}</a><br />
                  {{ current.addressLine1 }}<br />
                  @if (current.addressLine2) { {{ current.addressLine2 }}<br /> }
                  {{ current.city }} · {{ current.zoneName }}
                  @if (current.landmark) { <br /><span class="text-muted">Landmark: {{ current.landmark }}</span> }
                </p>
              </div>
              <div>
                <div class="text-xs uppercase tracking-wide text-muted">When</div>
                <p class="mt-1">{{ deliveryDay(current.deliveryDate) }} · {{ current.deliveryWindowLabel ?? 'Any time' }}</p>
                @if (current.deliveryNotes) {
                  <p class="mt-1 text-muted">“{{ current.deliveryNotes }}”</p>
                }
                <div class="mt-3 text-xs uppercase tracking-wide text-muted">Rider / courier</div>
                <p class="mt-1">
                  @if (current.delivery.courierName || current.delivery.riderPhone) {
                    {{ current.delivery.courierName }}
                    @if (current.delivery.riderPhone) { · {{ current.delivery.riderPhone }} }
                    @if (current.delivery.trackingReference) { · ref {{ current.delivery.trackingReference }} }
                    @if (current.delivery.costToStore !== null) { · costs {{ rupees(current.delivery.costToStore) }} }
                  } @else {
                    <span class="text-muted">Not arranged yet</span>
                  }
                </p>
                @if (current.delivery.attempts > 0) {
                  <p class="mt-1 text-xs text-muted">Attempts: {{ current.delivery.attempts }}</p>
                }
              </div>
            </div>
            @if (current.giftWrap || current.giftMessage || current.hidePrices) {
              <div class="mt-4 rounded bg-cream p-3 text-sm">
                @if (current.giftWrap) { <strong>Gift wrap.</strong> }
                @if (current.hidePrices) { No prices in the box. }
                @if (current.giftMessage) { <p class="mt-1 font-serif text-lg">“{{ current.giftMessage }}”</p> }
              </div>
            }
          </section>

          <section class="rounded border border-line bg-white p-5">
            <h2 class="font-serif text-2xl text-cocoa">History</h2>
            <ol class="mt-3 grid gap-2 text-sm">
              @for (entry of current.history; track $index) {
                <li class="flex flex-wrap gap-x-2">
                  <span class="text-muted">{{ moment(entry.changedAt) }}</span>
                  <strong class="font-medium">{{ historyLabel(entry.lifecycle, entry.toStatus) }}</strong>
                  @if (entry.changedBy) { <span class="text-muted">by {{ entry.changedBy }}</span> }
                  @if (entry.note) { <span class="w-full pl-4 text-muted">“{{ entry.note }}”</span> }
                </li>
              }
            </ol>
          </section>
        </div>

        <aside class="grid gap-6">
          <section class="rounded border border-line bg-white p-5">
            <h2 class="font-serif text-2xl text-cocoa">Items</h2>
            <ul class="mt-3 divide-y divide-line text-sm">
              @for (line of current.lines; track $index) {
                <li class="flex justify-between gap-3 py-2">
                  <span>{{ line.quantity }} × {{ line.productName }}<br /><span class="text-xs text-muted">{{ line.sku }}</span></span>
                  <span class="whitespace-nowrap">{{ rupees(line.lineTotal) }}</span>
                </li>
              }
            </ul>
            <dl class="mt-3 grid gap-1 border-t border-line pt-3 text-sm">
              <div class="flex justify-between"><dt>Subtotal</dt><dd>{{ rupees(current.subtotal) }}</dd></div>
              <div class="flex justify-between"><dt>Gift wrap</dt><dd>{{ rupees(current.giftWrapFee) }}</dd></div>
              <div class="flex justify-between"><dt>Delivery</dt><dd>{{ rupees(current.deliveryFee) }}</dd></div>
              <div class="flex justify-between border-t border-line pt-1 font-semibold"><dt>Total (cash)</dt><dd>{{ rupees(current.grandTotal) }}</dd></div>
            </dl>
            @if (current.payment.collectedAmount !== null) {
              <p class="mt-2 text-xs text-muted">
                {{ rupees(current.payment.collectedAmount) }} collected
                @if (current.payment.collectedBy) { by {{ current.payment.collectedBy }} }
              </p>
            }
          </section>

          <section class="rounded border border-line bg-white p-5 text-sm">
            <h2 class="font-serif text-2xl text-cocoa">Customer</h2>
            <p class="mt-2 leading-6">
              <strong>{{ current.buyerName }}</strong><br />
              <a [href]="'tel:' + current.buyerPhone">{{ current.buyerPhone }}</a><br />
              <a [href]="'mailto:' + current.buyerEmail">{{ current.buyerEmail }}</a>
            </p>
          </section>
        </aside>
      </div>
    }
  `,
})
export class OrderDetailPage implements OnInit {
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  private readonly api = inject(OrderAdminApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly order = signal<AdminOrder | null>(null);
  protected readonly working = signal(true);
  protected readonly loadFailed = signal<string | null>(null);
  protected readonly problem = signal<string | null>(null);

  protected readonly orderStatus = ORDER_STATUS;
  protected readonly deliveryStatus = DELIVERY_STATUS;
  protected readonly paymentStatus = PAYMENT_STATUS;
  protected readonly rupees = formatRupees;
  protected readonly deliveryDay = deliveryDay;
  protected readonly moment = moment;
  protected readonly historyLabel = historyLabel;

  async ngOnInit(): Promise<void> {
    try {
      this.order.set(await firstValueFrom(this.api.get(this.id)));
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The order could not be loaded. Please try again.'));
    } finally {
      this.working.set(false);
    }
  }

  protected buttonsFor(order: AdminOrder) {
    return ACTION_BUTTONS.filter((button) => order.actions.includes(button.action));
  }

  protected async run(action: OrderAction, order: AdminOrder): Promise<void> {
    const id = order.id;
    const request = await this.requestFor(action, order);
    if (!request) {
      return;
    }
    this.working.set(true);
    this.problem.set(null);
    try {
      this.order.set(await firstValueFrom(request));
      this.snackBar.open('Saved.', undefined, { duration: 2500 });
    } catch (error) {
      this.problem.set(problemMessage(error, 'That did not work. Please reload the page and try again.'));
      try {
        this.order.set(await firstValueFrom(this.api.get(id)));
      } catch {
        // keep showing what we have
      }
    } finally {
      this.working.set(false);
    }
  }

  /** Asks for what the step needs, then gives the request to send (undefined when the admin backed out). */
  private async requestFor(action: OrderAction, order: AdminOrder): Promise<Observable<AdminOrder> | undefined> {
    const id = order.id;
    switch (action) {
      case 'CONFIRM':
        return this.api.confirm(id);
      case 'PACK':
        return this.api.pack(id);
      case 'DISPATCH':
        return this.api.dispatch(id);
      case 'CASH_SETTLED':
        return this.api.changePayment(id, { status: 'SETTLED' });
      case 'ARRANGE_COURIER': {
        const details = await firstValueFrom(openCourier(this.dialog, order));
        return details ? this.api.saveCourier(id, details) : undefined;
      }
      case 'MARK_DELIVERED': {
        const result = await firstValueFrom(
          openOrderStep(this.dialog, {
            title: 'Delivered',
            confirmLabel: 'Mark delivered',
            cash: { amountDue: order.grandTotal, askWhetherCollected: true },
            note: { label: 'Note (optional)', required: false, hint: 'For example who received it.' },
          }),
        );
        return result ? this.api.markDelivered(id, result) : undefined;
      }
      case 'CASH_COLLECTED': {
        const result = await firstValueFrom(
          openOrderStep(this.dialog, {
            title: 'Cash collected',
            confirmLabel: 'Save',
            cash: { amountDue: order.grandTotal, askWhetherCollected: false },
          }),
        );
        return result
          ? this.api.changePayment(id, { status: 'COLLECTED', amountCollected: result.amountCollected, collectedBy: result.collectedBy })
          : undefined;
      }
      case 'MARK_FAILED': {
        const result = await firstValueFrom(
          openOrderStep(this.dialog, {
            title: 'Delivery failed',
            message: 'The customer gets an email saying we will be in touch. You can send it out again later.',
            confirmLabel: 'Save',
            note: { label: 'What happened?', required: true, hint: 'For example "Nobody at home".' },
          }),
        );
        return result ? this.api.markDeliveryFailed(id, result.note) : undefined;
      }
      case 'MARK_RETURNED': {
        const result = await firstValueFrom(
          openOrderStep(this.dialog, {
            title: 'Returned to shop',
            message: 'The parcel is back. You can then cancel the order to put the stock back.',
            confirmLabel: 'Save',
            note: { label: 'Note (optional)', required: false },
          }),
        );
        return result ? this.api.markReturned(id, result.note) : undefined;
      }
      case 'WRITE_OFF': {
        const result = await firstValueFrom(
          openOrderStep(this.dialog, {
            title: 'Write off the money',
            message: 'Use this when the cash for this order will not be collected.',
            confirmLabel: 'Write off',
            danger: true,
            note: { label: 'Why?', required: true },
          }),
        );
        return result ? this.api.changePayment(id, { status: 'WRITTEN_OFF', note: result.note }) : undefined;
      }
      case 'CANCEL': {
        const result = await firstValueFrom(
          openOrderStep(this.dialog, {
            title: `Cancel ${order.orderNumber}?`,
            message: 'The stock goes back on the shelf and the customer gets an email. This cannot be undone.',
            confirmLabel: 'Cancel order',
            danger: true,
            note: { label: 'Reason', required: true, hint: 'The customer sees this.' },
          }),
        );
        return result ? this.api.cancel(id, result.note) : undefined;
      }
    }
  }
}
