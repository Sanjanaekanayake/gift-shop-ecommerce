import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** One gift in the bag, with today's price. problem is set when it cannot be ordered as it is. */
export interface BagItem {
  id: string;
  slug: string;
  name: string;
  imageUrl: string | null;
  price: number;
  compareAtPrice: number | null;
  quantity: number;
  lineTotal: number;
  /** Most that can be chosen now (stock, at most 20). */
  maxQuantity: number;
  giftWrappable: boolean;
  problem: string | null;
}

export interface Bag {
  items: BagItem[];
  itemCount: number;
  /** Sum of the lines without problems. */
  subtotal: number;
  readyForCheckout: boolean;
}

/** The shopper's bag. The bag cookie is HttpOnly and handled by the browser. */
@Injectable({ providedIn: 'root' })
export class BagApi {
  private readonly http = inject(HttpClient);

  get(): Observable<Bag> {
    return this.http.get<Bag>('/api/v1/bag');
  }

  add(productSlug: string, quantity: number): Observable<Bag> {
    return this.http.post<Bag>('/api/v1/bag/items', { productSlug, quantity });
  }

  changeQuantity(itemId: string, quantity: number): Observable<Bag> {
    return this.http.put<Bag>(`/api/v1/bag/items/${itemId}`, { quantity });
  }

  remove(itemId: string): Observable<Bag> {
    return this.http.delete<Bag>(`/api/v1/bag/items/${itemId}`);
  }
}

export type DeliveryWindow = 'MORNING' | 'AFTERNOON' | 'EVENING' | 'ANYTIME';

export interface DeliveryZone {
  id: string;
  name: string;
  fee: number;
  leadTimeDays: number;
}

export interface DeliveryDay {
  /** yyyy-mm-dd (Colombo date) */
  date: string;
  windows: { window: DeliveryWindow; label: string; available: boolean }[];
}

/** What the bag page shows before checkout. */
export interface ShopSettings {
  giftWrapFee: number;
  /** 0 = delivery is never free. */
  freeDeliveryThreshold: number;
  giftMessageMaxLength: number;
  orderingOpen: boolean;
}

export interface QuoteLine {
  slug: string;
  name: string;
  imageUrl: string | null;
  price: number;
  quantity: number;
  lineTotal: number;
  giftWrappable: boolean;
  problem: string | null;
}

/** Prices worked out by the server. deliveryFee is null until an area is chosen. */
export interface CheckoutQuote {
  lines: QuoteLine[];
  subtotal: number;
  giftWrapFee: number;
  deliveryFee: number | null;
  grandTotal: number;
  freeDelivery: boolean;
  freeDeliveryThreshold: number;
  canGiftWrap: boolean;
  readyToOrder: boolean;
}

export interface CheckoutDetails {
  buyerName: string;
  buyerEmail: string;
  buyerPhone: string;
  recipientName: string;
  recipientPhone: string;
  addressLine1: string;
  addressLine2: string;
  city: string;
  landmark: string;
  zoneId: string;
  deliveryDate: string;
  deliveryWindow: DeliveryWindow;
  deliveryNotes: string;
  giftWrap: boolean;
  giftMessage: string;
  hidePrices: boolean;
  /** The total the customer saw; the order is refused if the server's total differs. */
  expectedTotal: number;
}

export interface PlacedOrder {
  orderNumber: string;
  /** The secret part of the order's private link. */
  trackingToken: string;
}

export interface CustomerOrderLine {
  productName: string;
  imageUrl: string | null;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

/** An order as its customer sees it. */
export interface CustomerOrder {
  orderNumber: string;
  placedAt: string;
  statusLabel: string;
  cancelled: boolean;
  recipientName: string;
  addressLine1: string;
  addressLine2: string | null;
  city: string;
  zoneName: string;
  deliveryDate: string;
  deliveryWindowLabel: string | null;
  giftWrap: boolean;
  giftMessage: string | null;
  lines: CustomerOrderLine[];
  subtotal: number;
  giftWrapFee: number;
  deliveryFee: number;
  grandTotal: number;
  paymentMethod: string;
  paid: boolean;
  timeline: { label: string; at: string }[];
}

/** Delivery choices, checkout and looking up an order. */
@Injectable({ providedIn: 'root' })
export class CheckoutApi {
  private readonly http = inject(HttpClient);

  shopSettings(): Observable<ShopSettings> {
    return this.http.get<ShopSettings>('/api/v1/shop-settings');
  }

  zones(): Observable<DeliveryZone[]> {
    return this.http.get<DeliveryZone[]>('/api/v1/delivery/zones');
  }

  deliveryDays(zoneId: string): Observable<DeliveryDay[]> {
    return this.http.get<DeliveryDay[]>('/api/v1/delivery/dates', { params: { zoneId } });
  }

  quote(zoneId: string | null, giftWrap: boolean): Observable<CheckoutQuote> {
    return this.http.post<CheckoutQuote>('/api/v1/checkout/quote', { zoneId, giftWrap });
  }

  /**
   * Places the order. Use one idempotency key per checkout visit: sending the same key again returns
   * the same order instead of creating a second one.
   */
  placeOrder(details: CheckoutDetails, idempotencyKey: string): Observable<PlacedOrder> {
    return this.http.post<PlacedOrder>('/api/v1/orders', details, {
      headers: new HttpHeaders({ 'Idempotency-Key': idempotencyKey }),
    });
  }

  orderByLink(orderNumber: string, token: string): Observable<CustomerOrder> {
    return this.http.get<CustomerOrder>(`/api/v1/orders/${encodeURIComponent(orderNumber)}`, { params: { t: token } });
  }

  /** contact: the phone number or email used for the order. */
  track(orderNumber: string, contact: string): Observable<CustomerOrder> {
    return this.http.post<CustomerOrder>('/api/v1/orders/track', { orderNumber, contact });
  }
}
