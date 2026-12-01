import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { CatalogIcon } from '@giftshop/ui';
import { Observable } from 'rxjs';

/** A category in the admin app, including hidden ones. */
export interface AdminCategory {
  id: string;
  name: string;
  slug: string;
  tagline: string | null;
  description: string | null;
  imageUrl: string | null;
  icon: CatalogIcon | null;
  displayOrder: number;
  showOnHomepage: boolean;
  showInMenu: boolean;
  active: boolean;
  updatedAt: string;
}

/** What the admin enters for a category. An empty slug is made from the name by the server. */
export interface CategoryDetails {
  name: string;
  slug: string;
  tagline: string;
  description: string;
  icon: CatalogIcon | null;
  showOnHomepage: boolean;
  showInMenu: boolean;
  active: boolean;
}

/** An occasion in the admin app, including hidden ones. */
export interface AdminOccasion {
  id: string;
  name: string;
  slug: string;
  icon: CatalogIcon | null;
  displayOrder: number;
  active: boolean;
  updatedAt: string;
}

export interface OccasionDetails {
  name: string;
  slug: string;
  icon: CatalogIcon | null;
  active: boolean;
}

const CATEGORIES = '/api/v1/admin/categories';
const OCCASIONS = '/api/v1/admin/occasions';

/** Admin category endpoints. Needs a signed-in admin session. */
@Injectable({ providedIn: 'root' })
export class CategoryAdminApi {
  private readonly http = inject(HttpClient);

  list(): Observable<AdminCategory[]> {
    return this.http.get<AdminCategory[]>(CATEGORIES);
  }

  get(id: string): Observable<AdminCategory> {
    return this.http.get<AdminCategory>(`${CATEGORIES}/${id}`);
  }

  create(details: CategoryDetails): Observable<AdminCategory> {
    return this.http.post<AdminCategory>(CATEGORIES, details);
  }

  update(id: string, details: CategoryDetails): Observable<AdminCategory> {
    return this.http.put<AdminCategory>(`${CATEGORIES}/${id}`, details);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${CATEGORIES}/${id}`);
  }

  /** Saves the order shown in the shop; must list every category id once. */
  arrange(orderedIds: string[]): Observable<void> {
    return this.http.put<void>(`${CATEGORIES}/display-order`, { ids: orderedIds });
  }

  uploadImage(id: string, image: File): Observable<AdminCategory> {
    const form = new FormData();
    form.append('image', image, image.name);
    return this.http.post<AdminCategory>(`${CATEGORIES}/${id}/image`, form);
  }

  removeImage(id: string): Observable<AdminCategory> {
    return this.http.delete<AdminCategory>(`${CATEGORIES}/${id}/image`);
  }
}

/** Admin occasion endpoints. Needs a signed-in admin session. */
@Injectable({ providedIn: 'root' })
export class OccasionAdminApi {
  private readonly http = inject(HttpClient);

  list(): Observable<AdminOccasion[]> {
    return this.http.get<AdminOccasion[]>(OCCASIONS);
  }

  get(id: string): Observable<AdminOccasion> {
    return this.http.get<AdminOccasion>(`${OCCASIONS}/${id}`);
  }

  create(details: OccasionDetails): Observable<AdminOccasion> {
    return this.http.post<AdminOccasion>(OCCASIONS, details);
  }

  update(id: string, details: OccasionDetails): Observable<AdminOccasion> {
    return this.http.put<AdminOccasion>(`${OCCASIONS}/${id}`, details);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${OCCASIONS}/${id}`);
  }

  arrange(orderedIds: string[]): Observable<void> {
    return this.http.put<void>(`${OCCASIONS}/display-order`, { ids: orderedIds });
  }
}
