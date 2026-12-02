import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { AdminProduct, ProductDetails } from '@giftshop/api-client';
import { ProductFormPage } from './product-form-page';

const pralineBox: AdminProduct = {
  id: 'p1',
  name: 'Assorted Praline Box',
  slug: 'assorted-praline-box',
  shortDescription: 'Hand-finished pralines',
  description: null,
  brand: null,
  tagLabel: 'Bestseller',
  status: 'DRAFT',
  featured: true,
  giftWrappable: true,
  perishable: true,
  price: 2450,
  compareAtPrice: null,
  sku: 'ASSORTED-PRALINE-BOX',
  weightGrams: null,
  lowStockAlert: 3,
  stockOnHand: 12,
  categoryIds: ['c1'],
  occasionIds: [],
  images: [],
  updatedAt: '2026-12-02T10:00:00Z',
};

describe('ProductFormPage', () => {
  let fixture: ComponentFixture<ProductFormPage>;
  let element: HTMLElement;
  let http: HttpTestingController;

  /** Lets awaited API calls finish and the page re-render. */
  async function settle() {
    await new Promise((resolve) => setTimeout(resolve));
    await fixture.whenStable();
  }

  async function open(id: string | null) {
    await TestBed.configureTestingModule({
      imports: [ProductFormPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap(id ? { id } : {}) } } },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ProductFormPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne('/api/v1/admin/categories').flush([
      { id: 'c1', name: 'Chocolates', slug: 'chocolates', active: true },
    ]);
    http.expectOne('/api/v1/admin/occasions').flush([{ id: 'o1', name: 'Birthday', slug: 'birthday', active: true }]);
    await settle();
    if (id) {
      http.expectOne(`/api/v1/admin/products/${id}`).flush(pralineBox);
      http.expectOne(`/api/v1/admin/products/${id}/stock-movements`).flush([
        { id: 'm1', type: 'RESTOCK', quantity: 12, stockAfter: 12, reason: 'Opening stock', recordedBy: 'Amara', createdAt: '2026-12-02T10:00:00Z' },
      ]);
      await settle();
    }
  }

  function type(selector: string, value: string) {
    const input = element.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit() {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await settle();
  }

  afterEach(() => http.verify());

  it('creates a draft product with its price and opening stock', async () => {
    await open(null);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    type('input[formcontrolname="name"]', "Aachi's Truffle Tin");
    type('input[formcontrolname="price"]', '1850.5');
    type('input[formcontrolname="openingStock"]', '20');

    await submit();

    const request = http.expectOne('/api/v1/admin/products');
    expect(request.request.method).toBe('POST');
    const sent = request.request.body as ProductDetails;
    expect(sent).toMatchObject({ name: "Aachi's Truffle Tin", slug: 'aachis-truffle-tin', price: 1850.5, openingStock: 20, status: 'DRAFT' });
    request.flush({ ...pralineBox, id: 'p2' });
    await settle();
    expect(navigate).toHaveBeenCalledWith(['/products', 'p2'], { replaceUrl: true });
  });

  it('does not send the form without a price', async () => {
    await open(null);
    type('input[formcontrolname="name"]', 'No price yet');

    await submit();

    http.expectNone('/api/v1/admin/products');
    expect(element.textContent).toContain('Enter the price.');
  });

  it('shows the stock, its history and server problems on the right field', async () => {
    await open('p1');
    expect(element.textContent).toContain('In stock');
    expect(element.textContent).toContain('Opening stock');
    expect(element.textContent).toContain('Amara');
    expect(element.querySelector('input[formcontrolname="openingStock"]')).toBeNull();

    type('input[formcontrolname="compareAtPrice"]', '2000');
    await submit();
    http.expectOne('/api/v1/admin/products/p1').flush(
      { detail: 'Please correct the highlighted fields.', errors: { compareAtPrice: 'The "was" price must be higher than the price.' } },
      { status: 400, statusText: 'Bad Request' },
    );
    await settle();

    expect(element.textContent).toContain('The "was" price must be higher than the price.');
  });
});
