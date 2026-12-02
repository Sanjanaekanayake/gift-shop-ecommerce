import { HttpErrorResponse } from '@angular/common/http';
import { Component, RESPONSE_INIT, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Meta, Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopProduct } from '@giftshop/api-client';
import { catalogIconSymbol, formatRupees } from '@giftshop/ui';
import { catchError, map, of, switchMap, tap } from 'rxjs';

type ProductLookup =
  | { state: 'loading' }
  | { state: 'found'; product: ShopProduct }
  | { state: 'not-found' }
  | { state: 'unavailable' };

/** /product/:slug — pictures, price, stock, description and where the product belongs. */
@Component({
  selector: 'shop-product-page',
  imports: [RouterLink],
  template: `
    @switch (lookup().state) {
      @case ('found') {
        @let product = found()!;
        <nav class="mt-6 flex flex-wrap gap-1.5 text-xs text-muted" aria-label="Breadcrumb">
          <a routerLink="/" class="no-underline hover:text-rose">Home</a>
          @if (product.categories[0]; as category) {
            <span aria-hidden="true">/</span>
            <a [routerLink]="['/category', category.slug]" class="no-underline hover:text-rose">{{ category.name }}</a>
          }
          <span aria-hidden="true">/</span>
          <span aria-current="page">{{ product.name }}</span>
        </nav>

        <div class="mt-5 grid gap-8 md:grid-cols-2 md:gap-12">
          <section aria-label="Pictures">
            <div
              class="grid aspect-square place-items-center overflow-hidden rounded bg-linear-to-br from-[#f6eee8] to-[#eee0d7]"
            >
              @if (selectedImage(); as imageUrl) {
                <img [src]="imageUrl" [alt]="product.name" width="800" height="800" class="size-full object-cover" />
              } @else {
                <span class="text-[120px] drop-shadow-[0_14px_10px_#38221f22]" aria-hidden="true">{{ iconSymbol(product.icon) }}</span>
              }
            </div>
            @if (product.imageUrls.length > 1) {
              <ul class="mt-3 grid grid-cols-5 gap-2">
                @for (imageUrl of product.imageUrls; track imageUrl; let position = $index) {
                  <li>
                    <button
                      type="button"
                      class="block aspect-square w-full overflow-hidden rounded border-2"
                      [class.border-cocoa]="position === selectedPosition()"
                      [class.border-transparent]="position !== selectedPosition()"
                      [attr.aria-label]="'Show picture ' + (position + 1)"
                      [attr.aria-pressed]="position === selectedPosition()"
                      (click)="selectedPosition.set(position)"
                    >
                      <img [src]="imageUrl" alt="" width="120" height="120" loading="lazy" class="size-full object-cover" />
                    </button>
                  </li>
                }
              </ul>
            }
          </section>

          <section>
            @if (product.tagLabel) {
              <div class="text-[10px] font-bold uppercase tracking-[0.22em] text-[#95665b]">{{ product.tagLabel }}</div>
            }
            <h1 class="mt-2 font-serif text-[36px] font-medium leading-tight text-cocoa md:text-[44px]">{{ product.name }}</h1>
            @if (product.brand) {
              <p class="mt-1 text-xs uppercase tracking-[0.1em] text-muted">by {{ product.brand }}</p>
            }

            <p class="mt-4 text-xl font-semibold text-cocoa">
              {{ rupees(product.price) }}
              @if (product.compareAtPrice) {
                <span class="ml-2 text-sm font-normal text-[#a99b93] line-through"><span class="sr-only">was </span>{{ rupees(product.compareAtPrice) }}</span>
                <span class="ml-2 rounded-sm bg-[#f3e1e1] px-1.5 py-0.5 text-[11px] font-medium text-[#8a3a3a]">
                  Save {{ rupees(product.compareAtPrice - product.price) }}
                </span>
              }
            </p>

            <p class="mt-3 text-sm" [class]="product.inStock && !product.fewLeft ? 'text-[#4f7a4f]' : 'text-[#8a3a3a]'">
              @if (!product.inStock) {
                Sold out for now
              } @else if (product.fewLeft) {
                Only {{ product.fewLeft }} left
              } @else {
                In stock
              }
            </p>

            @if (product.shortDescription) {
              <p class="mt-5 text-[15px] leading-7 text-[#6e5750]">{{ product.shortDescription }}</p>
            }

            <button
              type="button"
              disabled
              class="mt-6 w-full cursor-not-allowed rounded-[3px] bg-cocoa/60 px-6 py-3.5 text-[11px] uppercase tracking-[0.1em] text-[#fff8ef] sm:w-auto"
            >
              Ordering opens soon
            </button>

            <ul class="mt-6 grid gap-1.5 border-t border-line pt-5 text-sm text-[#6e5750]">
              <li>Delivered within Colombo · Pay with cash on delivery</li>
              @if (product.giftWrappable) {
                <li>Gift wrapping available</li>
              }
              @if (product.perishable) {
                <li>Keep in a cool place</li>
              }
              @if (product.weightGrams) {
                <li>Weight: {{ product.weightGrams }} g</li>
              }
            </ul>

            @if (product.occasions.length > 0) {
              <p class="mt-5 text-sm text-[#6e5750]">
                Perfect for:
                @for (occasion of product.occasions; track occasion.slug; let last = $last) {
                  <a [routerLink]="['/occasion', occasion.slug]" class="text-cocoa hover:text-rose">{{ occasion.name }}</a
                  >@if (!last) {<span>, </span>}
                }
              </p>
            }

            @if (product.description) {
              <div class="mt-6 border-t border-line pt-5">
                <h2 class="font-serif text-xl font-semibold text-cocoa">About this gift</h2>
                <p class="mt-2 whitespace-pre-line text-sm leading-7 text-[#6e5750]">{{ product.description }}</p>
              </div>
            }
          </section>
        </div>
      }
      @case ('not-found') {
        <div class="py-20 text-center">
          <h1 class="font-serif text-4xl text-cocoa">We couldn't find that gift</h1>
          <p class="mt-3 text-sm text-muted">It may have sold out for good or been taken down for now.</p>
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
export class ProductPage {
  private readonly api = inject(ShopCatalogueApi);
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);
  /** Only present while rendering on the server: lets a missing product answer with HTTP 404. */
  private readonly response = inject(RESPONSE_INIT, { optional: true });

  protected readonly iconSymbol = catalogIconSymbol;
  protected readonly rupees = formatRupees;
  protected readonly selectedPosition = signal(0);

  protected readonly lookup = toSignal(
    inject(ActivatedRoute).paramMap.pipe(
      tap(() => this.selectedPosition.set(0)),
      switchMap((params) =>
        this.api.product(params.get('slug') ?? '').pipe(
          map((product): ProductLookup => ({ state: 'found', product })),
          catchError((error: unknown) =>
            of<ProductLookup>(
              error instanceof HttpErrorResponse && error.status === 404 ? { state: 'not-found' } : { state: 'unavailable' },
            ),
          ),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as ProductLookup },
  );

  protected readonly found = computed(() => {
    const lookup = this.lookup();
    return lookup.state === 'found' ? lookup.product : null;
  });

  protected readonly selectedImage = computed(() => this.found()?.imageUrls[this.selectedPosition()] ?? null);

  constructor() {
    effect(() => {
      const lookup = this.lookup();
      if (lookup.state === 'found') {
        this.title.setTitle(`${lookup.product.name} | Aachi's`);
        if (lookup.product.shortDescription) {
          this.meta.updateTag({ name: 'description', content: lookup.product.shortDescription });
        }
      } else if (lookup.state === 'not-found') {
        this.title.setTitle("Gift not found | Aachi's");
        if (this.response) {
          this.response.status = 404;
        }
      }
    });
  }
}
