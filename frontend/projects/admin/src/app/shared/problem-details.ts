import { HttpErrorResponse } from '@angular/common/http';

/**
 * Reads the backend's RFC 9457 problem responses: "detail" is a message written for the admin,
 * "errors" maps form field names to messages (validation failures).
 */
export function problemMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    const detail = (error.error as { detail?: unknown } | null)?.detail;
    if (typeof detail === 'string' && detail.length > 0 && error.status >= 400 && error.status < 500) {
      return detail;
    }
    if (error.status === 0) {
      return 'The server cannot be reached. Check your connection and try again.';
    }
  }
  return fallback;
}

export function fieldProblems(error: unknown): Record<string, string> {
  if (error instanceof HttpErrorResponse && error.status === 400) {
    const errors = (error.error as { errors?: unknown } | null)?.errors;
    if (errors && typeof errors === 'object') {
      return errors as Record<string, string>;
    }
  }
  return {};
}
