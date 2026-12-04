import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DeliveryWindow } from './shop-ordering';

export type OrderStatus = 'PENDING_PAYMENT' | 'PLACED' | 'CONFIRMED' | 'PACKED' | 'COMPLETED' | 'CANCELLED';
export type DeliveryStatus = 'NOT_ARRANGED' | 'ARRANGED' | 'OUT_FOR_DELIVERY' | 'DELIVERED' | 'FAILED' | 'RETURNED';
export type PaymentStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'PAID'
  | 'COLLECTED'
  | 'SETTLED'
  | 'DISPUTED'
  | 'WRITTEN_OFF'
  | 'FAILED'
  | 'CANCELLED'
  | 'REFUNDED';

/** What the admin can do with an order right now (worked out by the server). */
export type OrderAction =
  | 'CONFIRM'
  | 'PACK'
  | 'ARRANGE_COURIER'
  | 'DISPATCH'
  | 'MARK_DELIVERED'
  | 'MARK_FAILED'
  | 'MARK_RETURNED'
  | 'CASH_COLLECTED'
  | 'CASH_SETTLED'
  | 'WRITE_OFF'
  | 'CANCEL';

export interface AdminOrderSummary {
  id: string;
  orderNumber: string;
  placedAt: string;
  buyerName: string;
  recipientName: string;
  zoneName: string;
  deliveryDate: string;
  deliveryWindow: DeliveryWindow | null;
  grandTotal: number;
  status: OrderStatus;
  deliveryStatus: DeliveryStatus;
  paymentStatus: PaymentStatus;
  itemCount: number;
}

export interface AdminOrderPage {
  items: AdminOrderSummary[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AdminOrderLine {
  productName: string;
  sku: string;
  imageUrl: string | null;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface AdminOrderHistoryEntry {
  lifecycle: 'ORDER' | 'PAYMENT' | 'DELIVERY';
  fromStatus: string | null;
  toStatus: string;
  note: string | null;
  visibleToCustomer: boolean;
  changedBy: string | null;
  changedAt: string;
}

export interface AdminOrder {
  id: string;
  orderNumber: string;
  placedAt: string;
  status: OrderStatus;
  cancelReason: string | null;
  buyerName: string;
  buyerEmail: string;
  buyerPhone: string;
  recipientName: string;
  recipientPhone: string;
  addressLine1: string;
  addressLine2: string | null;
  city: string;
  landmark: string | null;
  zoneName: string;
  deliveryDate: string;
  deliveryWindow: DeliveryWindow | null;
  deliveryWindowLabel: string | null;
  deliveryNotes: string | null;
  giftWrap: boolean;
  giftMessage: string | null;
  /** No prices on the packing slip. */
  hidePrices: boolean;
  lines: AdminOrderLine[];
  subtotal: number;
  giftWrapFee: number;
  deliveryFee: number;
  grandTotal: number;
  payment: {
    method: string;
    amount: number;
    status: PaymentStatus;
    collectedAmount: number | null;
    collectedBy: string | null;
    paidAt: string | null;
  };
  delivery: {
    status: DeliveryStatus;
    courierName: string | null;
    trackingReference: string | null;
    riderPhone: string | null;
    costToStore: number | null;
    attempts: number;
    dispatchedAt: string | null;
    deliveredAt: string | null;
    notes: string | null;
  };
  history: AdminOrderHistoryEntry[];
  actions: OrderAction[];
}

/** Dashboard counts. */
export interface OrderOverview {
  newOrders: number;
  toPack: number;
  waitingForRider: number;
  outForDelivery: number;
  toDeliverToday: number;
  cashToFollowUp: number;
  productsRunningLow: number;
}

export interface OrderListQuery {
  /** OPEN (default), ALL, or one order status. */
  status?: string;
  deliveryDate?: string;
  q?: string;
  page?: number;
}

export interface CourierDetails {
  courierName: string;
  trackingReference: string;
  riderPhone: string;
  costToStore: number | null;
  notes: string;
}

export interface DeliveredDetails {
  cashCollected: boolean;
  amountCollected: number | null;
  collectedBy: string;
  note: string;
}

export interface PaymentChange {
  status: Extract<PaymentStatus, 'COLLECTED' | 'SETTLED' | 'WRITTEN_OFF'>;
  amountCollected?: number | null;
  collectedBy?: string;
  note?: string;
}

const ORDERS = '/api/v1/admin/orders';

/** Admin order endpoints. Every action answers with the whole, updated order. */
@Injectable({ providedIn: 'root' })
export class OrderAdminApi {
  private readonly http = inject(HttpClient);

  list(query: OrderListQuery = {}): Observable<AdminOrderPage> {
    let params = new HttpParams();
    for (const [name, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(name, String(value));
      }
    }
    return this.http.get<AdminOrderPage>(ORDERS, { params });
  }

  overview(): Observable<OrderOverview> {
    return this.http.get<OrderOverview>(`${ORDERS}/overview`);
  }

  get(id: string): Observable<AdminOrder> {
    return this.http.get<AdminOrder>(`${ORDERS}/${id}`);
  }

  confirm(id: string): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/confirm`, {});
  }

  pack(id: string): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/pack`, {});
  }

  saveCourier(id: string, details: CourierDetails): Observable<AdminOrder> {
    return this.http.put<AdminOrder>(`${ORDERS}/${id}/courier`, details);
  }

  dispatch(id: string): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/dispatch`, {});
  }

  markDelivered(id: string, details: DeliveredDetails): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/delivered`, details);
  }

  markDeliveryFailed(id: string, note: string): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/delivery-failed`, { note });
  }

  markReturned(id: string, note: string): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/returned`, { note });
  }

  changePayment(id: string, change: PaymentChange): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/payment`, change);
  }

  cancel(id: string, reason: string): Observable<AdminOrder> {
    return this.http.post<AdminOrder>(`${ORDERS}/${id}/cancel`, { reason });
  }
}
