import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { CheckoutQuote } from '@giftshop/api-client';
import { CheckoutPage } from './checkout-page';

function quote(overrides: Partial<CheckoutQuote> = {}): CheckoutQuote {
  return {
    lines: [
      { slug: 'assorted-praline-box', name: 'Assorted Praline Box', imageUrl: null, price: 2450, quantity: 2, lineTotal: 4900, giftWrappable: true, problem: null },
    ],
    subtotal: 4900,
    giftWrapFee: 0,
    deliveryFee: null,
    grandTotal: 4900,
    freeDelivery: false,
    freeDeliveryThreshold: 7500,
    canGiftWrap: true,
    readyToOrder: true,
    ...overrides,
  };
}

describe('CheckoutPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CheckoutPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function type(page: HTMLElement, id: string, value: string): void {
    const field = page.querySelector(`#${id}`) as HTMLInputElement | HTMLSelectElement;
    field.value = value;
    field.dispatchEvent(new Event(field instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  async function openWithZoneAndDate() {
    const fixture = TestBed.createComponent(CheckoutPage);
    http.expectOne('/api/v1/checkout/quote').flush(quote());
    http.expectOne('/api/v1/delivery/zones').flush([{ id: 'zone-7', name: 'Colombo 7', fee: 400, leadTimeDays: 1 }]);
    http.expectOne('/api/v1/shop-settings').flush({ giftWrapFee: 350, freeDeliveryThreshold: 7500, giftMessageMaxLength: 150, orderingOpen: true });
    await settle(fixture);
    const page = fixture.nativeElement as HTMLElement;

    type(page, 'zoneId', 'zone-7');
    const requote: TestRequest = http.expectOne('/api/v1/checkout/quote');
    expect(requote.request.body).toEqual({ zoneId: 'zone-7', giftWrap: false });
    requote.flush(quote({ deliveryFee: 400, grandTotal: 5300 }));
    await settle(fixture);
    http.expectOne((request) => request.url === '/api/v1/delivery/dates').flush([
      {
        date: '2026-12-05',
        windows: [
          { window: 'MORNING', label: 'Morning (9 am – 12 noon)', available: false },
          { window: 'AFTERNOON', label: 'Afternoon (12 – 4 pm)', available: true },
        ],
      },
    ]);
    await settle(fixture);
    type(page, 'deliveryDate', '2026-12-05');
    await settle(fixture);
    return { fixture, page };
  }

  function fillPeople(page: HTMLElement): void {
    type(page, 'buyerName', 'Amara Perera');
    type(page, 'buyerEmail', 'amara@example.com');
    type(page, 'buyerPhone', '077 123 4567');
    type(page, 'recipientName', 'Nila');
    type(page, 'recipientPhone', '071 234 5678');
    type(page, 'addressLine1', '12 Flower Road');
  }

  it('places the order with the total the customer saw and one key per visit', async () => {
    const { fixture, page } = await openWithZoneAndDate();
    expect(page.textContent).toContain('Rs. 5,300.00');
    expect(radio(page, 'Morning').disabled).toBe(true);
    fillPeople(page);
    radio(page, 'Afternoon').click();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    (page.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    const placed = http.expectOne('/api/v1/orders');
    expect(placed.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{32,36}$/);
    expect(placed.request.body).toMatchObject({
      buyerName: 'Amara Perera',
      recipientName: 'Nila',
      zoneId: 'zone-7',
      deliveryDate: '2026-12-05',
      deliveryWindow: 'AFTERNOON',
      hidePrices: true,
      expectedTotal: 5300,
    });
    placed.flush({ orderNumber: 'AC-10001', trackingToken: 'secret' }, { status: 201, statusText: 'Created' });
    await settle(fixture);

    expect(navigate).toHaveBeenCalledWith(['/order', 'AC-10001'], { queryParams: { t: 'secret', placed: 1 } });
  });

  it('asks for the missing details instead of sending the order', async () => {
    const { fixture, page } = await openWithZoneAndDate();

    (page.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    await settle(fixture);

    expect(page.textContent).toContain('Enter your name.');
    expect(page.textContent).toContain('Choose a delivery time.');
    http.expectNone('/api/v1/orders');
  });

  it('shows why the order was refused and fetches the new prices', async () => {
    const { fixture, page } = await openWithZoneAndDate();
    fillPeople(page);
    radio(page, 'Afternoon').click();

    (page.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    http.expectOne('/api/v1/orders').flush(
      { detail: 'Sorry, only 1 of Assorted Praline Box left now. Please lower the quantity.' },
      { status: 409, statusText: 'Conflict' },
    );
    await settle(fixture);
    http.expectOne('/api/v1/checkout/quote').flush(quote({ readyToOrder: false }));
    await settle(fixture);
    http.expectOne((request) => request.url === '/api/v1/delivery/dates').flush([]);
    await settle(fixture);

    expect(page.querySelector('[role="alert"]')!.textContent).toContain('only 1 of Assorted Praline Box left');
  });
});

/** Waits for promises that resolve after an HTTP answer, then for rendering. */
async function settle(fixture: { whenStable(): Promise<unknown> }): Promise<void> {
  await fixture.whenStable();
  await new Promise((resolve) => setTimeout(resolve));
  await fixture.whenStable();
}

/** The time-window radio button whose label starts with the given word. */
function radio(page: HTMLElement, label: string): HTMLInputElement {
  const choice = Array.from(page.querySelectorAll('[role="radiogroup"] label')).find((candidate) =>
    candidate.textContent!.trim().startsWith(label),
  );
  return choice!.querySelector('input')!;
}
