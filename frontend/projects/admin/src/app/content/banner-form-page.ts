import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminBanner, BannerAdminApi, BannerDetails, BannerPlacement } from '@giftshop/api-client';
import { firstValueFrom } from 'rxjs';
import { askToConfirm } from '../shared/confirm-dialog';
import { fieldProblems, problemMessage } from '../shared/problem-details';

/** Create a banner (/banners/new) or edit one (/banners/:id). Pictures can be added once it is saved. */
@Component({
  selector: 'admin-banner-form-page',
  imports: [ReactiveFormsModule, RouterLink, MatButton, MatFormField, MatLabel, MatHint, MatError, MatInput, MatRadioGroup, MatRadioButton, MatSlideToggle, MatProgressBar],
  template: `
    <a routerLink="/banners" class="text-sm text-muted no-underline hover:text-cocoa">← All banners</a>
    <h1 class="mt-3 font-serif text-4xl font-semibold text-cocoa">{{ isNew ? 'New banner' : (banner()?.title ?? 'Edit banner') }}</h1>

    <div class="mt-4 h-1">
      @if (loading() || saving()) { <mat-progress-bar mode="indeterminate" aria-label="Working" /> }
    </div>

    @if (!loading()) {
      <div class="mt-4 grid items-start gap-6 lg:grid-cols-[1fr_300px]">
        <form [formGroup]="form" (ngSubmit)="save()" class="rounded border border-line bg-white p-5 sm:p-6" novalidate>
          @if (problem(); as message) {
            <div class="mb-5 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</div>
          }
          <mat-radio-group formControlName="placement" class="flex flex-wrap gap-4" aria-label="Where it appears">
            <mat-radio-button value="HERO">Hero (top of the home page)</mat-radio-button>
            <mat-radio-button value="PROMO">Promo panel</mat-radio-button>
          </mat-radio-group>

          <div class="mt-4 grid items-start gap-x-4 gap-y-5 sm:grid-cols-2">
            <mat-form-field class="sm:col-span-2">
              <mat-label>Small line above the title</mat-label>
              <input matInput formControlName="eyebrow" maxlength="80" placeholder="Thoughtful gifts · Beautiful chocolates" />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Title</mat-label>
              <input matInput formControlName="title" maxlength="120" placeholder="Make someone" />
              @if (form.controls.title.hasError('required')) { <mat-error>Enter a title.</mat-error> }
            </mat-form-field>
            <mat-form-field>
              <mat-label>Highlighted words (optional)</mat-label>
              <input matInput formControlName="highlight" maxlength="60" placeholder="smile." />
              <mat-hint>Shown after the title in rose italics.</mat-hint>
            </mat-form-field>
            <mat-form-field class="sm:col-span-2">
              <mat-label>Text (optional)</mat-label>
              <textarea matInput formControlName="subtitle" maxlength="255" rows="2"></textarea>
            </mat-form-field>
            <mat-form-field>
              <mat-label>Button text (optional)</mat-label>
              <input matInput formControlName="buttonLabel" maxlength="40" placeholder="Shop hampers" />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Button goes to</mat-label>
              <input matInput formControlName="link" maxlength="255" placeholder="/category/gift-hampers" />
              <mat-hint>A shop address starting with /, or https://…</mat-hint>
              @if (form.controls.link.hasError('server')) { <mat-error>{{ form.controls.link.getError('server') }}</mat-error> }
            </mat-form-field>
            <mat-form-field>
              <mat-label>Show from (optional)</mat-label>
              <input matInput type="datetime-local" formControlName="startsAt" />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Show until (optional)</mat-label>
              <input matInput type="datetime-local" formControlName="endsAt" />
              @if (form.controls.endsAt.hasError('server')) { <mat-error>{{ form.controls.endsAt.getError('server') }}</mat-error> }
            </mat-form-field>
            <mat-slide-toggle formControlName="active" class="sm:col-span-2">Show this banner</mat-slide-toggle>
          </div>

          <div class="mt-6 flex flex-wrap justify-between gap-3">
            @if (!isNew) {
              <button matButton="outlined" type="button" class="danger-button" (click)="delete()">Delete banner</button>
            } @else {
              <span></span>
            }
            <button matButton="filled" type="submit" [disabled]="saving()">{{ saving() ? 'Saving…' : 'Save' }}</button>
          </div>
        </form>

        <section class="rounded border border-line bg-white p-5" aria-labelledby="picture-heading">
          <h2 id="picture-heading" class="font-serif text-xl text-cocoa">Picture</h2>
          @if (isNew) {
            <p class="mt-2 text-sm text-muted">Save the banner first, then add a picture.</p>
          } @else {
            @if (banner()?.imageUrl; as url) {
              <img [src]="url" alt="" class="mt-3 w-full rounded border border-line" />
              <button matButton type="button" class="mt-2" (click)="removeImage()">Remove picture</button>
            } @else {
              <p class="mt-2 text-sm text-muted">Without a picture the hero shows the drawn gift box.</p>
            }
            <label class="mt-3 block">
              <span class="sr-only">Choose a picture</span>
              <input type="file" accept="image/jpeg,image/png" (change)="imageChosen($any($event.target))" class="text-sm" />
            </label>
            <p class="mt-1 text-xs text-muted">JPEG or PNG, up to 5 MB. Wide pictures work best.</p>
          }
        </section>
      </div>
    }
  `,
})
export class BannerFormPage implements OnInit {
  private readonly api = inject(BannerAdminApi);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  private readonly bannerId = inject(ActivatedRoute).snapshot.paramMap.get('id');

