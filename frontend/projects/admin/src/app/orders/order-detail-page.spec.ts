import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { AdminOrder } from '@giftshop/api-client';
import { of } from 'rxjs';
import { OrderDetailPage } from './order-detail-page';

function order(overrides: Partial<AdminOrder> = {}): AdminOrder {
  return {
    id: 'o1',
    orderNumber: 'AC-10001',
    placedAt: '2026-12-04T05:55:00Z',
    status: 'PLACED',
    cancelReason: null,
    buyerName: 'Amara Perera',
    buyerEmail: 'amara@example.com',
    buyerPhone: '0771234567',
    recipientName: 'Nila',
    recipientPhone: '0712345678',
    addressLine1: '12 Flower Road',
    addressLine2: null,
    city: 'Colombo',
    landmark: null,
    zoneName: 'Colombo 7',
    deliveryDate: '2026-12-05',
    deliveryWindow: 'AFTERNOON',
    deliveryWindowLabel: 'Afternoon (12 – 4 pm)',
    deliveryNotes: null,
    giftWrap: true,
    giftMessage: 'Happy birthday!',
    hidePrices: true,
    lines: [{ productName: 'Assorted Praline Box', sku: 'APB', imageUrl: null, unitPrice: 2450, quantity: 2, lineTotal: 4900 }],
    subtotal: 4900,
    giftWrapFee: 350,
    deliveryFee: 400,
    grandTotal: 5650,
    payment: { method: 'COD', amount: 5650, status: 'PENDING', collectedAmount: null, collectedBy: null, paidAt: null },
    delivery: {
      status: 'NOT_ARRANGED',
      courierName: null,
      trackingReference: null,
      riderPhone: null,
      costToStore: null,
      attempts: 0,
      dispatchedAt: null,
      deliveredAt: null,
      notes: null,
    },
    history: [
      { lifecycle: 'ORDER', fromStatus: null, toStatus: 'PLACED', note: null, visibleToCustomer: true, changedBy: null, changedAt: '2026-12-04T05:55:00Z' },
    ],
    actions: ['CONFIRM', 'ARRANGE_COURIER', 'CANCEL'],
    ...overrides,
  };
}

describe('OrderDetailPage', () => {
  let fixture: ComponentFixture<OrderDetailPage>;
  let element: HTMLElement;
  let http: HttpTestingController;

  async function settle() {
    await new Promise((resolve) => setTimeout(resolve));
    await fixture.whenStable();
  }

  function button(label: string): HTMLButtonElement {
    return Array.from(element.querySelectorAll('button')).find((candidate) => candidate.textContent!.trim() === label)!;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [OrderDetailPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'o1' }) } } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(OrderDetailPage);
    element = fixture.nativeElement;
    fixture.detectChanges();
    http.expectOne('/api/v1/admin/orders/o1').flush(order());
    await settle();
  });

  afterEach(() => http.verify());

  it('shows the order and only the steps that are possible now', () => {
    expect(element.querySelector('h1')!.textContent).toContain('AC-10001');
    expect(element.textContent).toContain('New');
    expect(element.textContent).toContain('Happy birthday!');
    expect(button('Confirm order')).toBeTruthy();
    expect(button('Mark packed')).toBeUndefined();
    expect(button('Send out for delivery')).toBeUndefined();
  });

  it('confirms the order and redraws it from the answer', async () => {
    button('Confirm order').click();
    await settle();
    http.expectOne({ method: 'POST', url: '/api/v1/admin/orders/o1/confirm' }).flush(
      order({ status: 'CONFIRMED', actions: ['PACK', 'ARRANGE_COURIER', 'CANCEL'] }),
    );
    await settle();

    expect(element.textContent).toContain('Confirmed');
    expect(button('Mark packed')).toBeTruthy();
  });

  it('asks for a reason before cancelling', async () => {
    const dialog = TestBed.inject(MatDialog);
    vi.spyOn(dialog, 'open').mockReturnValue({
      afterClosed: () => of({ note: 'Customer changed their mind', cashCollected: false, amountCollected: null, collectedBy: '' }),
    } as never);

    button('Cancel order').click();
    await settle();
    const cancel = http.expectOne({ method: 'POST', url: '/api/v1/admin/orders/o1/cancel' });
    expect(cancel.request.body).toEqual({ reason: 'Customer changed their mind' });
    cancel.flush(order({ status: 'CANCELLED', cancelReason: 'Customer changed their mind', actions: [] }));
    await settle();

    expect(element.textContent).toContain('Cancelled: Customer changed their mind');
  });

  it('shows the reason when a step is refused', async () => {
    button('Confirm order').click();
    await settle();
    http
      .expectOne('/api/v1/admin/orders/o1/confirm')
      .flush({ detail: 'This order was cancelled.' }, { status: 409, statusText: 'Conflict' });
    await settle();
    http.expectOne('/api/v1/admin/orders/o1').flush(order({ status: 'CANCELLED', actions: [] }));
    await settle();

    expect(element.querySelector('[role="alert"]')!.textContent).toContain('This order was cancelled.');
  });
});
