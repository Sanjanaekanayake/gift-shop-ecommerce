import { DeliveryStatus, OrderStatus, PaymentStatus } from '@giftshop/api-client';

/** Words and badge colours for the three statuses of an order. */
export const ORDER_STATUS: Record<OrderStatus, { label: string; badge: string }> = {
  PENDING_PAYMENT: { label: 'Waiting for payment', badge: 'bg-cream text-muted' },
  PLACED: { label: 'New', badge: 'bg-[#f6e3cf] text-[#7a4a1d]' },
  CONFIRMED: { label: 'Confirmed', badge: 'bg-[#e4ebf5] text-[#2f4a6e]' },
  PACKED: { label: 'Packed', badge: 'bg-[#ece4f5] text-[#4e3470]' },
  COMPLETED: { label: 'Completed', badge: 'bg-[#e3efe3] text-[#355e35]' },
  CANCELLED: { label: 'Cancelled', badge: 'bg-[#f3e1e1] text-[#8a3a3a]' },
};

export const DELIVERY_STATUS: Record<DeliveryStatus, { label: string; badge: string }> = {
  NOT_ARRANGED: { label: 'No rider yet', badge: 'bg-cream text-muted' },
  ARRANGED: { label: 'Rider booked', badge: 'bg-[#e4ebf5] text-[#2f4a6e]' },
  OUT_FOR_DELIVERY: { label: 'Out for delivery', badge: 'bg-[#f6e3cf] text-[#7a4a1d]' },
  DELIVERED: { label: 'Delivered', badge: 'bg-[#e3efe3] text-[#355e35]' },
  FAILED: { label: 'Delivery failed', badge: 'bg-[#f3e1e1] text-[#8a3a3a]' },
  RETURNED: { label: 'Returned to shop', badge: 'bg-[#f3e1e1] text-[#8a3a3a]' },
};

export const PAYMENT_STATUS: Record<PaymentStatus, { label: string; badge: string }> = {
  PENDING: { label: 'Cash due', badge: 'bg-cream text-muted' },
  PROCESSING: { label: 'Processing', badge: 'bg-cream text-muted' },
  PAID: { label: 'Paid', badge: 'bg-[#e3efe3] text-[#355e35]' },
  COLLECTED: { label: 'Cash with rider', badge: 'bg-[#f6e3cf] text-[#7a4a1d]' },
  SETTLED: { label: 'Cash received', badge: 'bg-[#e3efe3] text-[#355e35]' },
  DISPUTED: { label: 'Not paid', badge: 'bg-[#f3e1e1] text-[#8a3a3a]' },
  WRITTEN_OFF: { label: 'Written off', badge: 'bg-[#f3e1e1] text-[#8a3a3a]' },
  FAILED: { label: 'Failed', badge: 'bg-[#f3e1e1] text-[#8a3a3a]' },
  CANCELLED: { label: 'Nothing due', badge: 'bg-cream text-muted' },
  REFUNDED: { label: 'Refunded', badge: 'bg-cream text-muted' },
};

/** Status filters on the order list. */
export const ORDER_FILTERS: { value: string; label: string }[] = [
  { value: 'OPEN', label: 'To do' },
  { value: 'PLACED', label: 'New' },
  { value: 'CONFIRMED', label: 'Confirmed' },
  { value: 'PACKED', label: 'Packed' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'ALL', label: 'All' },
];

/** How a history line reads, e.g. "Delivery: Out for delivery". */
export function historyLabel(lifecycle: 'ORDER' | 'PAYMENT' | 'DELIVERY', status: string): string {
  switch (lifecycle) {
    case 'ORDER':
      return 'Order: ' + (ORDER_STATUS[status as OrderStatus]?.label ?? status);
    case 'DELIVERY':
      return 'Delivery: ' + (DELIVERY_STATUS[status as DeliveryStatus]?.label ?? status);
    case 'PAYMENT':
      return 'Payment: ' + (PAYMENT_STATUS[status as PaymentStatus]?.label ?? status);
  }
}

const DAY = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' });
const MOMENT = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  hour: 'numeric',
  minute: '2-digit',
  timeZone: 'Asia/Colombo',
});

/** "Sat 5 Dec" for a yyyy-mm-dd delivery date. */
export function deliveryDay(isoDate: string): string {
  return DAY.format(new Date(isoDate + 'T00:00:00Z'));
}

/** "4 Dec, 11:24" in Colombo time. */
export function moment(instant: string): string {
  return MOMENT.format(new Date(instant));
}

/** Today in Colombo as yyyy-mm-dd. */
export function colomboToday(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Colombo' }).format(new Date());
}
