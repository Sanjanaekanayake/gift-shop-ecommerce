import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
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
import { AdminOrder, CourierDetails } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { Observable } from 'rxjs';

export interface OrderStepData {
  title: string;
  message?: string;
  confirmLabel: string;
  /** Red confirm button, for cancelling and writing off. */
  danger?: boolean;
  note?: { label: string; required: boolean; hint?: string };
  /** Asks about cash: with askWhetherCollected the admin can also say it was not paid. */
  cash?: { amountDue: number; askWhetherCollected: boolean };
}

export interface OrderStepResult {
  note: string;
  cashCollected: boolean;
  amountCollected: number | null;
  collectedBy: string;
}

/** One order step that needs a few words or the cash details before it is done. */
@Component({
  selector: 'admin-order-step-dialog',
  imports: [
    ReactiveFormsModule,
    MatButton,
    MatCheckbox,
    MatDialogTitle,
    MatDialogContent,
    MatDialogActions,
    MatFormField,
    MatLabel,
    MatHint,
    MatError,
    MatPrefix,
    MatInput,
  ],
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <form [formGroup]="form" (ngSubmit)="done()" novalidate>
      <mat-dialog-content>
        @if (data.message) {
          <p class="mb-4 text-sm leading-relaxed">{{ data.message }}</p>
        }
        @if (data.cash; as cash) {
          @if (cash.askWhetherCollected) {
            <mat-checkbox formControlName="cashCollected">The cash of {{ rupees(cash.amountDue) }} was collected</mat-checkbox>
          }
          @if (collected()) {
            <div class="mt-3 grid gap-4 sm:grid-cols-2">
              <mat-form-field>
                <mat-label>Amount collected</mat-label>
                <span matTextPrefix>Rs.&nbsp;</span>
                <input matInput type="number" formControlName="amountCollected" min="0" step="0.01" inputmode="decimal" />
                @if (form.controls.amountCollected.hasError('required')) {
                  <mat-error>Enter the amount.</mat-error>
                }
              </mat-form-field>
              <mat-form-field>
                <mat-label>Collected by</mat-label>
                <input matInput formControlName="collectedBy" maxlength="120" placeholder="Rider's name" />
              </mat-form-field>
            </div>
          }
        }
        @if (data.note; as note) {
          <mat-form-field class="mt-2 w-full">
            <mat-label>{{ note.label }}</mat-label>
            <textarea matInput formControlName="note" rows="2" maxlength="255"></textarea>
            @if (note.hint) {
              <mat-hint>{{ note.hint }}</mat-hint>
            }
            @if (form.controls.note.hasError('required')) {
              <mat-error>Please write a few words.</mat-error>
            }
          </mat-form-field>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" (click)="dialogRef.close()">Back</button>
        <button matButton="filled" type="submit" [class.danger-button]="data.danger">{{ data.confirmLabel }}</button>
      </mat-dialog-actions>
    </form>
  `,
})
export class OrderStepDialog {
  protected readonly data = inject<OrderStepData>(MAT_DIALOG_DATA);
  protected readonly dialogRef = inject<MatDialogRef<OrderStepDialog, OrderStepResult>>(MatDialogRef);
  protected readonly rupees = formatRupees;

  protected readonly form = new FormGroup({
    note: new FormControl('', { nonNullable: true, validators: this.data.note?.required ? [Validators.required] : [] }),
    cashCollected: new FormControl(true, { nonNullable: true }),
    amountCollected: new FormControl<number | null>(this.data.cash?.amountDue ?? null, this.data.cash ? [Validators.required] : []),
    collectedBy: new FormControl('', { nonNullable: true }),
  });

  protected readonly collected = toSignal(this.form.controls.cashCollected.valueChanges, { initialValue: true });

  constructor() {
    this.form.controls.cashCollected.valueChanges.subscribe((collected) => {
      if (collected) {
        this.form.controls.amountCollected.enable();
      } else {
        this.form.controls.amountCollected.disable();
      }
    });
  }

  protected done(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const cashCollected = !!this.data.cash && value.cashCollected;
    this.dialogRef.close({
      note: value.note.trim(),
      cashCollected,
      amountCollected: cashCollected ? value.amountCollected : null,
      collectedBy: cashCollected ? value.collectedBy.trim() : '',
    });
  }
}

export function openOrderStep(dialog: MatDialog, data: OrderStepData): Observable<OrderStepResult | undefined> {
  return dialog.open<OrderStepDialog, OrderStepData, OrderStepResult>(OrderStepDialog, { data, width: '460px' }).afterClosed();
}

/** Who delivers the order: courier or own rider, their phone, the courier's reference and cost. */
@Component({
  selector: 'admin-courier-dialog',
  imports: [ReactiveFormsModule, MatButton, MatDialogTitle, MatDialogContent, MatDialogActions, MatFormField, MatLabel, MatHint, MatPrefix, MatInput],
  template: `
    <h2 mat-dialog-title>Delivery by</h2>
    <form [formGroup]="form" (ngSubmit)="done()" novalidate>
      <mat-dialog-content>
        <div class="grid gap-x-4 gap-y-3 sm:grid-cols-2">
          <mat-form-field>
            <mat-label>Courier or rider</mat-label>
            <input matInput formControlName="courierName" maxlength="80" placeholder="PickMe Flash, our rider Kamal…" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Rider's phone</mat-label>
            <input matInput type="tel" formControlName="riderPhone" maxlength="20" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Courier reference</mat-label>
            <input matInput formControlName="trackingReference" maxlength="80" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>What it costs the shop</mat-label>
            <span matTextPrefix>Rs.&nbsp;</span>
            <input matInput type="number" formControlName="costToStore" min="0" step="0.01" inputmode="decimal" />
          </mat-form-field>
          <mat-form-field class="sm:col-span-2">
            <mat-label>Notes</mat-label>
            <input matInput formControlName="notes" maxlength="255" />
            <mat-hint>Only the shop sees these.</mat-hint>
          </mat-form-field>
        </div>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" (click)="dialogRef.close()">Back</button>
        <button matButton="filled" type="submit">Save</button>
      </mat-dialog-actions>
    </form>
  `,
})
export class CourierDialog {
  private readonly order = inject<AdminOrder>(MAT_DIALOG_DATA);
  protected readonly dialogRef = inject<MatDialogRef<CourierDialog, CourierDetails>>(MatDialogRef);

  protected readonly form = new FormGroup({
    courierName: new FormControl(this.order.delivery.courierName ?? '', { nonNullable: true }),
    riderPhone: new FormControl(this.order.delivery.riderPhone ?? '', { nonNullable: true }),
    trackingReference: new FormControl(this.order.delivery.trackingReference ?? '', { nonNullable: true }),
    costToStore: new FormControl<number | null>(this.order.delivery.costToStore),
    notes: new FormControl(this.order.delivery.notes ?? '', { nonNullable: true }),
  });

  protected done(): void {
    this.dialogRef.close(this.form.getRawValue());
  }
}

export function openCourier(dialog: MatDialog, order: AdminOrder): Observable<CourierDetails | undefined> {
  return dialog.open<CourierDialog, AdminOrder, CourierDetails>(CourierDialog, { data: order, width: '520px' }).afterClosed();
}
