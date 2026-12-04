import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { RESPONSE_INIT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { shopProduct } from './catalog.testing';
import { ProductPage } from './product-page';

describe('ProductPage', () => {
  const response: ResponseInit = {};
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProductPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ slug: 'assorted-praline-box' })) } },
        { provide: RESPONSE_INIT, useValue: response },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('shows price, offer, low stock and where the product belongs', async () => {
    const fixture = TestBed.createComponent(ProductPage);
    http.expectOne('/api/v1/products/assorted-praline-box').flush(
      shopProduct('assorted-praline-box', 'Assorted Praline Box', {
        price: 2450,
        compareAtPrice: 2950,
        fewLeft: 2,
        imageUrls: ['/api/v1/media/products/one.jpg', '/api/v1/media/products/two.jpg'],
        categories: [{ slug: 'chocolates', name: 'Chocolates' }],
        occasions: [{ slug: 'birthday', name: 'Birthday' }],
      }),
    );
    http.match('/api/v1/products/assorted-praline-box/related').forEach((request) => request.flush([]));
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('h1')!.textContent).toContain('Assorted Praline Box');
    expect(page.textContent).toContain('Rs. 2,450.00');
    expect(page.textContent).toContain('Save Rs. 500.00');
    expect(page.textContent).toContain('Only 2 left');
    expect(page.querySelector('nav a[href="/category/chocolates"]')).not.toBeNull();
    expect(page.querySelector('a[href="/occasion/birthday"]')).not.toBeNull();

    const mainPicture = () => page.querySelector('section[aria-label="Pictures"] > div img')!.getAttribute('src');
    expect(mainPicture()).toBe('/api/v1/media/products/one.jpg');
    (page.querySelector('button[aria-label="Show picture 2"]') as HTMLButtonElement).click();
    http.match('/api/v1/products/assorted-praline-box/related').forEach((request) => request.flush([]));
    await fixture.whenStable();
    expect(mainPicture()).toBe('/api/v1/media/products/two.jpg');
  });

  it('adds the chosen quantity to the bag', async () => {
    const fixture = TestBed.createComponent(ProductPage);
    http.expectOne('/api/v1/products/assorted-praline-box').flush(shopProduct('assorted-praline-box', 'Assorted Praline Box'));
    http.expectOne('/api/v1/products/assorted-praline-box/related').flush([]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    const quantity = page.querySelector('select[aria-label="Quantity"]') as HTMLSelectElement;
    quantity.value = '2';
    quantity.dispatchEvent(new Event('change'));
    addToBagButton(page).click();

    const add = http.expectOne('/api/v1/bag/items');
    expect(add.request.body).toEqual({ productSlug: 'assorted-praline-box', quantity: 2 });
    add.flush({ items: [], itemCount: 2, subtotal: 4900, readyForCheckout: true });
    await fixture.whenStable();

    expect(page.textContent).toContain('Added to your bag');
  });

  it('shows the reason when the gift cannot be added', async () => {
    const fixture = TestBed.createComponent(ProductPage);
    http.expectOne('/api/v1/products/assorted-praline-box').flush(shopProduct('assorted-praline-box', 'Assorted Praline Box'));
    http.expectOne('/api/v1/products/assorted-praline-box/related').flush([]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    addToBagButton(page).click();
    http.expectOne('/api/v1/bag/items').flush({ detail: 'Only 1 of Assorted Praline Box left.' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(page.querySelector('[role="alert"]')!.textContent).toContain('Only 1 of Assorted Praline Box left.');
  });

  function addToBagButton(page: HTMLElement): HTMLButtonElement {
    return Array.from(page.querySelectorAll('button')).find((button) => button.textContent!.includes('Add to bag'))!;
  }

  it('answers 404 for a product that is not in the shop', async () => {
    const fixture = TestBed.createComponent(ProductPage);
    http.expectOne('/api/v1/products/assorted-praline-box').flush(null, { status: 404, statusText: 'Not Found' });
    http.match('/api/v1/products/assorted-praline-box/related').forEach((request) => request.flush([]));
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain("We couldn't find that gift");
    expect(response.status).toBe(404);
  });
});
