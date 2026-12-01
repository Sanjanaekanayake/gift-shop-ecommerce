import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { RESPONSE_INIT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { shopCategory } from './shop-category.testing';
import { CategoryPage } from './category-page';

describe('CategoryPage', () => {
  const response: ResponseInit = {};
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CategoryPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ slug: 'gift-boxes' })) } },
        { provide: RESPONSE_INIT, useValue: response },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('shows the category from the API', async () => {
    const fixture = TestBed.createComponent(CategoryPage);
    http
      .expectOne('/api/v1/categories/gift-boxes')
      .flush(shopCategory('gift-boxes', 'Gift boxes', { tagline: 'Ready to delight', description: 'Wrapped with love.' }));
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('h1')!.textContent).toContain('Gift boxes');
    expect(page.textContent).toContain('Wrapped with love.');
  });

  it('answers 404 for a category that does not exist or is hidden', async () => {
    const fixture = TestBed.createComponent(CategoryPage);
    http.expectOne('/api/v1/categories/gift-boxes').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain("We couldn't find that collection");
    expect(response.status).toBe(404);
  });
});
