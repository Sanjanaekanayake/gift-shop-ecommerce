import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDropList, moveItemInArray } from '@angular/cdk/drag-drop';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatProgressBar } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { AdminOccasion, OccasionAdminApi } from '@giftshop/api-client';
import { catalogIconSymbol } from '@giftshop/ui';
import { firstValueFrom } from 'rxjs';
import { problemMessage } from '../../shared/problem-details';

/** All occasions in shop order ("Shop by occasion"). Drag a row or use the arrows to reorder. */
@Component({
  selector: 'admin-occasion-list-page',
  imports: [RouterLink, MatButton, MatIconButton, MatProgressBar, CdkDropList, CdkDrag, CdkDragHandle],
  template: `
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Catalogue</div>
        <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">Occasions</h1>
        <p class="mt-2 max-w-xl text-sm leading-relaxed text-muted">
          Reasons to give a gift. Shoppers use them to find ideas; products are tagged with them later.
        </p>
      </div>
      <a matButton="filled" routerLink="/occasions/new">New occasion</a>
    </div>

    <div class="mt-6 h-1">
      @if (loading() || savingOrder()) {
        <mat-progress-bar mode="indeterminate" aria-label="Loading" />
      }
    </div>

    @if (loadFailed(); as message) {
      <div class="mt-4 rounded border border-line bg-white p-5 text-sm" role="alert">
        <p>{{ message }}</p>
        <button matButton="outlined" type="button" class="mt-3" (click)="load()">Try again</button>
      </div>
    } @else if (!loading() && occasions().length === 0) {
      <div class="mt-4 rounded border border-dashed border-line bg-white p-8 text-center">
        <p class="font-serif text-2xl text-cocoa">No occasions yet</p>
        <p class="mt-1 text-sm text-muted">For example "Birthday", "Anniversary" or "Thank you".</p>
        <a matButton="filled" routerLink="/occasions/new" class="mt-4">New occasion</a>
      </div>
    } @else {
      <ol
        class="mt-4 divide-y divide-line overflow-hidden rounded border border-line bg-white"
        cdkDropList
        [cdkDropListData]="occasions()"
        [cdkDropListDisabled]="savingOrder()"
        (cdkDropListDropped)="dropped($event)"
        aria-label="Occasions in shop order"
      >
        @for (occasion of occasions(); track occasion.id; let position = $index; let first = $first; let last = $last) {
          <li cdkDrag cdkDragLockAxis="y" class="flex items-center gap-3 bg-white px-3 py-3 sm:gap-4">
            <span cdkDragHandle class="cursor-grab select-none px-1 text-lg leading-none text-muted" title="Drag to reorder" aria-hidden="true">⋮⋮</span>
            <span class="grid size-10 shrink-0 place-items-center rounded border border-line bg-cream text-xl" aria-hidden="true">
              {{ iconSymbol(occasion.icon) }}
            </span>
            <div class="min-w-0 flex-1">
              <a [routerLink]="['/occasions', occasion.id]" class="font-medium text-cocoa no-underline hover:underline">{{ occasion.name }}</a>
              <div class="truncate text-xs text-muted">/occasion/{{ occasion.slug }}</div>
              @if (!occasion.active) {
                <span class="mt-1 inline-block rounded-sm bg-[#f3e1e1] px-1.5 py-0.5 text-[11px] text-[#8a3a3a]">Hidden from shop</span>
              }
            </div>
            <div class="flex shrink-0 items-center">
              <button matIconButton type="button" [disabled]="first || savingOrder()" (click)="move(position, position - 1)" [attr.aria-label]="'Move ' + occasion.name + ' up'">↑</button>
              <button matIconButton type="button" [disabled]="last || savingOrder()" (click)="move(position, position + 1)" [attr.aria-label]="'Move ' + occasion.name + ' down'">↓</button>
              <a matButton [routerLink]="['/occasions', occasion.id]" class="hidden sm:inline-flex">Edit</a>
            </div>
          </li>
        }
      </ol>
    }
  `,
})
export class OccasionListPage implements OnInit {
  private readonly api = inject(OccasionAdminApi);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly occasions = signal<AdminOccasion[]>([]);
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
      this.occasions.set(await firstValueFrom(this.api.list()));
    } catch (error) {
      this.loadFailed.set(problemMessage(error, 'The occasions could not be loaded.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected dropped(drop: CdkDragDrop<AdminOccasion[]>): Promise<void> {
    return this.move(drop.previousIndex, drop.currentIndex);
  }

  protected async move(from: number, to: number): Promise<void> {
    if (from === to || to < 0 || to >= this.occasions().length) {
      return;
    }
    const previous = this.occasions();
    const reordered = [...previous];
    moveItemInArray(reordered, from, to);
    this.occasions.set(reordered);
    this.savingOrder.set(true);
    try {
      await firstValueFrom(this.api.arrange(reordered.map((occasion) => occasion.id)));
      this.snackBar.open('Order saved.', undefined, { duration: 2500 });
    } catch (error) {
      this.occasions.set(previous);
      this.snackBar.open(problemMessage(error, 'The new order could not be saved.'), 'Close');
    } finally {
      this.savingOrder.set(false);
    }
  }
}
