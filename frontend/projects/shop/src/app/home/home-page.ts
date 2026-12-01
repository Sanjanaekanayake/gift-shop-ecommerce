import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ShopCatalogueApi, ShopOccasion } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { catchError, of } from 'rxjs';
import { ShopCategories } from '../catalog/shop-categories';

/** Home page: welcome banner, "Shop by category" tiles and occasions, all from the catalogue API. */
@Component({
  selector: 'shop-home-page',
  imports: [RouterLink],
  templateUrl: './home-page.html',
  styleUrl: './home-page.css',
})
export class HomePage {
  private readonly categories = inject(ShopCategories).all;

  protected readonly homepageCategories = computed(
    () => this.categories()?.filter((category) => category.showOnHomepage) ?? [],
  );
  protected readonly categoriesUnavailable = computed(() => this.categories() === null);
  protected readonly occasions = toSignal(
    inject(ShopCatalogueApi)
      .occasions()
      .pipe(catchError(() => of([] as ShopOccasion[]))),
    { initialValue: [] as ShopOccasion[] },
  );
  protected readonly iconSymbol = catalogIconSymbol;
}
