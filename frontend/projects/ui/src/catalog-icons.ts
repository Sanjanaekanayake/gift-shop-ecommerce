/**
 * Built-in pictures for categories and occasions, used when no image has been uploaded.
 * The keys match the backend enum giftshop.catalog.CatalogIcon.
 */
export const CATALOG_ICONS = {
  GIFT: { symbol: '🎁', label: 'Gift' },
  CHOCOLATE: { symbol: '🍫', label: 'Chocolate' },
  RIBBON: { symbol: '🎀', label: 'Ribbon' },
  TEDDY: { symbol: '🧸', label: 'Teddy bear' },
  HAMPER: { symbol: '🧺', label: 'Hamper' },
  SWEETS: { symbol: '🍬', label: 'Sweets' },
  CAKE: { symbol: '🎂', label: 'Cake' },
  HEART: { symbol: '💝', label: 'Heart' },
  FLOWER: { symbol: '🌷', label: 'Flower' },
  LETTER: { symbol: '💌', label: 'Love letter' },
  BALLOON: { symbol: '🎈', label: 'Balloon' },
  STAR: { symbol: '⭐', label: 'Star' },
} as const;

export type CatalogIcon = keyof typeof CATALOG_ICONS;

export const CATALOG_ICON_KEYS = Object.keys(CATALOG_ICONS) as CatalogIcon[];

/** The symbol to show for an icon; a gift when none is chosen. */
export function catalogIconSymbol(icon: CatalogIcon | null | undefined): string {
  return CATALOG_ICONS[icon ?? 'GIFT'].symbol;
}
