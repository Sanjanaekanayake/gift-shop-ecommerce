import { HttpClient, HttpParams } from '@angular/common/http';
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

/** One product in a grid. The icon (from its main category) stands in when there is no picture. */
export interface ShopProductCard {
  slug: string;
  name: string;
  shortDescription: string | null;
  tagLabel: string | null;
  price: number;
  /** The "was" price when the product is on offer. */
  compareAtPrice: number | null;
  imageUrl: string | null;
  icon: CatalogIcon | null;
  categoryName: string | null;
  inStock: boolean;
}

/** One page of products; pages are numbered from 0. */
export interface ShopProductList {
  items: ShopProductCard[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface ShopLink {
  slug: string;
  name: string;
}

/** Everything the product page shows. */
export interface ShopProduct {
  slug: string;
  name: string;
  shortDescription: string | null;
  description: string | null;
  brand: string | null;
  tagLabel: string | null;
  price: number;
  compareAtPrice: number | null;
  imageUrls: string[];
  icon: CatalogIcon | null;
  categories: ShopLink[];
  occasions: ShopLink[];
  inStock: boolean;
  /** Set when stock is running low ("Only 2 left"). */
  fewLeft: number | null;
  giftWrappable: boolean;
  perishable: boolean;
  weightGrams: number | null;
}

/** How a list is ordered. "featured" (the default) shows featured gifts first. */
export type ShopProductSort = 'featured' | 'newest' | 'price-low' | 'price-high';

/** Which products to list. Leave everything out for all products in the shop. */
export interface ShopProductQuery {
  category?: string;
  occasion?: string;
  featured?: boolean;
  /** Search words; each matches the start of a word in the name, brand or short description. */
  q?: string;
  minPrice?: number;
  maxPrice?: number;
  sort?: ShopProductSort;
  page?: number;
  size?: number;
}

/** A home page banner: HERO at the top, PROMO panels further down. */
export interface ShopBanner {
  placement: 'HERO' | 'PROMO';
  eyebrow: string | null;
  title: string;
  /** Shown after the title in rose italics, e.g. "smile." */
  highlight: string | null;
  subtitle: string | null;
  buttonLabel: string | null;
  /** A shop path ("/category/chocolates") or a full https:// address. */
  link: string | null;
  imageUrl: string | null;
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

  occasion(slug: string): Observable<ShopOccasion> {
    return this.http.get<ShopOccasion>(`/api/v1/occasions/${encodeURIComponent(slug)}`);
  }

  products(query: ShopProductQuery = {}): Observable<ShopProductList> {
    let params = new HttpParams();
    for (const [name, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(name, String(value));
      }
    }
    return this.http.get<ShopProductList>('/api/v1/products', { params });
  }

  product(slug: string): Observable<ShopProduct> {
    return this.http.get<ShopProduct>(`/api/v1/products/${encodeURIComponent(slug)}`);
  }

  /** Up to 4 other gifts from the product's main category. */
  related(slug: string): Observable<ShopProductCard[]> {
    return this.http.get<ShopProductCard[]>(`/api/v1/products/${encodeURIComponent(slug)}/related`);
  }

  /** Banners showing now, in display order. */
  banners(): Observable<ShopBanner[]> {
    return this.http.get<ShopBanner[]>('/api/v1/banners');
  }
}
