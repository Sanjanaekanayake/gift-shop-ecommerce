import { ProductStatus, StockMovementType } from '@giftshop/api-client';

/** How each status is named in the admin, with a one-line explanation for the status picker. */
export const PRODUCT_STATUSES: Record<ProductStatus, { label: string; hint: string }> = {
  DRAFT: { label: 'Draft', hint: 'Being prepared. Not in the shop yet.' },
  ACTIVE: { label: 'In the shop', hint: 'Shoppers can see it.' },
  INACTIVE: { label: 'Hidden', hint: 'Taken out of the shop for a while, e.g. out of season.' },
  ARCHIVED: { label: 'Archived', hint: 'No longer sold. Kept for past orders.' },
};

export const PRODUCT_STATUS_KEYS = Object.keys(PRODUCT_STATUSES) as ProductStatus[];

/** How each kind of stock change is named in the history and the "Change stock" dialog. */
export const STOCK_MOVEMENTS: Record<StockMovementType, string> = {
  RESTOCK: 'New stock arrived',
  SALE: 'Sold',
  CANCEL_RETURN: 'Order cancelled',
  ADJUSTMENT: 'Stock count',
  DAMAGED: 'Damaged',
  EXPIRED: 'Expired',
};
