import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { CheckoutApi, CustomerOrder } from '@giftshop/api-client';
import { firstValueFrom } from 'rxjs';
import { shopperMessage } from '../bag/bag-store';
import { OrderDetails } from './order-details';

/** /track: find an order with its number and the phone number or email it was placed with. */
@Component({
  selector: 'shop-track-page',
  imports: [ReactiveFormsModule, OrderDetails],
  template: `
    <h1 class="mt-8 font-serif text-[36px] font-medium text-cocoa md:text-[44px]">Track your order</h1>
    <p class="mt-1 text-sm text-muted">Use the order number from your confirmation email.</p>

    <form [formGroup]="form" (ngSubmit)="find()" novalidate class="shop-panel mt-6 grid max-w-2xl gap-4 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
      <div>
        <label class="shop-label" for="orderNumber">Order number</label>
        <input id="orderNumber" class="shop-input" formControlName="orderNumber" placeholder="AC-10001" autocomplete="off" />
      </div>
      <div>
        <label class="shop-label" for="contact">Phone or email</label>
        <input id="contact" class="shop-input" formControlName="contact" placeholder="077 123 4567" autocomplete="email" />
      </div>
      <button type="submit" class="shop-button" [disabled]="searching()">{{ searching() ? 'Finding…' : 'Find order' }}</button>
      @if (problem(); as message) {
        <p class="text-sm text-[#8a3a3a] sm:col-span-3" role="alert">{{ message }}</p>
      }
    </form>

    @if (order(); as found) {
      <div class="mt-8"><shop-order-details [order]="found" /></div>
    }
  `,
})
export class TrackPage {
  private readonly api = inject(CheckoutApi);

  protected readonly searching = signal(false);
  protected readonly problem = signal<string | null>(null);
  protected readonly order = signal<CustomerOrder | null>(null);

  protected readonly form = new FormGroup({
    orderNumber: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    contact: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  constructor() {
    inject(Title).setTitle("Track your order | Aachi's");
  }

  protected async find(): Promise<void> {
    this.problem.set(null);
    if (this.form.invalid) {
      this.problem.set('Enter your order number and the phone number or email you ordered with.');
      return;
    }
    const { orderNumber, contact } = this.form.getRawValue();
    this.searching.set(true);
    try {
      this.order.set(await firstValueFrom(this.api.track(orderNumber, contact)));
    } catch (error) {
      this.order.set(null);
      this.problem.set(shopperMessage(error, 'We could not look up your order right now. Please try again.'));
    } finally {
      this.searching.set(false);
    }
  }
}
