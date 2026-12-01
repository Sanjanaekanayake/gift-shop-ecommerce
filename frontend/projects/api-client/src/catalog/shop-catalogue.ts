import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { CatalogIcon } from '@giftshop/ui';
import { Observable } from 'rxjs';

/** A visible category, as GET /api/v1/categories returns it. */
export interface ShopCategory {
  slug: string;
  name: string;
  tagline: string | null;
  description: string | null;
  imageUrl: string | null;
  icon: CatalogIcon | null;
  showOnHomepage: boolean;
  showInMenu: boolean;
}

/** A visible occasion, as GET /api/v1/occasions returns it. */
export interface ShopOccasion {
  slug: string;
  name: string;
  icon: CatalogIcon | null;
}

/** Public catalogue endpoints used by the shop. */
@Injectable({ providedIn: 'root' })
export class ShopCatalogueApi {
  private readonly http = inject(HttpClient);

  categories(): Observable<ShopCategory[]> {
    return this.http.get<ShopCategory[]>('/api/v1/categories');
  }

  category(slug: string): Observable<ShopCategory> {
    return this.http.get<ShopCategory>(`/api/v1/categories/${encodeURIComponent(slug)}`);
  }

  occasions(): Observable<ShopOccasion[]> {
    return this.http.get<ShopOccasion[]>('/api/v1/occasions');
  }
}
