import { HttpErrorResponse } from '@angular/common/http';
import { Component, RESPONSE_INIT, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopCategory, ShopProductList } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { catchError, combineLatest, forkJoin, map, of, switchMap } from 'rxjs';
import { PRODUCTS_PER_PAGE, ProductGrid, pageIndexFrom } from './product-grid';

type CategoryLookup =
  | { state: 'loading' }
  | { state: 'found'; category: ShopCategory; products: ShopProductList | null }
  | { state: 'not-found' }
  | { state: 'unavailable' };

/** /category/:slug?page=2 — the category's name, picture and description, then its products. */
@Component({
  selector: 'shop-category-page',
  imports: [RouterLink, ProductGrid],
  template: `
    @switch (lookup().state) {
      @case ('found') {
        @let category = found()!.category;
        @let products = found()!.products;
        <nav class="mt-6 flex gap-1.5 text-xs text-muted" aria-label="Breadcrumb">
          <a routerLink="/" class="no-underline hover:text-rose">Home</a>
          <span aria-hidden="true">/</span>
          <span aria-current="page">{{ category.name }}</span>
        </nav>
        <section class="mt-4 grid items-center gap-6 rounded-[5px] bg-cream p-6 md:grid-cols-[auto_1fr] md:p-10">
          <div class="grid size-28 place-items-center overflow-hidden rounded-full bg-paper text-5xl md:size-36">
            @if (category.imageUrl) {
              <img [src]="category.imageUrl" [alt]="category.name" width="144" height="144" class="size-full object-cover" />
            } @else {
              <span aria-hidden="true">{{ iconSymbol(category.icon) }}</span>
            }
          </div>
          <div>
            @if (category.tagline) {
              <div class="text-[10px] font-bold uppercase tracking-[0.22em] text-[#95665b]">{{ category.tagline }}</div>
            }
            <h1 class="mt-2 font-serif text-[40px] font-medium leading-tight text-cocoa md:text-5xl">{{ category.name }}</h1>
            @if (category.description) {
              <p class="mt-3 max-w-2xl whitespace-pre-line text-sm leading-7 text-[#6e5750]">{{ category.description }}</p>
            }
          </div>
        </section>

        <section class="mt-10" aria-label="Products">
          @if (products) {
            <shop-product-grid [products]="products" emptyMessage="New gifts for this collection are on their way. Please check back soon." />
          } @else {
            <p class="rounded border border-line bg-white p-5 text-sm text-muted">
              The gifts in this collection could not be loaded. Please try again in a moment.
            </p>
          }
        </section>
      }
      @case ('not-found') {
        <div class="py-20 text-center">
          <h1 class="font-serif text-4xl text-cocoa">We couldn't find that collection</h1>
          <p class="mt-3 text-sm text-muted">It may have been renamed or taken down for now.</p>
          <a routerLink="/" fragment="categories" class="mt-6 inline-block text-xs uppercase tracking-[0.1em] text-cocoa">Browse all categories</a>
        </div>
      }
      @case ('unavailable') {
        <p class="my-16 rounded border border-line bg-white p-5 text-sm text-muted">
          This page is taking a little break. Please try again in a moment.
        </p>
      }
    }
  `,
})
export class CategoryPage {
  private readonly api = inject(ShopCatalogueApi);
  private readonly title = inject(Title);
  private readonly route = inject(ActivatedRoute);
  /** Only present while rendering on the server: lets a missing category answer with HTTP 404. */
  private readonly response = inject(RESPONSE_INIT, { optional: true });

  protected readonly iconSymbol = catalogIconSymbol;
  protected readonly lookup = toSignal(
    combineLatest([this.route.paramMap, this.route.queryParamMap]).pipe(
      switchMap(([params, query]) => {
        const slug = params.get('slug') ?? '';
        return forkJoin({
          category: this.api.category(slug),
          products: this.api
            .products({ category: slug, page: pageIndexFrom(query.get('page')), size: PRODUCTS_PER_PAGE })
            .pipe(catchError(() => of(null))),
        }).pipe(
          map(({ category, products }): CategoryLookup => ({ state: 'found', category, products })),
          catchError((error: unknown) =>
            of<CategoryLookup>(
              error instanceof HttpErrorResponse && error.status === 404 ? { state: 'not-found' } : { state: 'unavailable' },
            ),
          ),
        );
      }),
    ),
    { initialValue: { state: 'loading' } as CategoryLookup },
  );

  constructor() {
    effect(() => {
      const lookup = this.lookup();
      if (lookup.state === 'found') {
        this.title.setTitle(`${lookup.category.name} | Aachi's`);
      } else if (lookup.state === 'not-found') {
        this.title.setTitle("Collection not found | Aachi's");
        if (this.response) {
          this.response.status = 404;
        }
      }
    });
  }

  protected found(): Extract<CategoryLookup, { state: 'found' }> | null {
    const lookup = this.lookup();
    return lookup.state === 'found' ? lookup : null;
  }
}
