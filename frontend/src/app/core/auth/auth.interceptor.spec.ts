import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationInitStatus } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { appConfig } from '../../app.config';
import { Auth } from './auth';

describe('authInterceptor', () => {
  function authorization(url: string, token: string | null) {
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, provideHttpClientTesting()],
    });
    TestBed.inject(Auth).token.set(token);
    TestBed.inject(HttpClient).get(url).subscribe();
    const { request } = TestBed.inject(HttpTestingController).expectOne(url);
    return request.headers.get('Authorization');
  }

  it('adds the token to api requests', () => {
    expect(authorization('/api/lots/1', 'my-token')).toBe('Bearer my-token');
  });

  it('adds nothing for a guest', () => {
    expect(authorization('/api/lots/1', null)).toBeNull();
  });

  it('does not send the token to login and refresh', () => {
    expect(authorization('/api/auth/login', 'old-token')).toBeNull();
  });

  it('does not show the token to other sites', () => {
    expect(authorization('https://example.com/api/lots', 'my-token')).toBeNull();
  });
});

describe('authInterceptor with an old token', () => {
  const refused = { status: 401, statusText: 'Unauthorized' };

  async function openSite() {
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const auth = TestBed.inject(Auth);
    const start = TestBed.inject(ApplicationInitStatus);
    http.expectOne('/api/auth/refresh').flush({ accessToken: 'old', expiresIn: 900 });
    await start.donePromise;
    http.match('/api/me').forEach((r) => r.flush({ id: 4, displayName: 'Anna' }));

    const answers: unknown[] = [];
    const ask = (url: string) =>
      TestBed.inject(HttpClient)
        .get(url)
        .subscribe({
          next: (body) => answers.push(body),
          error: (e: HttpErrorResponse) => answers.push(e.status),
        });
    const settle = () => new Promise((resolve) => setTimeout(resolve));
    return { http, auth, answers, ask, settle };
  }

  it('gets a new token and repeats the request', async () => {
    const { http, auth, answers, ask, settle } = await openSite();
    ask('/api/lots');
    http.expectOne('/api/lots').flush(null, refused);
    await settle();
    expect(answers).toEqual([]);

    http.expectOne('/api/auth/refresh').flush({ accessToken: 'new', expiresIn: 900 });
    await settle();
    const again = http.expectOne('/api/lots');
    expect(again.request.headers.get('Authorization')).toBe('Bearer new');
    again.flush('lots');
    expect(answers).toEqual(['lots']);
    expect(auth.token()).toBe('new');
  });

  it('asks for one new token when many requests fail together', async () => {
    const { http, answers, ask, settle } = await openSite();
    const urls = ['/api/a', '/api/b', '/api/c', '/api/d', '/api/e'];
    urls.forEach(ask);
    urls.forEach((url) => http.expectOne(url).flush(null, refused));
    await settle();

    http.expectOne('/api/auth/refresh').flush({ accessToken: 'new', expiresIn: 900 });
    await settle();
    urls.forEach((url) => http.expectOne(url).flush(url));
    expect(answers).toEqual(urls);
  });

  it('can get a new token again later', async () => {
    const { http, answers, ask, settle } = await openSite();
    for (const token of ['second', 'third']) {
      ask('/api/lots');
      http.expectOne('/api/lots').flush(null, refused);
      await settle();
      http.expectOne('/api/auth/refresh').flush({ accessToken: token, expiresIn: 900 });
      await settle();
      http.expectOne('/api/lots').flush(token);
    }
    expect(answers).toEqual(['second', 'third']);
  });

  it('logs out when the session is over', async () => {
    const { http, auth, answers, ask, settle } = await openSite();
    ask('/api/lots');
    http.expectOne('/api/lots').flush(null, refused);
    await settle();
    http.expectOne('/api/auth/refresh').flush({ code: 'INVALID_REFRESH_TOKEN' }, refused);
    await settle();
    expect(answers).toEqual([401]);
    expect(auth.token()).toBeNull();
    http.expectNone('/api/lots');
  });

  it('stays logged in when the server is down', async () => {
    const { http, auth, answers, ask, settle } = await openSite();
    ask('/api/lots');
    http.expectOne('/api/lots').flush(null, refused);
    await settle();
    http.expectOne('/api/auth/refresh').flush(null, { status: 502, statusText: 'Bad Gateway' });
    await settle();
    expect(answers).toEqual([502]);
    expect(auth.token()).toBe('old');
  });

  it('does not repeat the request forever', async () => {
    const { http, answers, ask, settle } = await openSite();
    ask('/api/lots');
    http.expectOne('/api/lots').flush(null, refused);
    await settle();
    http.expectOne('/api/auth/refresh').flush({ accessToken: 'new', expiresIn: 900 });
    await settle();
    http.expectOne('/api/lots').flush(null, refused);
    await settle();
    expect(answers).toEqual([401]);
    http.expectNone('/api/auth/refresh');
  });

  it('does not touch other errors', async () => {
    const { http, answers, ask, settle } = await openSite();
    ask('/api/lots');
    http.expectOne('/api/lots').flush(null, { status: 409, statusText: 'Conflict' });
    await settle();
    expect(answers).toEqual([409]);
    http.expectNone('/api/auth/refresh');
  });

  it('keeps the user on the screen while the token changes', async () => {
    const { http, auth, ask, settle } = await openSite();
    TestBed.tick();
    http.match('/api/me').forEach((r) => r.flush({ id: 4, displayName: 'Anna' }));
    await settle();
    expect(auth.user.value()?.displayName).toBe('Anna');

    ask('/api/lots');
    http.expectOne('/api/lots').flush(null, refused);
    await settle();
    http.expectOne('/api/auth/refresh').flush({ accessToken: 'new', expiresIn: 900 });
    await settle();
    TestBed.tick();
    expect(auth.user.value()?.displayName).toBe('Anna');
  });
});
