import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProductList } from '@giftshop/api-client';
import { ProductCard } from './product-card';

/**
 * A page of products with "Previous / Next" links. Pages appear in the address as ?page=2 (counted
 * from 1 for people), so each page can be shared and is rendered on the server.
 */
@Component({
  selector: 'shop-product-grid',
  imports: [RouterLink, ProductCard],
  template: `
    @let list = products();
    @if (list.items.length === 0) {
      <p class="rounded border border-dashed border-line bg-white p-8 text-center text-sm text-muted">{{ emptyMessage() }}</p>
    } @else {
      <ul class="grid grid-cols-2 gap-3 md:grid-cols-3 md:gap-5 lg:grid-cols-4">
        @for (product of list.items; track product.slug) {
          <li class="min-w-0"><shop-product-card [product]="product" /></li>
        }
      </ul>

      @if (list.totalPages > 1) {
        <nav class="mt-8 flex items-center justify-center gap-6 text-xs uppercase tracking-[0.1em]" aria-label="Pages">
          @if (list.page > 0) {
            <a routerLink="." [queryParams]="{ page: list.page === 1 ? null : list.page }" queryParamsHandling="merge" class="text-cocoa no-underline hover:text-rose"
              >← Previous</a
            >
          }
          <span class="text-muted">Page {{ list.page + 1 }} of {{ list.totalPages }}</span>
          @if (hasNextPage()) {
            <a routerLink="." [queryParams]="{ page: list.page + 2 }" queryParamsHandling="merge" class="text-cocoa no-underline hover:text-rose">Next →</a>
          }
        </nav>
      }
    }
  `,
})
export class ProductGrid {
  readonly products = input.required<ShopProductList>();
  readonly emptyMessage = input('New gifts are on their way. Please check back soon.');

  protected readonly hasNextPage = computed(() => this.products().page + 1 < this.products().totalPages);
}

/** Products per page on category and occasion pages. */
export const PRODUCTS_PER_PAGE = 24;

/** "?page=2" in the address is page index 1 for the API; anything missing or odd is the first page. */
export function pageIndexFrom(pageParameter: string | null): number {
  const page = Number.parseInt(pageParameter ?? '', 10);
  return Number.isFinite(page) && page > 1 ? page - 1 : 0;
}
