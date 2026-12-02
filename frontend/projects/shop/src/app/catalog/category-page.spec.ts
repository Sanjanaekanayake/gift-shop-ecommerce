import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { RESPONSE_INIT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { shopCategory, shopProductCard, shopProductList } from './catalog.testing';
import { CategoryPage } from './category-page';

describe('CategoryPage', () => {
  const response: ResponseInit = {};
  let http: HttpTestingController;

  function openPage(query: Record<string, string> = {}): void {
    TestBed.configureTestingModule({
      imports: [CategoryPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { paramMap: of(convertToParamMap({ slug: 'gift-boxes' })), queryParamMap: of(convertToParamMap(query)) },
        },
        { provide: RESPONSE_INIT, useValue: response },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => http.verify());

  it('shows the category and its products from the API', async () => {
    openPage();
    const fixture = TestBed.createComponent(CategoryPage);
    http
      .expectOne('/api/v1/categories/gift-boxes')
      .flush(shopCategory('gift-boxes', 'Gift boxes', { tagline: 'Ready to delight', description: 'Wrapped with love.' }));
    http
      .expectOne((request) => request.url === '/api/v1/products' && request.params.get('category') === 'gift-boxes')
      .flush(shopProductList([shopProductCard('blush-ribbon-gift-box', 'Blush Ribbon Gift Box', { compareAtPrice: 3500 })]));
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('h1')!.textContent).toContain('Gift boxes');
    expect(page.textContent).toContain('Wrapped with love.');
    const card = page.querySelector('a[href="/product/blush-ribbon-gift-box"]')!;
    expect(card.textContent).toContain('Blush Ribbon Gift Box');
    expect(card.textContent).toContain('Rs. 3,500.00');
  });

  it('asks the API for the page in the address (?page=2 is page index 1)', async () => {
    openPage({ page: '2' });
    const fixture = TestBed.createComponent(CategoryPage);
    http.expectOne('/api/v1/categories/gift-boxes').flush(shopCategory('gift-boxes', 'Gift boxes'));
    const products = http.expectOne((request) => request.url === '/api/v1/products');
    expect(products.request.params.get('page')).toBe('1');
    products.flush(shopProductList([shopProductCard('a', 'A')], { page: 1, totalPages: 3, totalItems: 50 }));
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Page 2 of 3');
  });

  it('answers 404 for a category that does not exist or is hidden', async () => {
    openPage();
    const fixture = TestBed.createComponent(CategoryPage);
    http.expectOne((request) => request.url === '/api/v1/products').flush(shopProductList([]));
    http.expectOne('/api/v1/categories/gift-boxes').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain("We couldn't find that collection");
    expect(response.status).toBe(404);
  });
});
