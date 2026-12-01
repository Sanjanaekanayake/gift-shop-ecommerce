import { Injectable, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ShopCatalogueApi, ShopCategory } from '@giftshop/api-client';
import { catchError, of } from 'rxjs';

/**
 * The visible categories, fetched once per page load and shared by the header menu and the home page.
 * undefined while loading, null when the API could not be reached.
 */
@Injectable({ providedIn: 'root' })
export class ShopCategories {
  readonly all = toSignal<ShopCategory[] | null>(
    inject(ShopCatalogueApi)
      .categories()
      .pipe(catchError(() => of(null))),
  );
}
