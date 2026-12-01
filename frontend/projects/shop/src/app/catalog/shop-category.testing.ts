import { ShopCategory } from '@giftshop/api-client';

/** Test data: a visible category with sensible defaults. */
export function shopCategory(slug: string, name: string, overrides: Partial<ShopCategory> = {}): ShopCategory {
  return {
    slug,
    name,
    tagline: null,
    description: null,
    imageUrl: null,
    icon: 'GIFT',
    showOnHomepage: true,
    showInMenu: true,
    ...overrides,
  };
}
