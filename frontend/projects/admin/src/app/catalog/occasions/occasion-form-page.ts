import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel, MatPrefix } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminOccasion, OccasionAdminApi, OccasionDetails } from '@giftshop/api-client';
import { CATALOG_ICON_KEYS, CATALOG_ICONS, CatalogIcon } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { askToConfirm } from '../../shared/confirm-dialog';
import { fieldProblems, problemMessage } from '../../shared/problem-details';
import { SLUG_PATTERN, slugFromName } from '../../shared/slug-from-name';

/** Create an occasion (/occasions/new) or edit one (/occasions/:id). */
@Component({
  selector: 'admin-occasion-form-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButton,
    MatFormField,
    MatLabel,
    MatHint,
    MatError,
    MatPrefix,
    MatInput,
    MatSelect,
    MatOption,
    MatSlideToggle,
    MatProgressBar,
  ],
  template: `
    <a routerLink="/occasions" class="text-sm text-muted no-underline hover:text-cocoa">← All occasions</a>
    <h1 class="mt-3 font-serif text-4xl font-semibold text-cocoa">
      {{ isNew ? 'New occasion' : (occasion()?.name ?? 'Edit occasion') }}
    </h1>

    <div class="mt-4 h-1">
      @if (loading() || saving()) {
        <mat-progress-bar mode="indeterminate" aria-label="Working" />
      }
    </div>

    @if (loadFailed(); as message) {
      <div class="mt-4 rounded border border-line bg-white p-5 text-sm" role="alert">
        {{ message }} <a routerLink="/occasions">Back to occasions</a>
      </div>
    } @else if (!loading()) {
      <form [formGroup]="form" (ngSubmit)="save()" class="mt-4 max-w-2xl rounded border border-line bg-white p-5 sm:p-6" novalidate>
        @if (formProblem(); as problem) {
          <div class="mb-5 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ problem }}</div>
        }

        <div class="grid items-start gap-x-4 gap-y-5 sm:grid-cols-2">
          <mat-form-field>
            <mat-label>Name</mat-label>
            <input matInput formControlName="name" maxlength="80" autocomplete="off" required />
            <mat-hint>For example "Birthday".</mat-hint>
            @if (form.controls.name.hasError('required')) {
              <mat-error>Enter a name.</mat-error>
            } @else if (form.controls.name.hasError('server')) {
              <mat-error>{{ form.controls.name.getError('server') }}</mat-error>
            }
          </mat-form-field>

          <mat-form-field>
            <mat-label>Icon</mat-label>
            <mat-select formControlName="icon">
              @for (icon of icons; track icon.key) {
                <mat-option [value]="icon.key">{{ icon.symbol }}&nbsp; {{ icon.label }}</mat-option>
              }
            </mat-select>
          </mat-form-field>

          <mat-form-field class="sm:col-span-2">
            <mat-label>Web address</mat-label>
            <span matTextPrefix class="text-muted">/occasion/</span>
            <input matInput formControlName="slug" maxlength="100" autocomplete="off" (input)="slugTyped()" />
            @if (isNew) {
              <mat-hint>Made from the name. Lower-case letters, numbers and hyphens.</mat-hint>
            } @else {
              <mat-hint>Changing it breaks links that people have saved or shared.</mat-hint>
            }
            @if (form.controls.slug.hasError('pattern')) {
              <mat-error>Use lower-case letters, numbers and single hyphens, e.g. mothers-day.</mat-error>
            } @else if (form.controls.slug.hasError('server')) {
              <mat-error>{{ form.controls.slug.getError('server') }}</mat-error>
            }
          </mat-form-field>
        </div>

        <div class="mt-4 border-t border-line pt-5">
          <mat-slide-toggle formControlName="active">Visible in the shop</mat-slide-toggle>
        </div>

        <div class="mt-6 flex flex-wrap items-center gap-3 border-t border-line pt-5">
          <button matButton="filled" type="submit" [disabled]="saving()">
            {{ saving() ? 'Saving…' : isNew ? 'Create occasion' : 'Save changes' }}
          </button>
          <a matButton routerLink="/occasions">Cancel</a>
          @if (!isNew) {
            <button matButton="outlined" type="button" class="danger-button ml-auto" (click)="delete()" [disabled]="saving()">Delete</button>
          }
        </div>
      </form>
    }
  `,
})
export class OccasionFormPage implements OnInit {
  private readonly api = inject(OccasionAdminApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly occasionId: string | null = inject(ActivatedRoute).snapshot.paramMap.get('id');

  protected readonly isNew = this.occasionId === null;
  protected readonly occasion = signal<AdminOccasion | null>(null);
  protected readonly loading = signal(!this.isNew);
  protected readonly loadFailed = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly formProblem = signal<string | null>(null);
  protected readonly icons = CATALOG_ICON_KEYS.map((key) => ({ key, ...CATALOG_ICONS[key] }));

  protected readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(80)] }),
    slug: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(100), Validators.pattern(SLUG_PATTERN)],
    }),
    icon: new FormControl<CatalogIcon | null>('GIFT'),
    active: new FormControl(true, { nonNullable: true }),
  });

  private slugEditedByHand = false;

  async ngOnInit(): Promise<void> {
    if (this.isNew) {
      this.form.controls.name.valueChanges.subscribe((name) => {
        if (!this.slugEditedByHand) {
          this.form.controls.slug.setValue(slugFromName(name));
        }
      });
      return;
    }
    try {
      this.showOccasion(await firstValueFrom(this.api.get(this.occasionId!)));
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The occasion could not be loaded.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected slugTyped(): void {
    this.slugEditedByHand = true;
  }

  protected async save(): Promise<void> {
    this.formProblem.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const details: OccasionDetails = this.form.getRawValue();
    try {
      if (this.isNew) {
        await firstValueFrom(this.api.create(details));
        this.snackBar.open('Occasion created.', undefined, { duration: 3000 });
        await this.router.navigate(['/occasions']);
      } else {
        this.showOccasion(await firstValueFrom(this.api.update(this.occasionId!, details)));
        this.snackBar.open('Changes saved.', undefined, { duration: 2500 });
      }
    } catch (error) {
      this.showSaveProblem(error);
    } finally {
      this.saving.set(false);
    }
  }

  protected async delete(): Promise<void> {
    const occasion = this.occasion();
    if (!occasion) {
      return;
    }
    const confirmed = await firstValueFrom(
      askToConfirm(this.dialog, {
        title: `Delete "${occasion.name}"?`,
        message: 'It disappears from the shop straight away. This cannot be undone. To take it down for a while, hide it instead.',
        confirmLabel: 'Delete occasion',
      }),
    );
    if (!confirmed) {
      return;
    }
    try {
      await firstValueFrom(this.api.delete(occasion.id));
      this.snackBar.open(`"${occasion.name}" deleted.`, undefined, { duration: 3000 });
      await this.router.navigate(['/occasions']);
    } catch (error) {
      this.formProblem.set(problemMessage(error, 'The occasion could not be deleted.'));
    }
  }

  private showOccasion(occasion: AdminOccasion): void {
    this.occasion.set(occasion);
    this.form.reset({ name: occasion.name, slug: occasion.slug, icon: occasion.icon, active: occasion.active });
  }

  private showSaveProblem(error: unknown): void {
    let shownOnField = false;
    for (const [field, message] of Object.entries(fieldProblems(error))) {
      const control = this.form.get(field);
      if (control) {
        control.setErrors({ server: message });
        control.markAsTouched();
        shownOnField = true;
      }
    }
    const message = problemMessage(error, 'The occasion could not be saved. Please try again.');
    if (!shownOnField && message.includes('web address')) {
      this.form.controls.slug.setErrors({ server: message });
      this.form.controls.slug.markAsTouched();
    } else if (!shownOnField) {
      this.formProblem.set(message);
    }
  }
}
