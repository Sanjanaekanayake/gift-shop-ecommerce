import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import {
  CheckoutApi,
  CheckoutDetails,
  CheckoutQuote,
  DeliveryDay,
  DeliveryWindow,
  DeliveryZone,
} from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { catchError, firstValueFrom, of } from 'rxjs';
import { BagStore, shopperFieldErrors, shopperMessage } from '../bag/bag-store';

/** A Sri Lankan phone number as people type it: 077 123 4567, +94 77 123 4567, 0112 345 678 … */
const PHONE_PATTERN = /^\s*(\+94|0094|94|0)[\d\s\-()]{8,14}\s*$/;
const GIFT_MESSAGE_MAX = 150;
const CHECK_DETAILS = 'Please check the highlighted details.';

const DAY_FORMAT = new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' });

/**
 * /checkout: who is ordering, who receives the gift, where and when, gift options, and the total
 * worked out by the server. Placing the order uses one idempotency key per visit, so a double click or
 * a retry never creates a second order. Rendered in the browser (personal).
 */
@Component({
  selector: 'shop-checkout-page',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <h1 class="mt-8 font-serif text-[36px] font-medium text-cocoa md:text-[44px]">Checkout</h1>
    <p class="mt-1 text-sm text-muted">Cash on delivery · Delivered within Colombo</p>

    @if (quote(); as current) {
      @if (current.lines.length === 0) {
        <div class="shop-panel mt-6 text-center">
          <p class="font-serif text-2xl text-cocoa">Your bag is empty</p>
          <a routerLink="/shop" class="shop-button mt-5">Browse gifts</a>
        </div>
      } @else {
        <form [formGroup]="form" (ngSubmit)="placeOrder()" novalidate class="mt-6 grid items-start gap-6 lg:grid-cols-[1fr_360px]">
          <div class="grid gap-6">
            @if (problem(); as message) {
              <div class="rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</div>
            }

            <fieldset class="shop-panel">
              <legend class="float-left mb-4 w-full font-serif text-2xl text-cocoa">Your details</legend>
              <div class="clear-both grid gap-4 sm:grid-cols-2">
                <div class="sm:col-span-2">
                  <label class="shop-label" for="buyerName">Your name</label>
                  <input id="buyerName" class="shop-input" formControlName="buyerName" autocomplete="name" [attr.aria-invalid]="invalid('buyerName')" />
                  @if (errorFor('buyerName'); as error) { <p class="shop-field-error">{{ error }}</p> }
                </div>
                <div>
                  <label class="shop-label" for="buyerEmail">Email</label>
                  <input id="buyerEmail" type="email" class="shop-input" formControlName="buyerEmail" autocomplete="email" [attr.aria-invalid]="invalid('buyerEmail')" />
                  @if (errorFor('buyerEmail'); as error) { <p class="shop-field-error">{{ error }}</p> } @else {
                    <p class="mt-1 text-xs text-muted">We'll send your order confirmation here.</p>
                  }
                </div>
                <div>
                  <label class="shop-label" for="buyerPhone">Phone</label>
                  <input id="buyerPhone" type="tel" class="shop-input" formControlName="buyerPhone" autocomplete="tel" placeholder="077 123 4567" [attr.aria-invalid]="invalid('buyerPhone')" />
                  @if (errorFor('buyerPhone'); as error) { <p class="shop-field-error">{{ error }}</p> }
                </div>
              </div>
            </fieldset>

            <fieldset class="shop-panel">
              <legend class="float-left mb-4 w-full font-serif text-2xl text-cocoa">Who is it for?</legend>
              <div class="clear-both grid gap-4 sm:grid-cols-2">
                <label class="flex items-center gap-2 text-sm sm:col-span-2">
                  <input type="checkbox" formControlName="forMyself" class="size-4 accent-[#38221f]" /> It's for me
                </label>
                @if (!form.controls.forMyself.value) {
                  <div>
                    <label class="shop-label" for="recipientName">Recipient's name</label>
                    <input id="recipientName" class="shop-input" formControlName="recipientName" [attr.aria-invalid]="invalid('recipientName')" />
                    @if (errorFor('recipientName'); as error) { <p class="shop-field-error">{{ error }}</p> }
                  </div>
                  <div>
                    <label class="shop-label" for="recipientPhone">Recipient's phone</label>
                    <input id="recipientPhone" type="tel" class="shop-input" formControlName="recipientPhone" placeholder="077 123 4567" [attr.aria-invalid]="invalid('recipientPhone')" />
                    @if (errorFor('recipientPhone'); as error) { <p class="shop-field-error">{{ error }}</p> } @else {
                      <p class="mt-1 text-xs text-muted">Our rider calls this number on the day.</p>
                    }
                  </div>
                }
                <div class="sm:col-span-2">
                  <label class="shop-label" for="addressLine1">Address</label>
                  <input id="addressLine1" class="shop-input" formControlName="addressLine1" autocomplete="address-line1" placeholder="House number and street" [attr.aria-invalid]="invalid('addressLine1')" />
                  @if (errorFor('addressLine1'); as error) { <p class="shop-field-error">{{ error }}</p> }
                </div>
                <div class="sm:col-span-2">
                  <label class="shop-label" for="addressLine2">Address line 2 (optional)</label>
                  <input id="addressLine2" class="shop-input" formControlName="addressLine2" autocomplete="address-line2" placeholder="Apartment, floor, lane" />
                </div>
                <div>
                  <label class="shop-label" for="city">City or town</label>
                  <input id="city" class="shop-input" formControlName="city" autocomplete="address-level2" [attr.aria-invalid]="invalid('city')" />
                  @if (errorFor('city'); as error) { <p class="shop-field-error">{{ error }}</p> }
                </div>
                <div>
                  <label class="shop-label" for="landmark">Landmark (optional)</label>
                  <input id="landmark" class="shop-input" formControlName="landmark" placeholder="Near the temple, opposite the bakery" />
                </div>
              </div>
            </fieldset>

            <fieldset class="shop-panel">
              <legend class="float-left mb-4 w-full font-serif text-2xl text-cocoa">Delivery</legend>
              <div class="clear-both grid gap-4 sm:grid-cols-2">
                <div>
                  <label class="shop-label" for="zoneId">Delivery area</label>
                  <select id="zoneId" class="shop-input" formControlName="zoneId" (change)="zoneChanged()" [attr.aria-invalid]="invalid('zoneId')">
                    <option value="">Choose an area</option>
                    @for (zone of zones(); track zone.id) {
                      <option [value]="zone.id">{{ zone.name }} · {{ rupees(zone.fee) }}</option>
                    }
                  </select>
                  @if (errorFor('zoneId'); as error) { <p class="shop-field-error">{{ error }}</p> }
                </div>
                <div>
                  <label class="shop-label" for="deliveryDate">Date</label>
                  <select id="deliveryDate" class="shop-input" formControlName="deliveryDate" (change)="dateChanged()" [attr.aria-invalid]="invalid('deliveryDate')">
                    <option value="">{{ form.controls.zoneId.value ? (loadingDays() ? 'Finding dates…' : 'Choose a date') : 'Choose an area first' }}</option>
                    @for (day of days(); track day.date) {
                      <option [value]="day.date">{{ dayLabel(day.date) }}</option>
                    }
                  </select>
                  @if (errorFor('deliveryDate'); as error) { <p class="shop-field-error">{{ error }}</p> }
                </div>
                @if (windows().length > 0) {
                  <div class="sm:col-span-2" role="radiogroup" aria-labelledby="window-label">
                    <p id="window-label" class="shop-label">Time</p>
                    <div class="grid gap-2 sm:grid-cols-2">
                      @for (choice of windows(); track choice.window) {
                        <label class="flex items-center gap-2 rounded border border-line px-3 py-2.5 text-sm" [class.opacity-50]="!choice.available">
                          <input type="radio" formControlName="deliveryWindow" [value]="choice.window" [attr.disabled]="choice.available ? null : true" class="accent-[#38221f]" />
                          {{ choice.label }}
                          @if (!choice.available) { <span class="text-xs text-muted">· full</span> }
                        </label>
                      }
                    </div>
                    @if (errorFor('deliveryWindow'); as error) { <p class="shop-field-error">{{ error }}</p> }
                  </div>
                }
                <div class="sm:col-span-2">
                  <label class="shop-label" for="deliveryNotes">Notes for the rider (optional)</label>
                  <input id="deliveryNotes" class="shop-input" formControlName="deliveryNotes" placeholder="Call before coming, it's a surprise!" />
                </div>
              </div>
            </fieldset>

            <fieldset class="shop-panel">
              <legend class="float-left mb-4 w-full font-serif text-2xl text-cocoa">Make it a gift</legend>
              <div class="clear-both grid gap-4">
                @if (current.canGiftWrap) {
                  <label class="flex items-center gap-2 text-sm">
                    <input type="checkbox" formControlName="giftWrap" (change)="refreshQuote()" class="size-4 accent-[#38221f]" />
                    Gift wrap it ({{ rupees(giftWrapPrice()) }})
                  </label>
                }
                <div>
                  <label class="shop-label" for="giftMessage">Gift message (optional)</label>
                  <textarea id="giftMessage" class="shop-input" rows="3" formControlName="giftMessage" [maxlength]="giftMessageMax"
                    placeholder="Happy birthday! With love, Amma"></textarea>
                  <p class="mt-1 text-right text-xs text-muted">{{ form.controls.giftMessage.value.length }} / {{ giftMessageMax }}</p>
                </div>
                <label class="flex items-center gap-2 text-sm">
                  <input type="checkbox" formControlName="hidePrices" class="size-4 accent-[#38221f]" />
                  Don't put prices in the box
                </label>
              </div>
            </fieldset>
          </div>

          <aside class="shop-panel lg:sticky lg:top-36" aria-label="Order summary">
            <h2 class="font-serif text-2xl text-cocoa">Your order</h2>
            <ul class="mt-3 divide-y divide-line text-sm">
              @for (line of current.lines; track line.slug) {
                <li class="flex justify-between gap-3 py-2">
                  <span>{{ line.quantity }} × {{ line.name }}
                    @if (line.problem) { <span class="block text-xs text-[#8a3a3a]">{{ line.problem }}</span> }
                  </span>
                  <span class="whitespace-nowrap">{{ rupees(line.lineTotal) }}</span>
                </li>
              }
            </ul>
            <dl class="mt-3 grid gap-1.5 border-t border-line pt-3 text-sm">
              <div class="flex justify-between"><dt>Subtotal</dt><dd>{{ rupees(current.subtotal) }}</dd></div>
              @if (current.giftWrapFee > 0) {
                <div class="flex justify-between"><dt>Gift wrapping</dt><dd>{{ rupees(current.giftWrapFee) }}</dd></div>
              }
              <div class="flex justify-between">
                <dt>Delivery</dt>
                <dd>
                  @if (current.deliveryFee === null) { <span class="text-muted">Choose an area</span> }
                  @else if (current.deliveryFee === 0) { Free }
                  @else { {{ rupees(current.deliveryFee) }} }
                </dd>
              </div>
              <div class="mt-1 flex justify-between border-t border-line pt-2 text-base font-semibold">
                <dt>Total</dt><dd>{{ rupees(current.grandTotal) }}</dd>
              </div>
            </dl>
            <p class="mt-2 text-xs text-muted">Pay in cash when the gift arrives.</p>
            <button type="submit" class="shop-button mt-5 w-full" [disabled]="placing() || !current.readyToOrder">
              {{ placing() ? 'Placing your order…' : 'Place order' }}
            </button>
            @if (!current.readyToOrder) {
              <p class="mt-2 text-xs text-[#8a3a3a]">Some gifts need attention. <a routerLink="/bag">Go back to your bag</a>.</p>
            }
          </aside>
        </form>
      }
    } @else if (loadFailed()) {
      <p class="shop-panel mt-6 text-sm text-muted">Checkout is taking a little break. Please try again in a moment.</p>
    } @else {
      <p class="mt-6 text-sm text-muted">Getting your order ready…</p>
    }
  `,
})
export class CheckoutPage {
  private readonly api = inject(CheckoutApi);
  private readonly router = inject(Router);
  private readonly bag = inject(BagStore);
  /** One per visit: repeating the submit returns the same order. */
  private readonly idempotencyKey = newIdempotencyKey();

  protected readonly rupees = formatRupees;
  protected readonly giftMessageMax = GIFT_MESSAGE_MAX;
  protected readonly quote = signal<CheckoutQuote | null>(null);
  protected readonly loadFailed = signal(false);
  protected readonly days = signal<DeliveryDay[]>([]);
  protected readonly loadingDays = signal(false);
  protected readonly placing = signal(false);
  protected readonly problem = signal<string | null>(null);
  protected readonly zones = toSignal(this.api.zones().pipe(catchError(() => of([] as DeliveryZone[]))), {
    initialValue: [] as DeliveryZone[],
  });
  private readonly giftWrapFee = toSignal(this.api.shopSettings().pipe(catchError(() => of(null))), { initialValue: null });
  protected readonly giftWrapPrice = computed(() => this.giftWrapFee()?.giftWrapFee ?? 0);

  protected readonly form = new FormGroup({
    buyerName: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(120)] }),
    buyerEmail: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(254)] }),
    buyerPhone: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(PHONE_PATTERN)] }),
    forMyself: new FormControl(false, { nonNullable: true }),
    recipientName: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(120)] }),
    recipientPhone: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(PHONE_PATTERN)] }),
    addressLine1: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(160)] }),
    addressLine2: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(160)] }),
    city: new FormControl('Colombo', { nonNullable: true, validators: [Validators.required, Validators.maxLength(80)] }),
    landmark: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(160)] }),
    zoneId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    deliveryDate: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    deliveryWindow: new FormControl<DeliveryWindow | ''>('', { nonNullable: true, validators: [Validators.required] }),
    deliveryNotes: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(255)] }),
    giftWrap: new FormControl(false, { nonNullable: true }),
    giftMessage: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(GIFT_MESSAGE_MAX)] }),
    hidePrices: new FormControl(true, { nonNullable: true }),
  });

  private readonly selectedDate = toSignal(this.form.controls.deliveryDate.valueChanges, { initialValue: '' });
  protected readonly windows = computed(() => this.days().find((day) => day.date === this.selectedDate())?.windows ?? []);

  constructor() {
    inject(Title).setTitle("Checkout | Aachi's");
    this.form.statusChanges.subscribe((status) => {
      if (status === 'VALID' && this.problem() === CHECK_DETAILS) {
        this.problem.set(null);
      }
    });
    this.form.controls.forMyself.valueChanges.subscribe((forMyself) => {
      for (const control of [this.form.controls.recipientName, this.form.controls.recipientPhone]) {
        if (forMyself) {
          control.disable();
        } else {
          control.enable();
        }
      }
    });
    void this.refreshQuote();
  }

  protected dayLabel(isoDate: string): string {
    return DAY_FORMAT.format(new Date(isoDate + 'T00:00:00Z'));
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  protected errorFor(name: keyof typeof this.form.controls): string | null {
    const control: AbstractControl = this.form.controls[name];
    if (!control.invalid || !(control.touched || control.dirty)) {
      return null;
    }
    if (control.hasError('server')) {
      return control.getError('server') as string;
    }
    if (control.hasError('required')) {
      return REQUIRED_MESSAGES[name] ?? 'Please fill this in.';
    }
    if (control.hasError('email')) {
      return 'Enter a valid email address.';
    }
    if (control.hasError('pattern')) {
      return 'Enter a Sri Lankan phone number, e.g. 077 123 4567.';
    }
    if (control.hasError('maxlength')) {
      return 'This is too long.';
    }
    return null;
  }

  protected async zoneChanged(): Promise<void> {
    this.form.patchValue({ deliveryDate: '', deliveryWindow: '' });
    this.days.set([]);
    const zoneId = this.form.controls.zoneId.value;
    await this.refreshQuote();
    if (zoneId) {
      await this.loadDays(zoneId);
    }
  }

  protected dateChanged(): void {
    const date = this.form.controls.deliveryDate.value;
    const day = this.days().find((candidate) => candidate.date === date);
    const current = this.form.controls.deliveryWindow.value;
    if (!day?.windows.some((choice) => choice.window === current && choice.available)) {
      this.form.controls.deliveryWindow.setValue('');
    }
  }

  async refreshQuote(): Promise<void> {
    try {
      const { zoneId, giftWrap } = this.form.getRawValue();
      this.quote.set(await firstValueFrom(this.api.quote(zoneId || null, giftWrap)));
    } catch {
      this.loadFailed.set(true);
    }
  }

  protected async placeOrder(): Promise<void> {
    this.problem.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.problem.set(CHECK_DETAILS);
      return;
    }
    const quote = this.quote();
    if (!quote) {
      return;
    }
    const value = this.form.getRawValue();
    const details: CheckoutDetails = {
      buyerName: value.buyerName,
      buyerEmail: value.buyerEmail,
      buyerPhone: value.buyerPhone,
      recipientName: value.forMyself ? value.buyerName : value.recipientName,
      recipientPhone: value.forMyself ? value.buyerPhone : value.recipientPhone,
      addressLine1: value.addressLine1,
      addressLine2: value.addressLine2,
      city: value.city,
      landmark: value.landmark,
      zoneId: value.zoneId,
      deliveryDate: value.deliveryDate,
      deliveryWindow: value.deliveryWindow as DeliveryWindow,
      deliveryNotes: value.deliveryNotes,
      giftWrap: value.giftWrap && quote.canGiftWrap,
      giftMessage: value.giftMessage,
      hidePrices: value.hidePrices,
      expectedTotal: quote.grandTotal,
    };
    this.placing.set(true);
    try {
      const placed = await firstValueFrom(this.api.placeOrder(details, this.idempotencyKey));
      this.bag.clear();
      await this.router.navigate(['/order', placed.orderNumber], { queryParams: { t: placed.trackingToken, placed: 1 } });
    } catch (error) {
      const fieldErrors = shopperFieldErrors(error);
      for (const [field, message] of Object.entries(fieldErrors)) {
        const control = this.form.get(field);
        control?.setErrors({ server: message });
        control?.markAsTouched();
      }
      this.problem.set(shopperMessage(error, 'Your order could not be placed. Please try again.'));
      // Prices, stock or free places may have changed: show the latest.
      await this.refreshQuote();
      if (value.zoneId) {
        await this.loadDays(value.zoneId);
      }
    } finally {
      this.placing.set(false);
    }
  }

  private async loadDays(zoneId: string): Promise<void> {
    this.loadingDays.set(true);
    try {
      this.days.set(await firstValueFrom(this.api.deliveryDays(zoneId)));
    } catch {
      this.days.set([]);
    } finally {
      this.loadingDays.set(false);
    }
  }
}

const REQUIRED_MESSAGES: Record<string, string> = {
  buyerName: 'Enter your name.',
  buyerEmail: 'Enter your email address.',
  buyerPhone: 'Enter your phone number.',
  recipientName: 'Enter who the gift is for.',
  recipientPhone: "Enter the recipient's phone number.",
  addressLine1: 'Enter the address.',
  city: 'Enter the city or town.',
  zoneId: 'Choose a delivery area.',
  deliveryDate: 'Choose a delivery date.',
  deliveryWindow: 'Choose a delivery time.',
};

function newIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return Array.from({ length: 32 }, () => Math.floor(Math.random() * 16).toString(16)).join('');
}
