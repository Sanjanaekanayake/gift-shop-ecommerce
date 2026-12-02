const RUPEES = new Intl.NumberFormat('en-LK', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

/** 2450 becomes "Rs. 2,450.00", as prices are shown across the shop and admin. */
export function formatRupees(amount: number): string {
  return `Rs. ${RUPEES.format(amount)}`;
}
