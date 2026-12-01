import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDropList, moveItemInArray } from '@angular/cdk/drag-drop';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { AdminCategory, CategoryAdminApi } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { problemMessage } from '../../shared/problem-details';

/** All categories in shop order. Drag a row (or use the arrows) to change the order on the home page and menu. */
@Component({
  selector: 'admin-category-list-page',
  imports: [RouterLink, MatButton, MatIconButton, MatProgressBar, CdkDropList, CdkDrag, CdkDragHandle],
  templateUrl: './category-list-page.html',
})
export class CategoryListPage implements OnInit {
  private readonly api = inject(CategoryAdminApi);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly categories = signal<AdminCategory[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadFailed = signal<string | null>(null);
  protected readonly savingOrder = signal(false);
  protected readonly iconSymbol = catalogIconSymbol;

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  protected async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(null);
    try {
      this.categories.set(await firstValueFrom(this.api.list()));
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The categories could not be loaded.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected dropped(drop: CdkDragDrop<AdminCategory[]>): Promise<void> {
    return this.move(drop.previousIndex, drop.currentIndex);
  }

  protected async move(from: number, to: number): Promise<void> {
    if (from === to || to < 0 || to >= this.categories().length) {
      return;
    }
    const previous = this.categories();
    const reordered = [...previous];
    moveItemInArray(reordered, from, to);
    this.categories.set(reordered);
    this.savingOrder.set(true);
    try {
      await firstValueFrom(this.api.arrange(reordered.map((category) => category.id)));
      this.snackBar.open('Order saved.', undefined, { duration: 2500 });
    } catch (error) {
      this.categories.set(previous);
      this.snackBar.open(problemMessage(error, 'The new order could not be saved.'), 'Close');
    } finally {
      this.savingOrder.set(false);
    }
  }
}
