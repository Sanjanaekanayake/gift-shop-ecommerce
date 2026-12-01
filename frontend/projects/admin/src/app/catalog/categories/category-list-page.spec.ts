import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AdminCategory } from '@giftshop/api-client';
import { CategoryListPage } from './category-list-page';

function category(id: string, name: string, overrides: Partial<AdminCategory> = {}): AdminCategory {
  return {
    id,
    name,
    slug: name.toLowerCase(),
    tagline: null,
    description: null,
    imageUrl: null,
    icon: 'GIFT',
    displayOrder: 0,
    showOnHomepage: true,
    showInMenu: true,
    active: true,
    updatedAt: '2026-12-01T10:00:00Z',
    ...overrides,
  };
}

describe('CategoryListPage', () => {
  let fixture: ComponentFixture<CategoryListPage>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CategoryListPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CategoryListPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne('/api/v1/admin/categories').flush([
      category('a', 'Chocolates'),
      category('b', 'Hampers', { active: false }),
    ]);
    await fixture.whenStable();
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function names(): string[] {
    return Array.from(element.querySelectorAll('li a.font-medium')).map((link) => link.textContent!.trim());
  }

  it('lists categories in shop order and marks hidden ones', () => {
    expect(names()).toEqual(['Chocolates', 'Hampers']);
    expect(element.textContent).toContain('Hidden from shop');
  });

  it('saves the new order after moving a category up', async () => {
    element.querySelector<HTMLButtonElement>('button[aria-label="Move Hampers up"]')!.click();
    fixture.detectChanges();

    const request = http.expectOne('/api/v1/admin/categories/display-order');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ ids: ['b', 'a'] });
    request.flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(names()).toEqual(['Hampers', 'Chocolates']);
  });

  it('puts the old order back when saving fails', async () => {
    element.querySelector<HTMLButtonElement>('button[aria-label="Move Chocolates down"]')!.click();

    http
      .expectOne('/api/v1/admin/categories/display-order')
      .flush({ detail: 'The category list has changed since it was loaded.' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(names()).toEqual(['Chocolates', 'Hampers']);
  });
});
