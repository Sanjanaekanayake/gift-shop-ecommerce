import { Component, computed, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopProductList, ShopProductSort } from '@giftshop/api-client';
import { catchError, map, of, switchMap } from 'rxjs';
import { PRODUCTS_PER_PAGE, ProductGrid, pageIndexFrom } from './product-grid';
import { ShopCategories } from './shop-categories';

interface PriceRange {
  key: string;
  label: string;
  min?: number;
  max?: number;
}

/** Price ranges shoppers can pick; the key appears in the address as ?price=under-2000. */
export const PRICE_RANGES: PriceRange[] = [
  { key: 'under-2000', label: 'Under Rs. 2,000', max: 1999.99 },
  { key: '2000-4000', label: 'Rs. 2,000 – 4,000', min: 2000, max: 4000 },
  { key: 'over-4000', label: 'Over Rs. 4,000', min: 4000.01 },
];

const SORTS: { value: ShopProductSort; label: string }[] = [
  { value: 'featured', label: 'Our favourites' },
  { value: 'newest', label: 'Newest' },
  { value: 'price-low', label: 'Price: low to high' },
  { value: 'price-high', label: 'Price: high to low' },
];

type ListState = { state: 'loading' } | { state: 'loaded'; list: ShopProductList } | { state: 'unavailable' };

/**
 * /shop: every gift in the shop, with search words, category, price and sort. All choices live in the
 * address (?q=&category=&price=&sort=&page=), so results can be shared and are rendered on the server.
 */
@Component({
  selector: 'shop-shop-page',
  imports: [RouterLink, ProductGrid],
  template: `
    <div class="mt-8">
      <div class="shop-eyebrow">All our gifts</div>
      <h1 class="mt-2 font-serif text-[36px] font-medium leading-tight text-cocoa md:text-[44px]">
        @if (query().q) {
          Results for “{{ query().q }}”
        } @else {
          Shop all gifts
        }
      </h1>
    </div>

    <form role="search" class="mt-5 flex max-w-xl gap-2" (submit)="searchFor($event, words.value)">
      <label for="shop-search" class="sr-only">Search gifts</label>
      <input #words id="shop-search" type="search" class="shop-input" placeholder="Search chocolates, teddies, hampers…"
        [value]="query().q" autocomplete="off" />
      <button type="submit" class="shop-button shrink-0">Search</button>
    </form>

    <div class="mt-5 flex flex-wrap items-center gap-2" role="group" aria-label="Category">
      <a routerLink="." [queryParams]="{ category: null, page: null }" queryParamsHandling="merge" [class]="chip(!query().category)">All</a>
      @for (category of categories(); track category.slug) {
        <a routerLink="." [queryParams]="{ category: category.slug, page: null }" queryParamsHandling="merge"
          [class]="chip(query().category === category.slug)">{{ category.name }}</a>
      }
    </div>

    <div class="mt-3 flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap gap-2" role="group" aria-label="Price">
        @for (range of priceRanges; track range.key) {
          <a routerLink="." [queryParams]="{ price: query().price === range.key ? null : range.key, page: null }"
            queryParamsHandling="merge" [class]="chip(query().price === range.key)">{{ range.label }}</a>
        }
      </div>
      <label class="flex items-center gap-2 text-xs text-muted">
        Sort by
        <select class="shop-input !w-auto !py-1.5" (change)="sortBy($any($event.target).value)">
          @for (sort of sorts; track sort.value) {
            <option [value]="sort.value" [selected]="sort.value === query().sort">{{ sort.label }}</option>
          }
        </select>
      </label>
    </div>

    <div class="mt-6">
      @switch (result().state) {
        @case ('loaded') {
          @if (loaded(); as list) {
            <p class="mb-3 text-xs text-muted" aria-live="polite">{{ list.totalItems }} {{ list.totalItems === 1 ? 'gift' : 'gifts' }}</p>
            <shop-product-grid [products]="list" emptyMessage="No gifts match. Try other words or fewer filters." />
          }
        }
        @case ('unavailable') {
          <p class="rounded border border-line bg-white p-5 text-sm text-muted">Our gift collection is taking a little break. Please try again in a moment.</p>
        }
        @default {
          <p class="text-sm text-muted">Finding gifts…</p>
        }
      }
    </div>
  `,
})
export class ShopPage {
  private readonly api = inject(ShopCatalogueApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly title = inject(Title);

  protected readonly priceRanges = PRICE_RANGES;
  protected readonly sorts = SORTS;
  private readonly allCategories = inject(ShopCategories).all;
  protected readonly categories = computed(() => this.allCategories() ?? []);

  private readonly query$ = this.route.queryParamMap.pipe(
    map((params) => ({
      q: (params.get('q') ?? '').trim(),
      category: params.get('category') ?? '',
      price: params.get('price') ?? '',
      sort: (SORTS.some((sort) => sort.value === params.get('sort')) ? params.get('sort') : 'featured') as ShopProductSort,
      page: pageIndexFrom(params.get('page')),
    })),
  );

  protected readonly query = toSignal(this.query$, { requireSync: true });

  protected readonly result = toSignal(
    this.query$.pipe(
      switchMap((query) => {
        const range = PRICE_RANGES.find((candidate) => candidate.key === query.price);
        return this.api
          .products({
            q: query.q || undefined,
            category: query.category || undefined,
            minPrice: range?.min,
            maxPrice: range?.max,
            sort: query.sort === 'featured' ? undefined : query.sort,
            page: query.page,
            size: PRODUCTS_PER_PAGE,
          })
          .pipe(
            map((list): ListState => ({ state: 'loaded', list })),
            catchError(() => of<ListState>({ state: 'unavailable' })),
          );
      }),
    ),
    { initialValue: { state: 'loading' } as ListState },
  );

  protected readonly loaded = computed(() => {
    const result = this.result();
    return result.state === 'loaded' ? result.list : null;
  });

  constructor() {
    effect(() => {
      const q = this.query().q;
      this.title.setTitle(q ? `“${q}” | Aachi's` : "Shop all gifts | Aachi's");
    });
  }

  protected chip(selected: boolean): string {
    return (
      'rounded-full border px-3 py-1 text-xs no-underline transition ' +
      (selected ? 'border-cocoa bg-cocoa text-white' : 'border-line bg-white text-cocoa hover:border-cocoa')
    );
  }

  protected searchFor(event: Event, words: string): void {
    event.preventDefault();
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { q: words.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected sortBy(sort: string): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { sort: sort === 'featured' ? null : sort, page: null },
      queryParamsHandling: 'merge',
    });
  }
}
