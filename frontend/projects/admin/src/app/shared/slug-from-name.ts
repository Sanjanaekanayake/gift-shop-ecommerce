/**
 * The web-address name the backend would make from a name ("Teddy Bears & Toys" becomes
 * "teddy-bears-and-toys"), shown as a suggestion while the admin types. Mirrors giftshop.catalog.Slugs.
 */
export function slugFromName(name: string): string {
  const slug = name
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase()
    .replaceAll('&', ' and ')
    .replace(/['’]/g, '')
    .replace(/[^a-z0-9]+/g, '-')
    .slice(0, 100);
  return slug.replace(/^-/, '').replace(/-$/, '');
}

/** Same rule as the backend: lower-case letters and digits joined by single hyphens. */
export const SLUG_PATTERN = /^[a-z0-9]+(-[a-z0-9]+)*$/;
