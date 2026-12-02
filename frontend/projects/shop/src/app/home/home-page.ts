import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopOccasion, ShopProductCard } from '@giftshop/api-client';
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
}
