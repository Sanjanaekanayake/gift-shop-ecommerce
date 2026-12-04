import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ShopProductList } from '@giftshop/api-client';
import { shopCategory, shopProductCard, shopProductList } from '../catalog/catalog.testing';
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

  function answerFeaturedProducts(body: ShopProductList | null, status = 200): void {
    http
      .expectOne((request) => request.url === '/api/v1/products' && request.params.get('featured') === 'true')
      .flush(body, { status, statusText: status === 200 ? 'OK' : 'Unavailable' });
  }

  it('shows a tile for each home page category, with its picture or icon', async () => {
    const fixture = TestBed.createComponent(HomePage);
    http.expectOne('/api/v1/categories').flush([
      shopCategory('gift-boxes', 'Gift boxes', { imageUrl: '/api/v1/media/categories/abc.jpg', tagline: 'Ready to delight' }),
      shopCategory('chocolates', 'Chocolates', { icon: 'CHOCOLATE' }),
      shopCategory('hidden-from-home', 'Not here', { showOnHomepage: false }),
    ]);
    answerFeaturedProducts(shopProductList([]));
    http.expectOne('/api/v1/occasions').flush([{ slug: 'birthday', name: 'Birthday', icon: 'CAKE' }]);
    http.expectOne('/api/v1/banners').flush([]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    const tiles = Array.from(page.querySelectorAll('#categories li'));
    expect(tiles.map((tile) => tile.querySelector('strong')!.textContent!.trim())).toEqual(['Gift boxes', 'Chocolates']);
    expect(tiles[0].querySelector('img')!.getAttribute('src')).toBe('/api/v1/media/categories/abc.jpg');
    expect(tiles[0].textContent).toContain('Ready to delight');
    expect(tiles[1].textContent).toContain('🍫');
    expect(page.querySelector('a[href="/occasion/birthday"]')!.textContent).toContain('Birthday');
    expect(page.querySelector('#featured-heading')).toBeNull();
  });

  it('shows the featured products', async () => {
    const fixture = TestBed.createComponent(HomePage);
    http.expectOne('/api/v1/categories').flush([]);
    answerFeaturedProducts(shopProductList([shopProductCard('assorted-praline-box', 'Assorted Praline Box')]));
    http.expectOne('/api/v1/occasions').flush([]);
    http.expectOne('/api/v1/banners').flush([]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('#featured-heading')).not.toBeNull();
    expect(page.querySelector('a[href="/product/assorted-praline-box"]')!.textContent).toContain('Rs. 2,450.00');
  });

  it('shows the hero banner chosen in the admin instead of the built-in welcome', async () => {
    const fixture = TestBed.createComponent(HomePage);
    http.expectOne('/api/v1/categories').flush([]);
    answerFeaturedProducts(shopProductList([]));
    http.expectOne('/api/v1/occasions').flush([]);
    http.expectOne('/api/v1/banners').flush([
      {
        placement: 'HERO',
        eyebrow: 'Christmas gifts',
        title: 'Wrap up some',
        highlight: 'joy.',
        subtitle: null,
        buttonLabel: 'Shop hampers',
        link: '/category/gift-hampers',
        imageUrl: null,
      },
    ]);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('h1')!.textContent).toContain('Wrap up some');
    expect(page.querySelector('h1 em')!.textContent).toBe('joy.');
    expect(page.querySelector('a[href="/category/gift-hampers"]')!.textContent).toContain('Shop hampers');
  });

  it('says so politely when the catalogue cannot be reached', async () => {
    const fixture = TestBed.createComponent(HomePage);
    http.expectOne('/api/v1/categories').flush(null, { status: 503, statusText: 'Unavailable' });
    answerFeaturedProducts(null, 503);
    http.expectOne('/api/v1/occasions').flush([]);
    http.expectOne('/api/v1/banners').flush([]);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('taking a little break');
  });
});
