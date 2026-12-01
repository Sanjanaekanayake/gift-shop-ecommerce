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
import { AdminCategory, CategoryAdminApi, CategoryDetails } from '@giftshop/api-client';
import { CATALOG_ICON_KEYS, CATALOG_ICONS, CatalogIcon, catalogIconSymbol } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { askToConfirm } from '../../shared/confirm-dialog';
import { fieldProblems, problemMessage } from '../../shared/problem-details';
import { SLUG_PATTERN, slugFromName } from '../../shared/slug-from-name';

const ACCEPTED_IMAGE_TYPES = ['image/jpeg', 'image/png'];
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

/** Create a category (/categories/new) or edit one (/categories/:id), including its picture. */
@Component({
  selector: 'admin-category-form-page',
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
  templateUrl: './category-form-page.html',
})
export class CategoryFormPage implements OnInit {
  private readonly api = inject(CategoryAdminApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly categoryId: string | null = inject(ActivatedRoute).snapshot.paramMap.get('id');

  protected readonly isNew = this.categoryId === null;
  protected readonly category = signal<AdminCategory | null>(null);
  protected readonly loading = signal(!this.isNew);
  protected readonly loadFailed = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly formProblem = signal<string | null>(null);
  protected readonly imageBusy = signal(false);
  protected readonly imageProblem = signal<string | null>(null);

  protected readonly icons = CATALOG_ICON_KEYS.map((key) => ({ key, ...CATALOG_ICONS[key] }));
  protected readonly iconSymbol = catalogIconSymbol;

  protected readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(80)] }),
    slug: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(100), Validators.pattern(SLUG_PATTERN)],
    }),
    tagline: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(120)] }),
    description: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(2000)] }),
    icon: new FormControl<CatalogIcon | null>('GIFT'),
    showOnHomepage: new FormControl(true, { nonNullable: true }),
    showInMenu: new FormControl(true, { nonNullable: true }),
    active: new FormControl(true, { nonNullable: true }),
  });

  /** For a new category the web address follows the name until the admin edits it. */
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
      this.showCategory(await firstValueFrom(this.api.get(this.categoryId!)));
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The category could not be loaded.'));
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
    const details: CategoryDetails = this.form.getRawValue();
    try {
      if (this.isNew) {
        const created = await firstValueFrom(this.api.create(details));
        this.snackBar.open('Category created. You can add a picture now.', undefined, { duration: 4000 });
        await this.router.navigate(['/categories', created.id], { replaceUrl: true });
      } else {
        this.showCategory(await firstValueFrom(this.api.update(this.categoryId!, details)));
        this.snackBar.open('Changes saved.', undefined, { duration: 2500 });
      }
    } catch (error) {
      this.showSaveProblem(error);
    } finally {
      this.saving.set(false);
    }
  }

  protected async imageChosen(input: HTMLInputElement): Promise<void> {
    const image = input.files?.[0];
    input.value = ''; // choosing the same file again should upload again
    if (!image || !this.categoryId) {
      return;
    }
    this.imageProblem.set(null);
    if (!ACCEPTED_IMAGE_TYPES.includes(image.type)) {
      this.imageProblem.set('Please choose a JPEG or PNG image.');
      return;
    }
    if (image.size > MAX_IMAGE_BYTES) {
      this.imageProblem.set('The image is larger than 5 MB. Please choose a smaller one.');
      return;
    }
    this.imageBusy.set(true);
    try {
      this.category.set(await firstValueFrom(this.api.uploadImage(this.categoryId, image)));
      this.snackBar.open('Picture updated.', undefined, { duration: 2500 });
    } catch (error) {
      this.imageProblem.set(problemMessage(error, 'The picture could not be uploaded.'));
    } finally {
      this.imageBusy.set(false);
    }
  }

  protected async removeImage(): Promise<void> {
    if (!this.categoryId) {
      return;
    }
    this.imageBusy.set(true);
    this.imageProblem.set(null);
    try {
      this.category.set(await firstValueFrom(this.api.removeImage(this.categoryId)));
    } catch (error) {
      this.imageProblem.set(problemMessage(error, 'The picture could not be removed.'));
    } finally {
      this.imageBusy.set(false);
    }
  }

  protected async delete(): Promise<void> {
    const category = this.category();
    if (!category) {
      return;
    }
    const confirmed = await firstValueFrom(
      askToConfirm(this.dialog, {
        title: `Delete "${category.name}"?`,
        message: 'It disappears from the shop straight away. This cannot be undone. To take it down for a while, hide it instead.',
        confirmLabel: 'Delete category',
      }),
    );
    if (!confirmed) {
      return;
    }
    try {
      await firstValueFrom(this.api.delete(category.id));
      this.snackBar.open(`"${category.name}" deleted.`, undefined, { duration: 3000 });
      await this.router.navigate(['/categories']);
    } catch (error) {
      this.formProblem.set(problemMessage(error, 'The category could not be deleted.'));
    }
  }

  private showCategory(category: AdminCategory): void {
    this.category.set(category);
    this.form.reset({
      name: category.name,
      slug: category.slug,
      tagline: category.tagline ?? '',
      description: category.description ?? '',
      icon: category.icon,
      showOnHomepage: category.showOnHomepage,
      showInMenu: category.showInMenu,
      active: category.active,
    });
  }

  private showSaveProblem(error: unknown): void {
    const problems = fieldProblems(error);
    let shownOnField = false;
    for (const [field, message] of Object.entries(problems)) {
      const control = this.form.get(field);
      if (control) {
        control.setErrors({ server: message });
        control.markAsTouched();
        shownOnField = true;
      }
    }
    const message = problemMessage(error, 'The category could not be saved. Please try again.');
    if (!shownOnField && message.includes('web address')) {
      this.form.controls.slug.setErrors({ server: message });
      this.form.controls.slug.markAsTouched();
    } else if (!shownOnField) {
      this.formProblem.set(message);
    }
  }
}
