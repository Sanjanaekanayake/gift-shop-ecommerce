import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatProgressBar } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { AdminBanner, BannerAdminApi } from '@giftshop/api-client';
import { firstValueFrom } from 'rxjs';
import { problemMessage } from '../shared/problem-details';

/** /banners: the home page's hero banner(s) and promo panels, in display order. */
@Component({
  selector: 'admin-banner-list-page',
  imports: [RouterLink, MatButton, MatIconButton, MatProgressBar],
  template: `
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <div class="text-[10px] font-bold uppercase tracking-[2.7px] text-rose">Home page</div>
        <h1 class="mt-2 font-serif text-4xl font-semibold text-cocoa">Banners</h1>
        <p class="mt-2 max-w-xl text-sm leading-relaxed text-muted">
          The first showing hero banner is the big welcome at the top of the home page; promo banners appear below the
          categories. Without a hero banner the shop shows its own welcome.
        </p>
      </div>
      <a matButton="filled" routerLink="/banners/new">New banner</a>
    </div>

    <div class="mt-6 h-1">
      @if (loading()) { <mat-progress-bar mode="indeterminate" aria-label="Loading" /> }
    </div>
    @if (problem(); as message) {
      <p class="mt-3 rounded border border-[#e8c5c5] bg-[#fbf0f0] px-4 py-3 text-sm text-[#8a3a3a]" role="alert">{{ message }}</p>
    }

    @for (group of groups(); track group.placement) {
      <h2 class="mt-6 font-serif text-2xl text-cocoa">{{ group.title }}</h2>
      @if (group.banners.length === 0) {
        <p class="mt-2 rounded border border-dashed border-line bg-white p-5 text-sm text-muted">None yet.</p>
      } @else {
        <ul class="mt-2 divide-y divide-line overflow-hidden rounded border border-line bg-white">
          @for (banner of group.banners; track banner.id; let first = $first; let last = $last) {
            <li class="flex items-center gap-3 px-3 py-3">
              <div class="grid h-12 w-20 shrink-0 place-items-center overflow-hidden rounded border border-line bg-cream text-xl">
                @if (banner.imageUrl) {
                  <img [src]="banner.imageUrl" alt="" class="size-full object-cover" />
                } @else {
                  <span aria-hidden="true">🎀</span>
                }
              </div>
              <div class="min-w-0 flex-1">
                <a [routerLink]="['/banners', banner.id]" class="font-medium text-cocoa no-underline hover:underline">
                  {{ banner.title }} {{ banner.highlight }}
                </a>
                <div class="mt-1 text-[11px]">
                  @if (banner.showingNow) {
                    <span class="rounded-sm bg-[#e3efe3] px-1.5 py-0.5 text-[#355e35]">Showing now</span>
                  } @else if (banner.active) {
                    <span class="rounded-sm bg-cream px-1.5 py-0.5 text-muted">Scheduled</span>
                  } @else {
                    <span class="rounded-sm bg-cream px-1.5 py-0.5 text-muted">Off</span>
                  }
                </div>
              </div>
              <button matIconButton type="button" [disabled]="first || saving()" (click)="move(banner, -1)" aria-label="Move up">↑</button>
              <button matIconButton type="button" [disabled]="last || saving()" (click)="move(banner, 1)" aria-label="Move down">↓</button>
            </li>
          }
        </ul>
      }
    }
  `,
})
export class BannerListPage implements OnInit {
  private readonly api = inject(BannerAdminApi);

  protected readonly banners = signal<AdminBanner[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly problem = signal<string | null>(null);

  protected readonly groups = computed(() => [
    { placement: 'HERO', title: 'Hero (top of the home page)', banners: this.banners().filter((banner) => banner.placement === 'HERO') },
    { placement: 'PROMO', title: 'Promo panels', banners: this.banners().filter((banner) => banner.placement === 'PROMO') },
  ]);

  async ngOnInit(): Promise<void> {
    try {
      this.banners.set(await firstValueFrom(this.api.list()));
    } catch (error) {
      this.problem.set(problemMessage(error, 'The banners could not be loaded.'));
    } finally {
      this.loading.set(false);
    }
  }

  /** Moves a banner within its placement, then saves the whole order. */
  protected async move(banner: AdminBanner, step: -1 | 1): Promise<void> {
    const samePlacement = this.banners().filter((candidate) => candidate.placement === banner.placement);
    const position = samePlacement.indexOf(banner);
    const target = position + step;
    if (target < 0 || target >= samePlacement.length) {
      return;
    }
    [samePlacement[position], samePlacement[target]] = [samePlacement[target], samePlacement[position]];
    const others = this.banners().filter((candidate) => candidate.placement !== banner.placement);
    const arranged = banner.placement === 'HERO' ? [...samePlacement, ...others] : [...others, ...samePlacement];
    const previous = this.banners();
    this.banners.set(arranged);
    this.saving.set(true);
    try {
      await firstValueFrom(this.api.arrange(arranged.map((candidate) => candidate.id)));
    } catch (error) {
      this.banners.set(previous);
      this.problem.set(problemMessage(error, 'The new order could not be saved.'));
    } finally {
      this.saving.set(false);
    }
  }
}
