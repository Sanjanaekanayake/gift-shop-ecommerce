/** Returned by GET /api/v1/auth/me and POST /api/v1/auth/login. */
export interface SignedInUser {
  id: string;
  email: string;
  firstName: string;
  lastName: string | null;
  role: 'ADMIN' | 'CUSTOMER';
}
