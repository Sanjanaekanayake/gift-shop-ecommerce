import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { AdminProductSummary, ProductAdminApi, ProductStatus } from '@giftshop/api-client';
import { formatRupees } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { problemMessage } from '../../shared/problem-details';
import { PRODUCT_STATUSES } from './product-labels';

/** "Current" leaves out archived products, which are only kept for past orders. */
type StatusFilter = 'CURRENT' | ProductStatus;

const FILTERS: { value: StatusFilter; label: string }[] = [
  { value: 'CURRENT', label: 'All' },
  { value: 'ACTIVE', label: PRODUCT_STATUSES.ACTIVE.label },
  { value: 'DRAFT', label: PRODUCT_STATUSES.DRAFT.label },
  { value: 'INACTIVE', label: PRODUCT_STATUSES.INACTIVE.label },
  { value: 'ARCHIVED', label: PRODUCT_STATUSES.ARCHIVED.label },
];

/** Every product with its price, stock and status, most recently changed first. */
@Component({
  selector: 'admin-product-list-page',
  imports: [RouterLink, MatButton, MatProgressBar, MatFormField, MatLabel, MatInput],
  templateUrl: './product-list-page.html',
})
export class ProductListPage implements OnInit {
  private readonly api = inject(ProductAdminApi);

  protected readonly products = signal<AdminProductSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal<string | null>(null);
  protected readonly statusFilter = signal<StatusFilter>('CURRENT');
  protected readonly searchText = signal('');

  protected readonly filters = FILTERS;
  protected readonly statuses = PRODUCT_STATUSES;
  protected readonly rupees = formatRupees;

  protected readonly shown = computed(() => {
    const filter = this.statusFilter();
    const search = this.searchText().trim().toLowerCase();
    return this.products().filter(
      (product) =>
        (filter === 'CURRENT' ? product.status !== 'ARCHIVED' : product.status === filter) &&
        (search === '' || product.name.toLowerCase().includes(search) || product.sku.toLowerCase().includes(search)),
    );
  });

  protected readonly countFor = (filter: StatusFilter): number =>
    this.products().filter((product) => (filter === 'CURRENT' ? product.status !== 'ARCHIVED' : product.status === filter))
      .length;

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  protected async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(null);
    try {
      this.products.set(await firstValueFrom(this.api.list()));
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The products could not be loaded.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected searchTyped(input: HTMLInputElement): void {
    this.searchText.set(input.value);
  }

  protected isLowOnStock(product: AdminProductSummary): boolean {
    return product.stockOnHand > 0 && product.stockOnHand <= product.lowStockAlert;
  }
}
