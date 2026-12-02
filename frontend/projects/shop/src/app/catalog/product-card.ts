import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProductCard } from '@giftshop/api-client';
import { catalogIconSymbol, formatRupees } from '@giftshop/ui';

/** One product in a grid: picture (or its category's icon), label, name and price. Links to the product page. */
@Component({
  selector: 'shop-product-card',
  imports: [RouterLink],
  template: `
    @let item = product();
    <a [routerLink]="['/product', item.slug]" class="group block text-cocoa no-underline">
      <div
        class="relative grid aspect-square place-items-center overflow-hidden rounded bg-linear-to-br from-[#f6eee8] to-[#eee0d7]"
      >
        @if (item.imageUrl) {
          <img
            [src]="item.imageUrl"
            [alt]="item.name"
            width="400"
            height="400"
            loading="lazy"
            class="size-full object-cover transition duration-300 group-hover:scale-[1.03]"
          />
        } @else {
          <span
            class="text-[64px] drop-shadow-[0_14px_10px_#38221f22] transition duration-300 group-hover:-rotate-3 group-hover:scale-110 md:text-[84px]"
            aria-hidden="true"
            >{{ iconSymbol(item.icon) }}</span
          >
        }
        @if (!item.inStock) {
          <span class="absolute left-2.5 top-2.5 rounded-sm bg-cocoa px-2 py-1 text-[9px] uppercase tracking-[0.12em] text-[#fff8ef]">
            Sold out
          </span>
        } @else if (item.tagLabel) {
          <span class="absolute left-2.5 top-2.5 rounded-sm bg-paper px-2 py-1 text-[9px] uppercase tracking-[0.12em] text-[#8f5c51]">
            {{ item.tagLabel }}
          </span>
        }
      </div>
      <div class="px-0.5 py-3">
        @if (item.categoryName) {
          <div class="text-[9px] uppercase tracking-[0.13em] text-[#a1786c]">{{ item.categoryName }}</div>
        }
        <h3 class="my-1.5 font-serif text-sm font-medium group-hover:text-rose md:text-base">{{ item.name }}</h3>
        <div class="text-[13px] font-semibold">
          {{ rupees(item.price) }}
          @if (item.compareAtPrice) {
            <span class="ml-1.5 text-[11px] font-normal text-[#a99b93] line-through">
              <span class="sr-only">was </span>{{ rupees(item.compareAtPrice) }}
            </span>
          }
        </div>
      </div>
    </a>
  `,
})
export class ProductCard {
  readonly product = input.required<ShopProductCard>();

  protected readonly iconSymbol = catalogIconSymbol;
  protected readonly rupees = formatRupees;
}
