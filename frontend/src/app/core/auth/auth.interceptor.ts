import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { Auth } from './auth';
import { inject } from '@angular/core';
import { catchError, from, switchMap } from 'rxjs';

function withToken(request: HttpRequest<unknown>, token: string) {
  return request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(Auth);
  const token = auth.token();
  const ours = request.url.startsWith('/api/') && !request.url.startsWith('/api/auth/');

  if (!token || !ours) {
    return next(request);
  }

  return next(withToken(request, token)).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status !== 401) {
        throw error;
      }

      return from(auth.refresh()).pipe(switchMap((fresh) => next(withToken(request, fresh))));
    }),
  );
};
