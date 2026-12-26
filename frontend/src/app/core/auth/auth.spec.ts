import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationInitStatus } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { appConfig } from '../../app.config';
import { Auth } from './auth';

describe('Auth when the site opens', () => {
  function openSite() {
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, provideHttpClientTesting()],
    });
    const start = TestBed.inject(ApplicationInitStatus);
    const request = TestBed.inject(HttpTestingController).expectOne('/api/auth/refresh');
    return { start, request, auth: TestBed.inject(Auth) };
  }

  it('brings the user back', async () => {
    const { start, request, auth } = openSite();
    expect(request.request.method).toBe('POST');
    expect(start.done, 'the site must wait for the answer').toBe(false);

    request.flush({ accessToken: 'new-token', expiresIn: 900 });
    await start.donePromise;
    expect(auth.token()).toBe('new-token');
  });

  it('opens for a guest too', async () => {
    const { start, request, auth } = openSite();
    request.flush({ code: 'INVALID_REFRESH_TOKEN' }, { status: 401, statusText: 'Unauthorized' });
    await start.donePromise;
    expect(auth.token()).toBeNull();
  });

  it('opens even when the server is down', async () => {
    const { start, request, auth } = openSite();
    request.flush(null, { status: 502, statusText: 'Bad Gateway' });
    await start.donePromise;
    expect(auth.token()).toBeNull();
  });
});
