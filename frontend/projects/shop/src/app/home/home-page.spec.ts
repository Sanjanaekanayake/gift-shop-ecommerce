import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { shopCategory } from '../catalog/shop-category.testing';
import { HomePage } from './home-page';

describe('HomePage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HomePage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('shows a tile for each home page category, with its picture or icon', async () => {
    const fixture = TestBed.createComponent(HomePage);
    http.expectOne('/api/v1/categories').flush([
      shopCategory('gift-boxes', 'Gift boxes', { imageUrl: '/api/v1/media/categories/abc.jpg', tagline: 'Ready to delight' }),
      shopCategory('chocolates', 'Chocolates', { icon: 'CHOCOLATE' }),
      shopCategory('hidden-from-home', 'Not here', { showOnHomepage: false }),
    ]);
    http.expectOne('/api/v1/occasions').flush([{ slug: 'birthday', name: 'Birthday', icon: 'CAKE' }]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    const tiles = Array.from(page.querySelectorAll('#categories li'));
    expect(tiles.map((tile) => tile.querySelector('strong')!.textContent!.trim())).toEqual(['Gift boxes', 'Chocolates']);
    expect(tiles[0].querySelector('img')!.getAttribute('src')).toBe('/api/v1/media/categories/abc.jpg');
    expect(tiles[0].textContent).toContain('Ready to delight');
    expect(tiles[1].textContent).toContain('🍫');
    expect(page.textContent).toContain('Birthday');
  });

  it('says so politely when the catalogue cannot be reached', async () => {
    const fixture = TestBed.createComponent(HomePage);
    http.expectOne('/api/v1/categories').flush(null, { status: 503, statusText: 'Unavailable' });
    http.expectOne('/api/v1/occasions').flush([]);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('taking a little break');
  });
});
