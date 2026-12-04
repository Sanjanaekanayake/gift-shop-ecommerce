import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type BannerPlacement = 'HERO' | 'PROMO';

export interface AdminBanner {
  id: string;
  placement: BannerPlacement;
  eyebrow: string | null;
  title: string;
  highlight: string | null;
  subtitle: string | null;
  buttonLabel: string | null;
  link: string | null;
  imageUrl: string | null;
  startsAt: string | null;
  endsAt: string | null;
  active: boolean;
  /** Active and within its dates right now. */
  showingNow: boolean;
}

export interface BannerDetails {
  placement: BannerPlacement;
  eyebrow: string;
  title: string;
  highlight: string;
  subtitle: string;
  buttonLabel: string;
  link: string;
  /** ISO instants, or null for no limit. */
  startsAt: string | null;
  endsAt: string | null;
  active: boolean;
}

const BANNERS = '/api/v1/admin/banners';

/** Home page banners for the admin app. */
@Injectable({ providedIn: 'root' })
export class BannerAdminApi {
  private readonly http = inject(HttpClient);

  list(): Observable<AdminBanner[]> {
    return this.http.get<AdminBanner[]>(BANNERS);
  }

  get(id: string): Observable<AdminBanner> {
    return this.http.get<AdminBanner>(`${BANNERS}/${id}`);
  }

  create(details: BannerDetails): Observable<AdminBanner> {
    return this.http.post<AdminBanner>(BANNERS, details);
  }

  update(id: string, details: BannerDetails): Observable<AdminBanner> {
    return this.http.put<AdminBanner>(`${BANNERS}/${id}`, details);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${BANNERS}/${id}`);
  }

  replaceImage(id: string, image: File): Observable<AdminBanner> {
    const form = new FormData();
    form.append('image', image, image.name);
    return this.http.post<AdminBanner>(`${BANNERS}/${id}/image`, form);
  }

  removeImage(id: string): Observable<AdminBanner> {
    return this.http.delete<AdminBanner>(`${BANNERS}/${id}/image`);
  }

  arrange(orderedIds: string[]): Observable<void> {
    return this.http.put<void>(`${BANNERS}/display-order`, { ids: orderedIds });
  }
}
