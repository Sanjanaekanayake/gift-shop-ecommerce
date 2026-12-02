import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogActions, MatDialogContent, MatDialogRef, MatDialogTitle } from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { ProductAdminApi, StockMovement, StockMovementType } from '@giftshop/api-client';
import { Observable, firstValueFrom } from 'rxjs';
import { fieldProblems, problemMessage } from '../../shared/problem-details';

export interface StockChangeData {
  productId: string;
  productName: string;
  stockOnHand: number;
}

type AdminMovement = Extract<StockMovementType, 'RESTOCK' | 'ADJUSTMENT' | 'DAMAGED' | 'EXPIRED'>;

const CHOICES: { type: AdminMovement; label: string; quantityLabel: string }[] = [
  { type: 'RESTOCK', label: 'New stock arrived', quantityLabel: 'How many arrived?' },
  { type: 'ADJUSTMENT', label: 'I counted the shelf', quantityLabel: 'How many are there now?' },
  { type: 'DAMAGED', label: 'Some are damaged', quantityLabel: 'How many are damaged?' },
  { type: 'EXPIRED', label: 'Some have expired', quantityLabel: 'How many have expired?' },
];

/** Records a stock change for one product. Closes with the new history line, or undefined when cancelled. */
@Component({
  selector: 'admin-stock-change-dialog',
  imports: [
    ReactiveFormsModule,
    MatButton,
    MatDialogTitle,
    MatDialogContent,
    MatDialogActions,
    MatFormField,
    MatLabel,
    MatHint,
    MatError,
    MatInput,
    MatRadioGroup,
    MatRadioButton,
  ],
  template: `
    <h2 mat-dialog-title>Change stock</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        <p class="mb-4 text-sm text-muted">
          {{ data.productName }}: <strong class="text-cocoa">{{ data.stockOnHand }} in stock</strong> now.
        </p>

        <mat-radio-group formControlName="type" class="grid gap-1" aria-label="What happened?">
          @for (choice of choices; track choice.type) {
            <mat-radio-button [value]="choice.type">{{ choice.label }}</mat-radio-button>
          }
        </mat-radio-group>

        <div class="mt-4 grid gap-4">
          <mat-form-field>
            <mat-label>{{ quantityLabel() }}</mat-label>
            <input matInput type="number" formControlName="quantity" min="0" step="1" inputmode="numeric" required />
            @if (newTotal(); as total) {
              @if (total.value < 0) {
                <mat-hint class="!text-[#8a3a3a]">That is more than the {{ data.stockOnHand }} in stock.</mat-hint>
              } @else {
                <mat-hint>Stock will be {{ total.value }}.</mat-hint>
              }
            }
            @if (form.controls.quantity.hasError('required')) {
              <mat-error>Enter a number.</mat-error>
            } @else if (form.controls.quantity.hasError('min')) {
              <mat-error>{{ form.controls.type.value === 'ADJUSTMENT' ? 'Cannot be negative.' : 'Enter at least 1.' }}</mat-error>
            } @else if (form.controls.quantity.hasError('server')) {
              <mat-error>{{ form.controls.quantity.getError('server') }}</mat-error>
            }
          </mat-form-field>

          <mat-form-field>
            <mat-label>Note (optional)</mat-label>
            <input matInput formControlName="reason" maxlength="255" autocomplete="off" />
            <mat-hint>For example "Delivery from supplier" or "Melted in the heat".</mat-hint>
          </mat-form-field>
        </div>

        @if (problem(); as message) {
          <p class="mt-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" (click)="dialogRef.close()">Cancel</button>
        <button matButton="filled" type="submit" [disabled]="saving()">{{ saving() ? 'Saving…' : 'Save' }}</button>
      </mat-dialog-actions>
    </form>
  `,
})
export class StockChangeDialog {
  protected readonly data = inject<StockChangeData>(MAT_DIALOG_DATA);
  protected readonly dialogRef = inject<MatDialogRef<StockChangeDialog, StockMovement>>(MatDialogRef);
  private readonly api = inject(ProductAdminApi);

  protected readonly choices = CHOICES;
  protected readonly saving = signal(false);
  protected readonly problem = signal<string | null>(null);

  protected readonly form = new FormGroup({
    type: new FormControl<AdminMovement>('RESTOCK', { nonNullable: true }),
    quantity: new FormControl<number | null>(null, [Validators.required, Validators.min(1)]),
    reason: new FormControl('', { nonNullable: true }),
  });

  private readonly type = toSignal(this.form.controls.type.valueChanges, { initialValue: this.form.controls.type.value });
  private readonly quantity = toSignal(this.form.controls.quantity.valueChanges, { initialValue: null });

  protected readonly quantityLabel = computed(() => CHOICES.find((choice) => choice.type === this.type())!.quantityLabel);

  /** The stock after saving, shown under the number (wrapped so that 0 still shows). */
  protected readonly newTotal = computed(() => {
    const quantity = this.quantity();
    if (quantity === null || quantity === undefined || Number.isNaN(quantity)) {
      return null;
    }
    const stock = this.data.stockOnHand;
    switch (this.type()) {
      case 'RESTOCK':
        return { value: stock + quantity };
      case 'ADJUSTMENT':
        return { value: quantity };
      default:
        return { value: stock - quantity };
    }
  });

  constructor() {
    this.form.controls.type.valueChanges.subscribe((type) => {
      // A shelf count may be 0; the other changes need at least 1 item.
      this.form.controls.quantity.setValidators([Validators.required, Validators.min(type === 'ADJUSTMENT' ? 0 : 1)]);
      this.form.controls.quantity.updateValueAndValidity();
    });
  }

  protected async save(): Promise<void> {
    this.problem.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if ((this.newTotal()?.value ?? 0) < 0) {
      return; // the hint under the number already explains it
    }
    const { type, quantity, reason } = this.form.getRawValue();
    this.saving.set(true);
    try {
      const movement = await firstValueFrom(
        this.api.recordStockMovement(this.data.productId, { type, quantity: quantity!, reason }),
      );
      this.dialogRef.close(movement);
    } catch (error) {
      const onQuantity = fieldProblems(error)['quantity'];
      if (onQuantity) {
        this.form.controls.quantity.setErrors({ server: onQuantity });
        this.form.controls.quantity.markAsTouched();
      } else {
        this.problem.set(problemMessage(error, 'The stock change could not be saved. Please try again.'));
      }
    } finally {
      this.saving.set(false);
    }
  }
}

export function openStockChange(dialog: MatDialog, data: StockChangeData): Observable<StockMovement | undefined> {
  return dialog.open<StockChangeDialog, StockChangeData, StockMovement>(StockChangeDialog, { data, width: '440px' }).afterClosed();
}
