import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { AdminCategory } from '@giftshop/api-client';
import { CategoryFormPage } from './category-form-page';

const giftBoxes: AdminCategory = {
  id: 'c1',
  name: 'Gift boxes',
  slug: 'gift-boxes',
  tagline: 'Ready to delight',
  description: null,
  imageUrl: null,
  icon: 'RIBBON',
  displayOrder: 0,
  showOnHomepage: true,
  showInMenu: true,
  active: true,
  updatedAt: '2026-12-01T10:00:00Z',
};

describe('CategoryFormPage', () => {
  let fixture: ComponentFixture<CategoryFormPage>;
  let element: HTMLElement;
  let http: HttpTestingController;

  async function open(id: string | null) {
    await TestBed.configureTestingModule({
      imports: [CategoryFormPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap(id ? { id } : {}) } } },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CategoryFormPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  function type(selector: string, value: string) {
    const input = element.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit() {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  afterEach(() => http.verify());

  it('suggests the web address from the name and creates the category', async () => {
    await open(null);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    type('input[formcontrolname="name"]', 'Teddy Bears & Toys');
    await fixture.whenStable();

    await submit();
    const request = http.expectOne('/api/v1/admin/categories');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toMatchObject({
      name: 'Teddy Bears & Toys',
      slug: 'teddy-bears-and-toys',
      active: true,
      showOnHomepage: true,
    });
    request.flush({ ...giftBoxes, id: 'new-id' });
    await fixture.whenStable();

    expect(navigate).toHaveBeenCalledWith(['/categories', 'new-id'], { replaceUrl: true });
  });

  it('does not call the server while the name is missing', async () => {
    await open(null);

    await submit();
    fixture.detectChanges();

    http.expectNone('/api/v1/admin/categories');
    expect(element.textContent).toContain('Enter a name.');
  });

  it('shows a taken web address next to that field', async () => {
    await open(null);
    type('input[formcontrolname="name"]', 'Hampers');
    await submit();

    http.expectOne('/api/v1/admin/categories').flush(
      { detail: 'Another category already uses the web address "hampers".' },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(element.textContent).toContain('Another category already uses the web address "hampers".');
  });

  it('loads an existing category and saves changes', async () => {
    await open('c1');
    http.expectOne('/api/v1/admin/categories/c1').flush(giftBoxes);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(element.querySelector<HTMLInputElement>('input[formcontrolname="slug"]')!.value).toBe('gift-boxes');

    type('input[formcontrolname="tagline"]', 'Wrapped with love');
    await submit();

    const request = http.expectOne('/api/v1/admin/categories/c1');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toMatchObject({ slug: 'gift-boxes', tagline: 'Wrapped with love', icon: 'RIBBON' });
    request.flush({ ...giftBoxes, tagline: 'Wrapped with love' });
  });

  it('refuses pictures that are not JPEG or PNG before uploading', async () => {
    await open('c1');
    http.expectOne('/api/v1/admin/categories/c1').flush(giftBoxes);
    await fixture.whenStable();
    fixture.detectChanges();

    const input = element.querySelector<HTMLInputElement>('input[type="file"]')!;
    Object.defineProperty(input, 'files', { value: [new File(['GIF89a'], 'card.gif', { type: 'image/gif' })] });
    input.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    fixture.detectChanges();

    http.expectNone('/api/v1/admin/categories/c1/image');
    expect(element.textContent).toContain('Please choose a JPEG or PNG image.');
  });
});
