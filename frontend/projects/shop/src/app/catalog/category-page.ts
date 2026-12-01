import { HttpErrorResponse } from '@angular/common/http';
import { Component, RESPONSE_INIT, effect, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopCategory } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { catchError, map, of, switchMap } from 'rxjs';

type CategoryLookup =
  | { state: 'loading' }
  | { state: 'found'; category: ShopCategory }
  | { state: 'not-found' }
  | { state: 'unavailable' };

/** /category/:slug — the category's name, picture and description. Products are listed here from Stage 3. */
@Component({
  selector: 'shop-category-page',
  imports: [RouterLink],
  template: `
    @switch (lookup().state) {
      @case ('found') {
        @let category = found()!;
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
        <p class="mt-10 rounded border border-dashed border-line bg-white p-8 text-center text-sm text-muted">
          New gifts for this collection are on their way. Please check back soon.
        </p>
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
  /** Only present while rendering on the server: lets a missing category answer with HTTP 404. */
  private readonly response = inject(RESPONSE_INIT, { optional: true });

  protected readonly iconSymbol = catalogIconSymbol;
  protected readonly lookup = toSignal(
    inject(ActivatedRoute).paramMap.pipe(
      switchMap((params) =>
        this.api.category(params.get('slug') ?? '').pipe(
          map((category): CategoryLookup => ({ state: 'found', category })),
          catchError((error: unknown) =>
            of<CategoryLookup>(
              error instanceof HttpErrorResponse && error.status === 404 ? { state: 'not-found' } : { state: 'unavailable' },
            ),
          ),
        ),
      ),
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

  protected found(): ShopCategory | null {
    const lookup = this.lookup();
    return lookup.state === 'found' ? lookup.category : null;
  }
}
