import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { shopCategory } from './catalog/shop-category.testing';

describe('App', () => {
  it('builds the menu from the categories the admin chose to show there', async () => {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(App);
    const http = TestBed.inject(HttpTestingController);

    http.expectOne('/api/v1/categories').flush([
      shopCategory('chocolates', 'Chocolates'),
      shopCategory('seasonal', 'Seasonal', { showInMenu: false }),
    ]);
    await fixture.whenStable();

    const menu = fixture.nativeElement.querySelector('nav[aria-label="Shop categories"]') as HTMLElement;
    expect(menu.textContent).toContain('Chocolates');
    expect(menu.textContent).not.toContain('Seasonal');
    expect(menu.querySelector('a[href="/category/chocolates"]')).not.toBeNull();
    http.verify();
  });
});
