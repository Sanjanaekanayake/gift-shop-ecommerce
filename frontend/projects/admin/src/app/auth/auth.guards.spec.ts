import { safeReturnUrl } from './auth.guards';

describe('safeReturnUrl', () => {
  it('keeps in-app paths', () => {
    expect(safeReturnUrl('/orders?status=new')).toBe('/orders?status=new');
  });

  it('falls back to the dashboard for missing or external targets', () => {
    expect(safeReturnUrl(null)).toBe('/');
    expect(safeReturnUrl('https://example.com')).toBe('/');
    expect(safeReturnUrl('//example.com/path')).toBe('/');
  });
});
