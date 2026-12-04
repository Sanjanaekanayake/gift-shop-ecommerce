import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel, MatPrefix } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { DeliveryAdminApi, ShopRulesDetails } from '@giftshop/api-client';
import { firstValueFrom } from 'rxjs';
import { fieldProblems, problemMessage } from '../shared/problem-details';

const HOURS = Array.from({ length: 24 }, (_, hour) => ({
  value: hour,
  label: hour === 0 ? 'Midnight' : hour === 12 ? '12 noon' : hour < 12 ? `${hour} am` : `${hour - 12} pm`,
}));

/** /settings: fees, free delivery, order cut-off, delivery capacity and whether checkout is open. */
@Component({
  selector: 'admin-settings-page',
  imports: [ReactiveFormsModule, MatButton, MatFormField, MatLabel, MatHint, MatError, MatPrefix, MatInput, MatSelect, MatOption, MatSlideToggle, MatProgressBar],
  template: `
    <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Settings</div>
    <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">Shop settings</h1>
    <p class="mt-2 max-w-xl text-sm leading-relaxed text-muted">Changes apply to the next checkout straight away.</p>

    <div class="mt-4 h-1">
      @if (loading() || saving()) { <mat-progress-bar mode="indeterminate" aria-label="Working" /> }
    </div>

    @if (!loading()) {
      <form [formGroup]="form" (ngSubmit)="save()" class="mt-4 max-w-2xl rounded border border-line bg-white p-5 sm:p-6" novalidate>
        @if (problem(); as message) {
          <div class="mb-5 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</div>
        }
        <div class="grid items-start gap-x-4 gap-y-5 sm:grid-cols-2">
          <mat-form-field>
            <mat-label>Gift wrapping fee</mat-label>
            <span matTextPrefix>Rs.&nbsp;</span>
            <input matInput type="number" formControlName="giftWrapFee" min="0" step="0.01" inputmode="decimal" />
            <mat-hint>Once per order. 0 = free.</mat-hint>
            @if (form.controls.giftWrapFee.invalid) { <mat-error>{{ serverError('giftWrapFee') ?? 'Enter 0 or more.' }}</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Free delivery from</mat-label>
            <span matTextPrefix>Rs.&nbsp;</span>
            <input matInput type="number" formControlName="freeDeliveryThreshold" min="0" step="0.01" inputmode="decimal" />
            <mat-hint>Order value. 0 = never free.</mat-hint>
            @if (form.controls.freeDeliveryThreshold.invalid) { <mat-error>{{ serverError('freeDeliveryThreshold') ?? 'Enter 0 or more.' }}</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Order cut-off time</mat-label>
            <mat-select formControlName="orderCutoffHour">
              @for (hour of hours; track hour.value) { <mat-option [value]="hour.value">{{ hour.label }}</mat-option> }
            </mat-select>
            <mat-hint>Orders after this count as next day's orders.</mat-hint>
          </mat-form-field>
          <mat-form-field>
            <mat-label>Most orders per time window</mat-label>
            <input matInput type="number" formControlName="ordersPerDeliveryWindow" min="0" max="1000" step="1" inputmode="numeric" />
            <mat-hint>For each day and time window. 0 = no limit.</mat-hint>
            @if (form.controls.ordersPerDeliveryWindow.invalid) { <mat-error>{{ serverError('ordersPerDeliveryWindow') ?? 'Use 0 to 1000.' }}</mat-error> }
          </mat-form-field>
          <mat-slide-toggle formControlName="cashOnDeliveryEnabled" class="sm:col-span-2">
            Take orders (cash on delivery). Switch off to pause checkout.
          </mat-slide-toggle>
        </div>
        <div class="mt-6 flex justify-end">
          <button matButton="filled" type="submit" [disabled]="saving()">{{ saving() ? 'Saving…' : 'Save' }}</button>
        </div>
      </form>
    }
  `,
})
export class SettingsPage implements OnInit {
  private readonly api = inject(DeliveryAdminApi);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly hours = HOURS;
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly problem = signal<string | null>(null);
  private readonly serverErrors = signal<Record<string, string>>({});

  protected readonly form = new FormGroup({
    giftWrapFee: new FormControl<number | null>(null, [Validators.required, Validators.min(0)]),
    freeDeliveryThreshold: new FormControl<number | null>(null, [Validators.required, Validators.min(0)]),
    orderCutoffHour: new FormControl<number>(14, { nonNullable: true }),
    ordersPerDeliveryWindow: new FormControl<number | null>(0, [Validators.required, Validators.min(0), Validators.max(1000)]),
    cashOnDeliveryEnabled: new FormControl(true, { nonNullable: true }),
  });

  async ngOnInit(): Promise<void> {
    try {
      this.form.patchValue(await firstValueFrom(this.api.settings()));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The settings could not be loaded. Please reload the page.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected serverError(field: string): string | null {
    return this.serverErrors()[field] ?? null;
  }

  protected async save(): Promise<void> {
    this.problem.set(null);
    this.serverErrors.set({});
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    try {
      const saved = await firstValueFrom(this.api.updateSettings(this.form.getRawValue() as ShopRulesDetails));
      this.form.patchValue(saved);
      this.snackBar.open('Settings saved.', undefined, { duration: 2500 });
    } catch (error) {
      const errors = fieldProblems(error);
      this.serverErrors.set(errors);
      for (const field of Object.keys(errors)) {
        this.form.get(field)?.setErrors({ server: true });
        this.form.get(field)?.markAsTouched();
      }
      this.problem.set(problemMessage(error, 'The settings could not be saved. Please try again.'));
    } finally {
      this.saving.set(false);
    }
  }
}
