import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DeliveryWindow } from './shop-ordering';

export interface AdminDeliveryZone {
  id: string;
  name: string;
  fee: number;
  leadTimeDays: number;
  active: boolean;
}

export interface DeliveryZoneDetails {
  name: string;
  fee: number | null;
  leadTimeDays: number | null;
  active: boolean;
}

export interface BlackoutDate {
  /** yyyy-mm-dd */
  date: string;
  reason: string | null;
}

/** Orders booked per time window on one day. */
export interface DayBookings {
  date: string;
  booked: Record<DeliveryWindow, number>;
}

/** The shop's rules on the Settings page. */
export interface ShopRules {
  giftWrapFee: number;
  /** 0 = delivery is never free. */
  freeDeliveryThreshold: number;
  giftMessageMaxLength: number;
  /** Orders at or after this hour (Colombo time) count as next day's orders. */
  orderCutoffHour: number;
  /** Most orders per date and time window; 0 = no limit. */
  ordersPerDeliveryWindow: number;
  cashOnDeliveryEnabled: boolean;
}

export type ShopRulesDetails = Omit<ShopRules, 'giftMessageMaxLength'>;

const DELIVERY = '/api/v1/admin/delivery';

/** Delivery areas, days without delivery, bookings and shop settings. */
@Injectable({ providedIn: 'root' })
export class DeliveryAdminApi {
  private readonly http = inject(HttpClient);

  zones(): Observable<AdminDeliveryZone[]> {
    return this.http.get<AdminDeliveryZone[]>(`${DELIVERY}/zones`);
  }

  createZone(details: DeliveryZoneDetails): Observable<AdminDeliveryZone> {
    return this.http.post<AdminDeliveryZone>(`${DELIVERY}/zones`, details);
  }

  updateZone(id: string, details: DeliveryZoneDetails): Observable<AdminDeliveryZone> {
    return this.http.put<AdminDeliveryZone>(`${DELIVERY}/zones/${id}`, details);
  }

  deleteZone(id: string): Observable<void> {
    return this.http.delete<void>(`${DELIVERY}/zones/${id}`);
  }

  blackoutDates(): Observable<BlackoutDate[]> {
    return this.http.get<BlackoutDate[]>(`${DELIVERY}/blackout-dates`);
  }

  addBlackoutDate(date: string, reason: string): Observable<BlackoutDate> {
    return this.http.post<BlackoutDate>(`${DELIVERY}/blackout-dates`, { date, reason });
  }

  removeBlackoutDate(date: string): Observable<void> {
    return this.http.delete<void>(`${DELIVERY}/blackout-dates/${date}`);
  }

  bookings(): Observable<DayBookings[]> {
    return this.http.get<DayBookings[]>(`${DELIVERY}/bookings`);
  }

  settings(): Observable<ShopRules> {
    return this.http.get<ShopRules>('/api/v1/admin/settings');
  }

  updateSettings(details: ShopRulesDetails): Observable<ShopRules> {
    return this.http.put<ShopRules>('/api/v1/admin/settings', details);
  }
}
