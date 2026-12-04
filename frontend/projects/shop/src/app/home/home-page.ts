import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ShopBanner, ShopCatalogueApi, ShopOccasion, ShopProductCard } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { catchError, map, of } from 'rxjs';
import { ProductCard } from '../catalog/product-card';
import { ShopCategories } from '../catalog/shop-categories';

/** How many featured products the home page shows. */
const FEATURED_ON_HOME_PAGE = 8;

/** Home page: welcome banner, category tiles, featured products and occasions, all from the catalogue API. */
@Component({
  selector: 'shop-home-page',
  imports: [RouterLink, ProductCard],
  templateUrl: './home-page.html',
  styleUrl: './home-page.css',
})
export class HomePage {
  private readonly api = inject(ShopCatalogueApi);
  private readonly categories = inject(ShopCategories).all;

  protected readonly homepageCategories = computed(
    () => this.categories()?.filter((category) => category.showOnHomepage) ?? [],
  );
  protected readonly categoriesUnavailable = computed(() => this.categories() === null);
  /** Products marked "featured" in the admin. The section is left out when there are none or they cannot be loaded. */
  protected readonly featuredProducts = toSignal(
    this.api.products({ featured: true, size: FEATURED_ON_HOME_PAGE }).pipe(
      map((list) => list.items),
      catchError(() => of([] as ShopProductCard[])),
    ),
    { initialValue: [] as ShopProductCard[] },
  );
  protected readonly occasions = toSignal(
    this.api.occasions().pipe(catchError(() => of([] as ShopOccasion[]))),
    { initialValue: [] as ShopOccasion[] },
  );
  protected readonly iconSymbol = catalogIconSymbol;

  private readonly banners = toSignal(this.api.banners().pipe(catchError(() => of([] as ShopBanner[]))), {
    initialValue: [] as ShopBanner[],
  });
  /** The admin's first hero banner, or the shop's own welcome when there is none. */
  protected readonly hero = computed(() => this.banners().find((banner) => banner.placement === 'HERO') ?? WELCOME);
  protected readonly promos = computed(() => this.banners().filter((banner) => banner.placement === 'PROMO').slice(0, 4));

  protected isExternal(link: string | null): boolean {
    return !!link && link.startsWith('https://');
  }
}

/** Shown when no hero banner is set up in the admin. */
const WELCOME: ShopBanner = {
  placement: 'HERO',
  eyebrow: 'Thoughtful gifts · Beautiful chocolates',
  title: 'Make someone',
  highlight: 'smile.',
  subtitle:
    'From little chocolate treats to beautifully wrapped surprises, find something lovely for every person and every occasion.',
  buttonLabel: 'Explore the collection',
  link: '/shop',
  imageUrl: null,
};
