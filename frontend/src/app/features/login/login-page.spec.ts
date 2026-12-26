import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Auth } from '../../core/auth/auth';

describe('LoginPage', () => {
  async function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/login');
    const page = harness.routeNativeElement!;
    const button = () => page.querySelector<HTMLButtonElement>('form button')!;

    function send(email = 'anna@zerotick.test', password = 'correct-horse-1') {
      const field = (type: string) => page.querySelector<HTMLInputElement>(`input[type="${type}"]`);
      expect(field('email'), 'an email field').not.toBeNull();
      expect(field('password'), 'a password field').not.toBeNull();
      expect(button(), 'a button in the form').not.toBeNull();
      field('email')!.value = email;
      field('password')!.value = password;
      const submit = new Event('submit', { cancelable: true });
      page.querySelector('form')!.dispatchEvent(submit);
      harness.detectChanges();
      expect(submit.defaultPrevented, 'the page must not reload').toBe(true);
      return TestBed.inject(HttpTestingController).expectOne('/api/auth/login');
    }

    async function fail(status: number, code: string | null) {
      send().flush(code && { code }, { status, statusText: 'Refused' });
      await new Promise((resolve) => setTimeout(resolve));
      harness.detectChanges();
      return page.textContent!;
    }

    return { harness, button, send, fail };
  }

  it('sends the email and the password', async () => {
    const { send } = await open();
    const { request } = send('anna@zerotick.test', 'secret-word');
    expect(request.method).toBe('POST');
    expect(request.body).toEqual({ email: 'anna@zerotick.test', password: 'secret-word' });
  });

  it('keeps the token and opens the catalog', async () => {
    const { send } = await open();
    send().flush({ accessToken: 'fresh-token', expiresIn: 900 });
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/catalog'));
    expect(TestBed.inject(Auth).token()).toBe('fresh-token');
  });

  it('says when the password is wrong', async () => {
    const { fail } = await open();
    expect(await fail(401, 'INVALID_CREDENTIALS')).toContain('Wrong email or password');
    expect(TestBed.inject(Router).url).toBe('/login');
    expect(TestBed.inject(Auth).token()).toBeNull();
  });

  it('says when the account is blocked', async () => {
    const { fail } = await open();
    expect(await fail(403, 'ACCOUNT_BLOCKED')).toContain('This account is blocked');
  });

  it('says when the server does not answer', async () => {
    const { fail } = await open();
    expect(await fail(502, null)).toContain('Could not log in');
  });

  it('forgets the old error on the next try', async () => {
    const { harness, fail, send } = await open();
    await fail(401, 'INVALID_CREDENTIALS');
    send();
    expect(harness.routeNativeElement!.textContent).not.toContain('Wrong');
  });

  it('does not allow a second click while waiting', async () => {
    const { button, fail, send } = await open();
    expect(button().disabled).toBe(false);
    await fail(401, 'INVALID_CREDENTIALS');
    expect(button().disabled).toBe(false);
    send();
    expect(button().disabled).toBe(true);
  });
});
