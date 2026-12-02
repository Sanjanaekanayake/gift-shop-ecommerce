import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel, MatPrefix, MatSuffix } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  AdminCategory,
  AdminOccasion,
  AdminProduct,
  CategoryAdminApi,
  OccasionAdminApi,
  ProductAdminApi,
  ProductDetails,
  ProductStatus,
  StockMovement,
} from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { askToConfirm } from '../../shared/confirm-dialog';
import { fieldProblems, problemMessage } from '../../shared/problem-details';
import { SLUG_PATTERN, slugFromName } from '../../shared/slug-from-name';
import { PRODUCT_STATUSES, PRODUCT_STATUS_KEYS, STOCK_MOVEMENTS } from './product-labels';
import { openStockChange } from './stock-change-dialog';

const ACCEPTED_IMAGE_TYPES = ['image/jpeg', 'image/png'];
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
const MAX_IMAGES = 8;
const SKU_PATTERN = /^[A-Za-z0-9]+(-[A-Za-z0-9]+)*$/;

/**
 * Create a product (/products/new) or edit one (/products/:id): details, price, where it appears,
 * pictures and stock. The stock count changes only through "Change stock", which keeps a history.
 */
@Component({
  selector: 'admin-product-form-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    MatButton,
    MatFormField,
    MatLabel,
    MatHint,
    MatError,
    MatPrefix,
    MatSuffix,
    MatInput,
    MatSelect,
    MatOption,
    MatSlideToggle,
    MatProgressBar,
  ],
  templateUrl: './product-form-page.html',
})
export class ProductFormPage implements OnInit {
  private readonly api = inject(ProductAdminApi);
  private readonly categoryApi = inject(CategoryAdminApi);
  private readonly occasionApi = inject(OccasionAdminApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly productId: string | null = inject(ActivatedRoute).snapshot.paramMap.get('id');

  protected readonly isNew = this.productId === null;
  protected readonly product = signal<AdminProduct | null>(null);
  protected readonly categories = signal<AdminCategory[]>([]);
  protected readonly occasions = signal<AdminOccasion[]>([]);
  protected readonly stockHistory = signal<StockMovement[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly formProblem = signal<string | null>(null);
  protected readonly imagesBusy = signal(false);
  protected readonly imageProblem = signal<string | null>(null);

  protected readonly statuses = PRODUCT_STATUSES;
  protected readonly statusKeys = PRODUCT_STATUS_KEYS;
  protected readonly movementLabels = STOCK_MOVEMENTS;
  protected readonly maxImages = MAX_IMAGES;
  protected readonly rupees = formatRupees;

  protected readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(160)] }),
    slug: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(100), Validators.pattern(SLUG_PATTERN)] }),
    shortDescription: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(200)] }),
    description: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(5000)] }),
    brand: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(80)] }),
    tagLabel: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(30)] }),
    status: new FormControl<ProductStatus>('DRAFT', { nonNullable: true }),
    featured: new FormControl(false, { nonNullable: true }),
    giftWrappable: new FormControl(true, { nonNullable: true }),
    perishable: new FormControl(false, { nonNullable: true }),
    price: new FormControl<number | null>(null, [Validators.required, Validators.min(0)]),
    compareAtPrice: new FormControl<number | null>(null, [Validators.min(0.01)]),
    sku: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(60), Validators.pattern(SKU_PATTERN)] }),
    weightGrams: new FormControl<number | null>(null, [Validators.min(1), Validators.max(100000)]),
    lowStockAlert: new FormControl(3, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
    openingStock: new FormControl<number | null>(0, [Validators.min(0), Validators.max(100000)]),
    categoryIds: new FormControl<string[]>([], { nonNullable: true }),
    occasionIds: new FormControl<string[]>([], { nonNullable: true }),
  });

  private slugEditedByHand = false;

  async ngOnInit(): Promise<void> {
    if (this.isNew) {
      this.form.controls.name.valueChanges.subscribe((name) => {
        if (!this.slugEditedByHand) {
          this.form.controls.slug.setValue(slugFromName(name));
        }
      });
    }
    try {
      const [categories, occasions] = await Promise.all([
        firstValueFrom(this.categoryApi.list()),
        firstValueFrom(this.occasionApi.list()),
      ]);
      this.categories.set(categories);
      this.occasions.set(occasions);
      if (!this.isNew) {
        const [product, history] = await Promise.all([
          firstValueFrom(this.api.get(this.productId!)),
          firstValueFrom(this.api.stockHistory(this.productId!)),
        ]);
        this.showProduct(product);
        this.stockHistory.set(history);
      }
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The product could not be loaded.'));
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
      this.formProblem.set('Please correct the highlighted fields.');
      return;
    }
    this.saving.set(true);
    const details: ProductDetails = { ...this.form.getRawValue(), openingStock: this.isNew ? this.form.controls.openingStock.value : null };
    try {
      if (this.isNew) {
        const created = await firstValueFrom(this.api.create(details));
        this.snackBar.open('Product created. You can add pictures now.', undefined, { duration: 4000 });
        await this.router.navigate(['/products', created.id], { replaceUrl: true });
      } else {
        this.showProduct(await firstValueFrom(this.api.update(this.productId!, details)));
        this.snackBar.open('Changes saved.', undefined, { duration: 2500 });
      }
    } catch (error) {
      this.showSaveProblem(error);
    } finally {
      this.saving.set(false);
    }
  }

  /** Uploads the chosen pictures one after another, up to the limit of 8. */
  protected async imagesChosen(input: HTMLInputElement): Promise<void> {
    const chosen = Array.from(input.files ?? []);
    input.value = ''; // choosing the same files again should upload again
    if (chosen.length === 0 || !this.productId) {
      return;
    }
    this.imageProblem.set(null);
    const rejected = chosen.find((image) => !ACCEPTED_IMAGE_TYPES.includes(image.type) || image.size > MAX_IMAGE_BYTES);
    if (rejected) {
      this.imageProblem.set(`"${rejected.name}" is not a JPEG or PNG up to 5 MB. Nothing was uploaded.`);
      return;
    }
    const room = MAX_IMAGES - (this.product()?.images.length ?? 0);
    if (chosen.length > room) {
      this.imageProblem.set(`A product can have up to ${MAX_IMAGES} pictures. You can add ${room} more.`);
      return;
    }
    this.imagesBusy.set(true);
    try {
      for (const image of chosen) {
        this.product.set(await firstValueFrom(this.api.addImage(this.productId, image)));
      }
      this.snackBar.open(chosen.length === 1 ? 'Picture added.' : `${chosen.length} pictures added.`, undefined, { duration: 2500 });
    } catch (error) {
      this.imageProblem.set(problemMessage(error, 'A picture could not be uploaded.'));
    } finally {
      this.imagesBusy.set(false);
    }
  }

  /** Moves a picture one place; position 0 is the main picture. */
  protected async moveImage(from: number, to: number): Promise<void> {
    const product = this.product();
    if (!product || to < 0 || to >= product.images.length) {
      return;
    }
    const ids = product.images.map((image) => image.id);
    [ids[from], ids[to]] = [ids[to], ids[from]];
    await this.changeImages(() => this.api.arrangeImages(product.id, ids), 'The new order could not be saved.');
  }

  protected async removeImage(imageId: string): Promise<void> {
    const product = this.product();
    if (product) {
      await this.changeImages(() => this.api.removeImage(product.id, imageId), 'The picture could not be removed.');
    }
  }

  protected async changeStock(): Promise<void> {
    const product = this.product();
    if (!product) {
      return;
    }
    const movement = await firstValueFrom(
      openStockChange(this.dialog, { productId: product.id, productName: product.name, stockOnHand: product.stockOnHand }),
    );
    if (movement) {
      this.product.set({ ...product, stockOnHand: movement.stockAfter });
      this.stockHistory.update((history) => [movement, ...history]);
      this.snackBar.open(`Stock is now ${movement.stockAfter}.`, undefined, { duration: 2500 });
    }
  }

  protected async delete(): Promise<void> {
    const product = this.product();
    if (!product) {
      return;
    }
    const confirmed = await firstValueFrom(
      askToConfirm(this.dialog, {
        title: `Delete "${product.name}"?`,
        message:
          'Its pictures and stock history are removed too. This cannot be undone. To stop selling it, set its status to Hidden or Archived instead.',
        confirmLabel: 'Delete product',
      }),
    );
    if (!confirmed) {
      return;
    }
    try {
      await firstValueFrom(this.api.delete(product.id));
      this.snackBar.open(`"${product.name}" deleted.`, undefined, { duration: 3000 });
      await this.router.navigate(['/products']);
    } catch (error) {
      this.formProblem.set(problemMessage(error, 'The product could not be deleted.'));
    }
  }

  protected movementQuantity(movement: StockMovement): string {
    return movement.quantity > 0 ? `+${movement.quantity}` : `${movement.quantity}`;
  }

  private async changeImages(change: () => ReturnType<ProductAdminApi['removeImage']>, fallback: string): Promise<void> {
    this.imagesBusy.set(true);
    this.imageProblem.set(null);
    try {
      this.product.set(await firstValueFrom(change()));
    } catch (error) {
      this.imageProblem.set(problemMessage(error, fallback));
    } finally {
      this.imagesBusy.set(false);
    }
  }

  private showProduct(product: AdminProduct): void {
    this.product.set(product);
    this.form.reset({
      name: product.name,
      slug: product.slug,
      shortDescription: product.shortDescription ?? '',
      description: product.description ?? '',
      brand: product.brand ?? '',
      tagLabel: product.tagLabel ?? '',
      status: product.status,
      featured: product.featured,
      giftWrappable: product.giftWrappable,
      perishable: product.perishable,
      price: product.price,
      compareAtPrice: product.compareAtPrice,
      sku: product.sku,
      weightGrams: product.weightGrams,
      lowStockAlert: product.lowStockAlert,
      openingStock: null,
      categoryIds: product.categoryIds,
      occasionIds: product.occasionIds,
    });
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
    const message = problemMessage(error, 'The product could not be saved. Please try again.');
    if (!shownOnField && message.includes('web address')) {
      this.form.controls.slug.setErrors({ server: message });
      this.form.controls.slug.markAsTouched();
    } else if (shownOnField) {
      this.formProblem.set('Please correct the highlighted fields.');
    } else {
      this.formProblem.set(message);
    }
  }
}