  protected readonly isNew = this.bannerId === null;
  protected readonly banner = signal<AdminBanner | null>(null);
  protected readonly loading = signal(!this.isNew);
  protected readonly saving = signal(false);
  protected readonly problem = signal<string | null>(null);

  protected readonly form = new FormGroup({
    placement: new FormControl<BannerPlacement>('HERO', { nonNullable: true }),
    eyebrow: new FormControl('', { nonNullable: true }),
    title: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    highlight: new FormControl('', { nonNullable: true }),
    subtitle: new FormControl('', { nonNullable: true }),
    buttonLabel: new FormControl('', { nonNullable: true }),
    link: new FormControl('', { nonNullable: true }),
    startsAt: new FormControl('', { nonNullable: true }),
    endsAt: new FormControl('', { nonNullable: true }),
    active: new FormControl(true, { nonNullable: true }),
  });

  async ngOnInit(): Promise<void> {
    if (this.isNew) {
      return;
    }
    try {
      this.show(await firstValueFrom(this.api.get(this.bannerId!)));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The banner could not be loaded.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected async save(): Promise<void> {
    this.problem.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const details: BannerDetails = {
      ...value,
      startsAt: value.startsAt ? new Date(value.startsAt).toISOString() : null,
      endsAt: value.endsAt ? new Date(value.endsAt).toISOString() : null,
    };
    this.saving.set(true);
    try {
      const saved = await firstValueFrom(this.isNew ? this.api.create(details) : this.api.update(this.bannerId!, details));
      this.snackBar.open('Banner saved.', undefined, { duration: 2500 });
      if (this.isNew) {
        await this.router.navigate(['/banners', saved.id]);
      } else {
        this.show(saved);
      }
    } catch (error) {
      for (const [field, message] of Object.entries(fieldProblems(error))) {
        this.form.get(field)?.setErrors({ server: message });
        this.form.get(field)?.markAsTouched();
      }
      this.problem.set(problemMessage(error, 'The banner could not be saved.'));
    } finally {
      this.saving.set(false);
    }
  }

  protected async imageChosen(input: HTMLInputElement): Promise<void> {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.saving.set(true);
    try {
      this.banner.set(await firstValueFrom(this.api.replaceImage(this.bannerId!, file)));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The picture could not be uploaded.'));
    } finally {
      this.saving.set(false);
    }
  }

  protected async removeImage(): Promise<void> {
    try {
      this.banner.set(await firstValueFrom(this.api.removeImage(this.bannerId!)));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The picture could not be removed.'));
    }
  }

  protected async delete(): Promise<void> {
    const confirmed = await firstValueFrom(
      askToConfirm(this.dialog, { title: 'Delete this banner?', message: 'It disappears from the home page.', confirmLabel: 'Delete' }),
    );
    if (!confirmed) {
      return;
    }
    try {
      await firstValueFrom(this.api.delete(this.bannerId!));
      await this.router.navigate(['/banners']);
    } catch (error) {
      this.problem.set(problemMessage(error, 'The banner could not be deleted.'));
    }
  }

  private show(banner: AdminBanner): void {
    this.banner.set(banner);
    this.form.setValue({
      placement: banner.placement,
      eyebrow: banner.eyebrow ?? '',
      title: banner.title,
      highlight: banner.highlight ?? '',
      subtitle: banner.subtitle ?? '',
      buttonLabel: banner.buttonLabel ?? '',
      link: banner.link ?? '',
      startsAt: toLocalInput(banner.startsAt),
      endsAt: toLocalInput(banner.endsAt),
      active: banner.active,
    });
  }
}

/** An ISO instant as the value of a datetime-local input (in the browser's time zone). */
function toLocalInput(instant: string | null): string {
  if (!instant) {
    return '';
  }
  const date = new Date(instant);
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
