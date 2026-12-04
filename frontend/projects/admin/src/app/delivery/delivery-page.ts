import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import {
  MAT_DIALOG_DATA,
  MatDialog,
  MatDialogActions,
  MatDialogContent,
  MatDialogRef,
  MatDialogTitle,
} from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel, MatPrefix } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import {
  AdminDeliveryZone,
  BlackoutDate,
  DayBookings,
  DeliveryAdminApi,
  DeliveryWindow,
  DeliveryZoneDetails,
} from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { firstValueFrom, forkJoin } from 'rxjs';
import { askToConfirm } from '../shared/confirm-dialog';
import { fieldProblems, problemMessage } from '../shared/problem-details';
import { colomboToday, deliveryDay } from '../orders/order-labels';

const WINDOWS: { window: DeliveryWindow; label: string }[] = [
  { window: 'MORNING', label: 'Morning' },
  { window: 'AFTERNOON', label: 'Afternoon' },
  { window: 'EVENING', label: 'Evening' },
  { window: 'ANYTIME', label: 'Any time' },
];

/** Adds or edits one delivery area. Closes with the saved area. */
@Component({
  selector: 'admin-zone-dialog',
  imports: [ReactiveFormsModule, MatButton, MatDialogTitle, MatDialogContent, MatDialogActions, MatFormField, MatLabel, MatHint, MatError, MatPrefix, MatInput, MatSlideToggle],
  template: `
    <h2 mat-dialog-title>{{ zone ? 'Edit ' + zone.name : 'New delivery area' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        <div class="grid gap-x-4 gap-y-3 sm:grid-cols-2">
          <mat-form-field class="sm:col-span-2">
            <mat-label>Area name</mat-label>
            <input matInput formControlName="name" maxlength="80" placeholder="Colombo 7, Dehiwala…" />
            @if (form.controls.name.hasError('required')) { <mat-error>Enter a name.</mat-error> }
            @if (form.controls.name.hasError('server')) { <mat-error>{{ form.controls.name.getError('server') }}</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Delivery fee</mat-label>
            <span matTextPrefix>Rs.&nbsp;</span>
            <input matInput type="number" formControlName="fee" min="0" step="0.01" inputmode="decimal" />
            @if (form.controls.fee.invalid) { <mat-error>Enter 0 or more.</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Days ahead</mat-label>
            <input matInput type="number" formControlName="leadTimeDays" min="0" max="30" step="1" inputmode="numeric" />
            <mat-hint>0 = same day, 1 = next day</mat-hint>
            @if (form.controls.leadTimeDays.invalid) { <mat-error>Use 0 to 30.</mat-error> }
          </mat-form-field>
          <mat-slide-toggle formControlName="active" class="sm:col-span-2">Customers can choose this area</mat-slide-toggle>
        </div>
        @if (problem(); as message) { <p class="mt-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</p> }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" (click)="dialogRef.close()">Cancel</button>
        <button matButton="filled" type="submit" [disabled]="saving()">{{ saving() ? 'Saving…' : 'Save' }}</button>
      </mat-dialog-actions>
    </form>
  `,
})
export class ZoneDialog {
  protected readonly zone = inject<AdminDeliveryZone | null>(MAT_DIALOG_DATA);
  protected readonly dialogRef = inject<MatDialogRef<ZoneDialog, AdminDeliveryZone>>(MatDialogRef);
  private readonly api = inject(DeliveryAdminApi);

  protected readonly saving = signal(false);
  protected readonly problem = signal<string | null>(null);
  protected readonly form = new FormGroup({
    name: new FormControl(this.zone?.name ?? '', { nonNullable: true, validators: [Validators.required, Validators.maxLength(80)] }),
    fee: new FormControl<number | null>(this.zone?.fee ?? 400, [Validators.required, Validators.min(0)]),
    leadTimeDays: new FormControl<number | null>(this.zone?.leadTimeDays ?? 1, [Validators.required, Validators.min(0), Validators.max(30)]),
    active: new FormControl(this.zone?.active ?? true, { nonNullable: true }),
  });

