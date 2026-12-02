import { HttpErrorResponse } from '@angular/common/http';
import { Component, RESPONSE_INIT, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopOccasion, ShopProductList } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { catchError, combineLatest, forkJoin, map, of, switchMap } from 'rxjs';
import { PRODUCTS_PER_PAGE, ProductGrid, pageIndexFrom } from './product-grid';

type OccasionLookup =
  | { state: 'loading' }
  | { state: 'found'; occasion: ShopOccasion; products: ShopProductList | null }
  | { state: 'not-found' }
  | { state: 'unavailable' };

/** /occasion/:slug?page=2 — gift ideas for one occasion, e.g. Birthday. */
@Component({
  selector: 'shop-occasion-page',
  imports: [RouterLink, ProductGrid],
  template: `
    @switch (lookup().state) {
      @case ('found') {
        @let occasion = found()!.occasion;
        @let products = found()!.products;
        <nav class="mt-6 flex gap-1.5 text-xs text-muted" aria-label="Breadcrumb">
          <a routerLink="/" class="no-underline hover:text-rose">Home</a>
          <span aria-hidden="true">/</span>
          <span aria-current="page">{{ occasion.name }}</span>
        </nav>
        <section class="mt-4 flex items-center gap-6 rounded-[5px] bg-[#f7eee8] p-6 md:p-10">
          <span class="grid size-24 shrink-0 place-items-center rounded-full bg-paper text-5xl md:size-28" aria-hidden="true">{{
            iconSymbol(occasion.icon)
          }}</span>
          <div>
            <div class="text-[10px] font-bold uppercase tracking-[0.22em] text-[#95665b]">Gift ideas for</div>
            <h1 class="mt-2 font-serif text-[40px] font-medium leading-tight text-cocoa md:text-5xl">{{ occasion.name }}</h1>
          </div>
        </section>

        <section class="mt-10" aria-label="Gift ideas">
          @if (products) {
            <shop-product-grid [products]="products" emptyMessage="Gift ideas for this occasion are on their way. Please check back soon." />
          } @else {
            <p class="rounded border border-line bg-white p-5 text-sm text-muted">
              The gift ideas could not be loaded. Please try again in a moment.
            </p>
          }
        </section>
      }
      @case ('not-found') {
        <div class="py-20 text-center">
          <h1 class="font-serif text-4xl text-cocoa">We couldn't find that occasion</h1>
          <p class="mt-3 text-sm text-muted">It may have been renamed or taken down for now.</p>
          <a routerLink="/" class="mt-6 inline-block text-xs uppercase tracking-[0.1em] text-cocoa">Back to the shop</a>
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
export class OccasionPage {
  private readonly api = inject(ShopCatalogueApi);
  private readonly title = inject(Title);
  private readonly route = inject(ActivatedRoute);
  /** Only present while rendering on the server: lets a missing occasion answer with HTTP 404. */
  private readonly response = inject(RESPONSE_INIT, { optional: true });

  protected readonly iconSymbol = catalogIconSymbol;
  protected readonly lookup = toSignal(
    combineLatest([this.route.paramMap, this.route.queryParamMap]).pipe(
      switchMap(([params, query]) => {
        const slug = params.get('slug') ?? '';
        return forkJoin({
          occasion: this.api.occasion(slug),
          products: this.api
            .products({ occasion: slug, page: pageIndexFrom(query.get('page')), size: PRODUCTS_PER_PAGE })
            .pipe(catchError(() => of(null))),
        }).pipe(
          map(({ occasion, products }): OccasionLookup => ({ state: 'found', occasion, products })),
          catchError((error: unknown) =>
            of<OccasionLookup>(
              error instanceof HttpErrorResponse && error.status === 404 ? { state: 'not-found' } : { state: 'unavailable' },
            ),
          ),
        );
      }),
    ),
    { initialValue: { state: 'loading' } as OccasionLookup },
  );

  constructor() {
    effect(() => {
      const lookup = this.lookup();
      if (lookup.state === 'found') {
        this.title.setTitle(`${lookup.occasion.name} gifts | Aachi's`);
      } else if (lookup.state === 'not-found') {
        this.title.setTitle("Occasion not found | Aachi's");
        if (this.response) {
          this.response.status = 404;
        }
      }
    });
  }

  protected found(): Extract<OccasionLookup, { state: 'found' }> | null {
    const lookup = this.lookup();
    return lookup.state === 'found' ? lookup : null;
  }
}
