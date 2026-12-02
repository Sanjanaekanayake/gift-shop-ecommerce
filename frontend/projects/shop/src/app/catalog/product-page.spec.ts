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
    await fixture.whenStable();
    expect(mainPicture()).toBe('/api/v1/media/products/two.jpg');
  });

  it('answers 404 for a product that is not in the shop', async () => {
    const fixture = TestBed.createComponent(ProductPage);
    http.expectOne('/api/v1/products/assorted-praline-box').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain("We couldn't find that gift");
    expect(response.status).toBe(404);
  });
});
