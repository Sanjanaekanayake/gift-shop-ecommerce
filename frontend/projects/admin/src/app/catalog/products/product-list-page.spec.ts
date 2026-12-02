import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AdminProductSummary } from '@giftshop/api-client';
import { ProductListPage } from './product-list-page';

function summary(name: string, overrides: Partial<AdminProductSummary> = {}): AdminProductSummary {
  return {
    id: name,
    name,
    slug: name.toLowerCase().replaceAll(' ', '-'),
    status: 'ACTIVE',
    featured: false,
    price: 2450,
    compareAtPrice: null,
    sku: name.toUpperCase().replaceAll(' ', '-'),
    stockOnHand: 10,
    lowStockAlert: 3,
    imageUrl: null,
    categoryNames: ['Chocolates'],
    updatedAt: '2026-12-02T10:00:00Z',
    ...overrides,
  };
}

describe('ProductListPage', () => {
  it('lists products with stock warnings, and filters by status and search', async () => {
    TestBed.configureTestingModule({
      imports: [ProductListPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ProductListPage);
    fixture.detectChanges();
    http.expectOne('/api/v1/admin/products').flush([
      summary('Praline Box', { stockOnHand: 2 }),
      summary('Honey Teddy', { status: 'DRAFT', stockOnHand: 0 }),
      summary('Old Hamper', { status: 'ARCHIVED' }),
    ]);
    await new Promise((resolve) => setTimeout(resolve));
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    const names = () => Array.from(page.querySelectorAll('ul[aria-label="Products"] li a')).map((link) => link.textContent!.trim());

    expect(names()).toEqual(['Praline Box', 'Honey Teddy']);
    expect(page.textContent).toContain('Low stock');
    expect(page.textContent).toContain('Out of stock');
    expect(page.textContent).toContain('Rs. 2,450.00');

    const filter = (label: string) =>
      Array.from(page.querySelectorAll<HTMLButtonElement>('[aria-label="Show products by status"] button')).find((button) =>
        button.textContent!.includes(label),
      )!;
    filter('Archived').click();
    await fixture.whenStable();
    expect(names()).toEqual(['Old Hamper']);

    filter('All').click();
    const search = page.querySelector<HTMLInputElement>('input[type="search"]')!;
    search.value = 'teddy';
    search.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(names()).toEqual(['Honey Teddy']);
    http.verify();
  });
});
