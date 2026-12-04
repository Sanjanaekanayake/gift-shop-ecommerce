import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, PLATFORM_ID, computed, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { Bag, BagApi } from '@giftshop/api-client';
import { firstValueFrom } from 'rxjs';

/**
 * The shopper's bag for the whole page: the header count, the product page's "Add to bag" and the bag
 * page all read it. It is personal, so it is loaded only in the browser, never while rendering on the
 * server (server pages are the same for everyone).
 */
@Injectable({ providedIn: 'root' })
export class BagStore {
  private readonly api = inject(BagApi);
  private readonly inBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  /** null until loaded. */
  readonly bag = signal<Bag | null>(null);
  readonly count = computed(() => this.bag()?.itemCount ?? 0);

  async load(): Promise<void> {
    if (!this.inBrowser) {
      return;
    }
    try {
      this.bag.set(await firstValueFrom(this.api.get()));
    } catch {
      // The count stays hidden; the bag page shows its own error.
    }
  }

  /** @throws Error with a message for the shopper */
  async add(productSlug: string, quantity: number): Promise<void> {
    this.bag.set(await this.call(this.api.add(productSlug, quantity)));
  }

  async changeQuantity(itemId: string, quantity: number): Promise<void> {
    this.bag.set(await this.call(this.api.changeQuantity(itemId, quantity)));
  }

  async remove(itemId: string): Promise<void> {
    this.bag.set(await this.call(this.api.remove(itemId)));
  }

  /** After an order the bag on the server is closed; start again empty. */
  clear(): void {
    this.bag.set({ items: [], itemCount: 0, subtotal: 0, readyForCheckout: false });
  }

  private async call(request: Parameters<typeof firstValueFrom<Bag>>[0]): Promise<Bag> {
    try {
      return await firstValueFrom(request);
    } catch (error) {
      throw new Error(shopperMessage(error, 'Your bag could not be updated. Please try again.'));
    }
  }
}

/** The server's message for the shopper (problem "detail"), or a friendly fallback. */
export function shopperMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    const detail = (error.error as { detail?: unknown } | null)?.detail;
    if (typeof detail === 'string' && detail && error.status >= 400 && error.status < 500) {
      return detail;
    }
    if (error.status === 0) {
      return 'We cannot reach the shop right now. Please check your connection and try again.';
    }
  }
  return fallback;
}

/** Per-field messages from a 400 answer. */
export function shopperFieldErrors(error: unknown): Record<string, string> {
  if (error instanceof HttpErrorResponse && error.status === 400) {
    const errors = (error.error as { errors?: unknown } | null)?.errors;
    if (errors && typeof errors === 'object') {
      return errors as Record<string, string>;
    }
  }
  return {};
}
