import { formatRupees } from './money';

describe('formatRupees', () => {
  it('shows rupees with thousands separators and two decimals', () => {
    expect(formatRupees(2450)).toBe('Rs. 2,450.00');
    expect(formatRupees(1250.5)).toBe('Rs. 1,250.50');
    expect(formatRupees(0)).toBe('Rs. 0.00');
  });
});
