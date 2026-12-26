import { HttpErrorResponse } from '@angular/common/http';

export function errorCode(error: unknown): string | null {
  return error instanceof HttpErrorResponse ? (error.error?.code ?? null) : null;
}
