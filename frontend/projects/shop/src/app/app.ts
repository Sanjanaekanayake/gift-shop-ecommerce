import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ShopCategories } from './catalog/shop-categories';

/** Page frame: announcement, header with the category menu, page content and footer. */
@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'shop-root',
  templateUrl: './app.html',
})
export class App {
  private readonly categories = inject(ShopCategories).all;
  protected readonly menuCategories = computed(
    () => this.categories()?.filter((category) => category.showInMenu) ?? [],
  );
  protected readonly year = new Date().getFullYear();
}
