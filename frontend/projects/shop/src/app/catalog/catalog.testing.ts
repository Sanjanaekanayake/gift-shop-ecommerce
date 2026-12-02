import { ShopCategory, ShopProduct, ShopProductCard, ShopProductList } from '@giftshop/api-client';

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

/** Test data: a product card in stock, without a picture. */
export function shopProductCard(slug: string, name: string, overrides: Partial<ShopProductCard> = {}): ShopProductCard {
  return {
    slug,
    name,
    shortDescription: null,
    tagLabel: null,
    price: 2450,
    compareAtPrice: null,
    imageUrl: null,
    icon: 'CHOCOLATE',
    categoryName: 'Chocolates',
    inStock: true,
    ...overrides,
  };
}

/** Test data: one page of products. */
export function shopProductList(items: ShopProductCard[], overrides: Partial<ShopProductList> = {}): ShopProductList {
  return { items, page: 0, size: 24, totalItems: items.length, totalPages: items.length > 0 ? 1 : 0, ...overrides };
}

/** Test data: a product page in stock, without pictures. */
export function shopProduct(slug: string, name: string, overrides: Partial<ShopProduct> = {}): ShopProduct {
  return {
    slug,
    name,
    shortDescription: null,
    description: null,
    brand: null,
    tagLabel: null,
    price: 2450,
    compareAtPrice: null,
    imageUrls: [],
    icon: 'CHOCOLATE',
    categories: [],
    occasions: [],
    inStock: true,
    fewLeft: null,
    giftWrappable: true,
    perishable: false,
    weightGrams: null,
    ...overrides,
  };
}
