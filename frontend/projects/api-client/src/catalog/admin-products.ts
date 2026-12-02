import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** DRAFT: being prepared. ACTIVE: in the shop. INACTIVE: hidden for a while. ARCHIVED: no longer sold. */
export type ProductStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';

/** One row of the admin product list. */
export interface AdminProductSummary {
  id: string;
  name: string;
  slug: string;
  status: ProductStatus;
  featured: boolean;
  price: number;
  compareAtPrice: number | null;
  sku: string;
  stockOnHand: number;
  lowStockAlert: number;
  imageUrl: string | null;
  categoryNames: string[];
  updatedAt: string;
}

export interface AdminProductImage {
  id: string;
  url: string;
}

/** A product as the admin form shows it. The first image is the main picture. */
export interface AdminProduct {
  id: string;
  name: string;
  slug: string;
  shortDescription: string | null;
  description: string | null;
  brand: string | null;
  tagLabel: string | null;
  status: ProductStatus;
  featured: boolean;
  giftWrappable: boolean;
  perishable: boolean;
  price: number;
  compareAtPrice: number | null;
  sku: string;
  weightGrams: number | null;
  lowStockAlert: number;
  stockOnHand: number;
  categoryIds: string[];
  occasionIds: string[];
  images: AdminProductImage[];
  updatedAt: string;
}

/**
 * What the admin enters for a product. Empty slug and SKU are made by the server.
 * openingStock is used only when creating; later changes are stock movements.
 */
export interface ProductDetails {
  name: string;
  slug: string;
  shortDescription: string;
  description: string;
  brand: string;
  tagLabel: string;
  status: ProductStatus;
  featured: boolean;
  giftWrappable: boolean;
  perishable: boolean;
  price: number | null;
  compareAtPrice: number | null;
  sku: string;
  weightGrams: number | null;
  lowStockAlert: number;
  openingStock: number | null;
  categoryIds: string[];
  occasionIds: string[];
}

/** RESTOCK, DAMAGED and EXPIRED: how many items; ADJUSTMENT: the counted total. SALE and CANCEL_RETURN come from orders. */
export type StockMovementType = 'RESTOCK' | 'SALE' | 'CANCEL_RETURN' | 'ADJUSTMENT' | 'DAMAGED' | 'EXPIRED';

export interface StockMovementDetails {
  type: StockMovementType;
  quantity: number;
  reason: string;
}

/** One line of a product's stock history. quantity is the change: positive adds, negative removes. */
export interface StockMovement {
  id: string;
  type: StockMovementType;
  quantity: number;
  stockAfter: number;
  reason: string | null;
  recordedBy: string | null;
  createdAt: string;
}

const PRODUCTS = '/api/v1/admin/products';

/** Admin product endpoints. Needs a signed-in admin session. */
@Injectable({ providedIn: 'root' })
export class ProductAdminApi {
  private readonly http = inject(HttpClient);

  list(): Observable<AdminProductSummary[]> {
    return this.http.get<AdminProductSummary[]>(PRODUCTS);
  }

  get(id: string): Observable<AdminProduct> {
    return this.http.get<AdminProduct>(`${PRODUCTS}/${id}`);
  }

  create(details: ProductDetails): Observable<AdminProduct> {
    return this.http.post<AdminProduct>(PRODUCTS, details);
  }

  update(id: string, details: ProductDetails): Observable<AdminProduct> {
    return this.http.put<AdminProduct>(`${PRODUCTS}/${id}`, details);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${PRODUCTS}/${id}`);
  }

  addImage(id: string, image: File): Observable<AdminProduct> {
    const form = new FormData();
    form.append('image', image, image.name);
    return this.http.post<AdminProduct>(`${PRODUCTS}/${id}/images`, form);
  }

  removeImage(id: string, imageId: string): Observable<AdminProduct> {
    return this.http.delete<AdminProduct>(`${PRODUCTS}/${id}/images/${imageId}`);
  }

  /** Must list every image id of the product once; the first becomes the main picture. */
  arrangeImages(id: string, orderedImageIds: string[]): Observable<AdminProduct> {
    return this.http.put<AdminProduct>(`${PRODUCTS}/${id}/images/display-order`, { ids: orderedImageIds });
  }

  stockHistory(id: string): Observable<StockMovement[]> {
    return this.http.get<StockMovement[]>(`${PRODUCTS}/${id}/stock-movements`);
  }

  recordStockMovement(id: string, movement: StockMovementDetails): Observable<StockMovement> {
    return this.http.post<StockMovement>(`${PRODUCTS}/${id}/stock-movements`, movement);
  }
}