  protected async save(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const details: DeliveryZoneDetails = this.form.getRawValue();
    this.saving.set(true);
    this.problem.set(null);
    try {
      const saved = await firstValueFrom(this.zone ? this.api.updateZone(this.zone.id, details) : this.api.createZone(details));
      this.dialogRef.close(saved);
    } catch (error) {
      const onName = fieldProblems(error)['name'];
      if (onName) {
        this.form.controls.name.setErrors({ server: onName });
      } else {
        this.problem.set(problemMessage(error, 'The area could not be saved.'));
      }
    } finally {
      this.saving.set(false);
    }
  }
}

/** /delivery: areas and fees, days without delivery, and how full the coming days are. */
@Component({
  selector: 'admin-delivery-page',
  imports: [ReactiveFormsModule, RouterLink, MatButton, MatFormField, MatLabel, MatError, MatInput, MatProgressBar],
  template: `
    <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Delivery</div>
    <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">Delivery</h1>
    <p class="mt-2 max-w-xl text-sm leading-relaxed text-muted">
      Where the shop delivers, what it costs, and the days it cannot. The order cut-off time and the limit per time
      window are under <a routerLink="/settings">Settings</a>.
    </p>

    <div class="mt-4 h-1">
      @if (loading()) { <mat-progress-bar mode="indeterminate" aria-label="Loading" /> }
    </div>
    @if (problem(); as message) {
      <p class="mt-3 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</p>
    }

    <div class="mt-4 grid items-start gap-6 lg:grid-cols-[1fr_360px]">
      <section class="rounded border border-line bg-white">
        <div class="flex items-center justify-between border-b border-line p-4">
          <h2 class="font-serif text-2xl text-cocoa">Areas</h2>
          <button matButton="filled" type="button" (click)="editZone(null)">New area</button>
        </div>
        <ul class="divide-y divide-line">
          @for (zone of zones(); track zone.id) {
            <li class="flex items-center justify-between gap-3 px-4 py-2.5 text-sm">
              <div>
                <strong [class.text-muted]="!zone.active">{{ zone.name }}</strong>
                @if (!zone.active) { <span class="ml-2 rounded-sm bg-cream px-1.5 py-0.5 text-[11px] text-muted">Off</span> }
                <div class="text-xs text-muted">
                  {{ rupees(zone.fee) }} · {{ zone.leadTimeDays === 0 ? 'same day' : zone.leadTimeDays === 1 ? 'next day' : zone.leadTimeDays + ' days ahead' }}
                </div>
              </div>
              <div class="flex gap-1">
                <button matButton type="button" (click)="editZone(zone)">Edit</button>
                <button matButton type="button" (click)="deleteZone(zone)">Delete</button>
              </div>
            </li>
          }
        </ul>
      </section>

      <div class="grid gap-6">
        <section class="rounded border border-line bg-white p-4">
          <h2 class="font-serif text-2xl text-cocoa">No delivery on</h2>
          <form [formGroup]="blackoutForm" (ngSubmit)="addBlackoutDate()" class="mt-3 grid gap-2" novalidate>
            <mat-form-field>
              <mat-label>Date</mat-label>
              <input matInput type="date" formControlName="date" [min]="today" />
              @if (blackoutForm.controls.date.hasError('server')) {
                <mat-error>{{ blackoutForm.controls.date.getError('server') }}</mat-error>
              }
            </mat-form-field>
            <mat-form-field>
              <mat-label>Reason (optional)</mat-label>
              <input matInput formControlName="reason" maxlength="120" placeholder="Poya day" />
            </mat-form-field>
            <button matButton="outlined" type="submit">Close this day</button>
          </form>
          <ul class="mt-3 divide-y divide-line text-sm">
            @for (closed of blackoutDates(); track closed.date) {
              <li class="flex items-center justify-between py-1.5">
                <span>{{ deliveryDay(closed.date) }} @if (closed.reason) { <span class="text-muted">· {{ closed.reason }}</span> }</span>
                <button matButton type="button" (click)="removeBlackoutDate(closed)">Open again</button>
              </li>
            } @empty {
              <li class="py-1.5 text-muted">Every day is open.</li>
            }
          </ul>
        </section>

        <section class="rounded border border-line bg-white p-4">
          <h2 class="font-serif text-2xl text-cocoa">Booked orders</h2>
          <table class="mt-3 w-full text-sm">
            <thead>
              <tr class="text-left text-xs text-muted">
                <th class="py-1 font-normal">Day</th>
                @for (window of windows; track window.window) { <th class="py-1 text-right font-normal">{{ window.label }}</th> }
              </tr>
            </thead>
            <tbody>
              @for (day of bookings(); track day.date) {
                <tr class="border-t border-line">
                  <td class="py-1">{{ deliveryDay(day.date) }}</td>
                  @for (window of windows; track window.window) {
                    <td class="py-1 text-right" [class.text-muted]="day.booked[window.window] === 0">{{ day.booked[window.window] }}</td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </section>
      </div>
    </div>
  `,
})
export class DeliveryPage implements OnInit {
  private readonly api = inject(DeliveryAdminApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly windows = WINDOWS;
  protected readonly rupees = formatRupees;
  protected readonly deliveryDay = deliveryDay;
  protected readonly today = colomboToday();
  protected readonly loading = signal(true);
  protected readonly problem = signal<string | null>(null);
  protected readonly zones = signal<AdminDeliveryZone[]>([]);
  protected readonly blackoutDates = signal<BlackoutDate[]>([]);
  protected readonly bookings = signal<DayBookings[]>([]);

  protected readonly blackoutForm = new FormGroup({
    date: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    reason: new FormControl('', { nonNullable: true }),
  });

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    try {
      const loaded = await firstValueFrom(
        forkJoin({ zones: this.api.zones(), blackoutDates: this.api.blackoutDates(), bookings: this.api.bookings() }),
      );
      this.zones.set(loaded.zones);
      this.blackoutDates.set(loaded.blackoutDates);
      this.bookings.set(loaded.bookings);
    } catch (error) {
      this.problem.set(problemMessage(error, 'Delivery settings could not be loaded. Please try again.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected async editZone(zone: AdminDeliveryZone | null): Promise<void> {
    const saved = await firstValueFrom(
      this.dialog.open<ZoneDialog, AdminDeliveryZone | null, AdminDeliveryZone>(ZoneDialog, { data: zone, width: '460px' }).afterClosed(),
    );
    if (saved) {
      this.zones.set(await firstValueFrom(this.api.zones()));
      this.snackBar.open('Saved.', undefined, { duration: 2500 });
    }
  }

  protected async deleteZone(zone: AdminDeliveryZone): Promise<void> {
    const confirmed = await firstValueFrom(
      askToConfirm(this.dialog, { title: `Delete ${zone.name}?`, message: 'Customers will no longer see it.', confirmLabel: 'Delete' }),
    );
    if (!confirmed) {
      return;
    }
    this.problem.set(null);
    try {
      await firstValueFrom(this.api.deleteZone(zone.id));
      this.zones.update((zones) => zones.filter((candidate) => candidate.id !== zone.id));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The area could not be deleted.'));
    }
  }

  protected async addBlackoutDate(): Promise<void> {
    if (this.blackoutForm.invalid) {
      this.blackoutForm.markAllAsTouched();
      return;
    }
    const { date, reason } = this.blackoutForm.getRawValue();
    try {
      await firstValueFrom(this.api.addBlackoutDate(date, reason));
      this.blackoutForm.reset();
      this.blackoutDates.set(await firstValueFrom(this.api.blackoutDates()));
    } catch (error) {
      const message = fieldProblems(error)['date'] ?? problemMessage(error, 'The day could not be closed.');
      this.blackoutForm.controls.date.setErrors({ server: message });
      this.blackoutForm.controls.date.markAsTouched();
    }
  }

  protected async removeBlackoutDate(closed: BlackoutDate): Promise<void> {
    try {
      await firstValueFrom(this.api.removeBlackoutDate(closed.date));
      this.blackoutDates.update((dates) => dates.filter((candidate) => candidate.date !== closed.date));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The day could not be opened again.'));
    }
  }
}
