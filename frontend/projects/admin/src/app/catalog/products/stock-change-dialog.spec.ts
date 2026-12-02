import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { StockChangeDialog } from './stock-change-dialog';

describe('StockChangeDialog', () => {
  const close = vi.fn();

  function open() {
    TestBed.configureTestingModule({
      imports: [StockChangeDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: { productId: 'p1', productName: 'Praline Box', stockOnHand: 2 } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    const fixture = TestBed.createComponent(StockChangeDialog);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement, http: TestBed.inject(HttpTestingController) };
  }

  async function enter(fixture: ReturnType<typeof open>['fixture'], element: HTMLElement, quantity: string) {
    const input = element.querySelector<HTMLInputElement>('input[type="number"]')!;
    input.value = quantity;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  it('records new stock and closes with the history line', async () => {
    const { fixture, element, http } = open();
    await enter(fixture, element, '10');
    expect(element.textContent).toContain('Stock will be 12.');

    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    const request = http.expectOne('/api/v1/admin/products/p1/stock-movements');
    expect(request.request.body).toEqual({ type: 'RESTOCK', quantity: 10, reason: '' });
    const line = { id: 'm1', type: 'RESTOCK', quantity: 10, stockAfter: 12, reason: null, recordedBy: 'Amara', createdAt: '' };
    request.flush(line);
    await fixture.whenStable();

    expect(close).toHaveBeenCalledWith(line);
    http.verify();
  });

  it('does not send a removal of more than is in stock', async () => {
    const { fixture, element, http } = open();
    fixture.componentInstance['form'].controls.type.setValue('DAMAGED');
    await enter(fixture, element, '5');

    expect(element.textContent).toContain('That is more than the 2 in stock.');
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectNone('/api/v1/admin/products/p1/stock-movements');
  });
});
