import { Component, afterNextRender, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { BagStore } from './bag/bag-store';
import { ShopCategories } from './catalog/shop-categories';

/** Page frame: announcement, header with search, bag and category menu, page content and footer. */
@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'shop-root',
  templateUrl: './app.html',
})
export class App {
  private readonly categories = inject(ShopCategories).all;
  private readonly router = inject(Router);
  private readonly bagStore = inject(BagStore);

  protected readonly menuCategories = computed(
    () => this.categories()?.filter((category) => category.showInMenu) ?? [],
  );
  protected readonly bagCount = this.bagStore.count;
  protected readonly year = new Date().getFullYear();

  constructor() {
    // The bag is personal: load it in the browser only, after the server-rendered page is shown.
    afterNextRender(() => void this.bagStore.load());
  }

  protected search(event: Event, words: string): void {
    event.preventDefault();
    const q = words.trim();
    void this.router.navigate(['/shop'], { queryParams: q ? { q } : {} });
  }
}
