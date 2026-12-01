import { SLUG_PATTERN, slugFromName } from './slug-from-name';

describe('slugFromName', () => {
  it('makes the same web addresses as the backend', () => {
    expect(slugFromName('Gift boxes')).toBe('gift-boxes');
    expect(slugFromName('  Teddy Bears & Toys!  ')).toBe('teddy-bears-and-toys');
    expect(slugFromName('Crème Brûlée')).toBe('creme-brulee');
    expect(slugFromName("Mother's Day")).toBe('mothers-day');
    expect(slugFromName('🎁 !!')).toBe('');
  });

  it('accepts only lower-case words joined by single hyphens', () => {
    expect(SLUG_PATTERN.test('gift-boxes')).toBe(true);
    expect(SLUG_PATTERN.test('Gift-Boxes')).toBe(false);
    expect(SLUG_PATTERN.test('gift--boxes')).toBe(false);
    expect(SLUG_PATTERN.test('-gift')).toBe(false);
  });
});
