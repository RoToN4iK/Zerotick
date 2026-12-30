import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Auth } from '../../core/auth/auth';

describe('SignupPage', () => {
  async function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/signup');
    const page = harness.routeNativeElement!;
    const button = () => page.querySelector<HTMLButtonElement>('form button')!;

    const field = (type: string) => page.querySelector<HTMLInputElement>(`input[type="${type}"]`);

    function send(name = 'Anna', email = 'anna@zerotick.test', password = 'correct-horse-1') {
      expect(field('text'), 'a name field').not.toBeNull();
      expect(field('email'), 'an email field').not.toBeNull();
      expect(field('password'), 'a password field').not.toBeNull();
      expect(button(), 'a button in the form').not.toBeNull();
      field('text')!.value = name;
      field('email')!.value = email;
      field('password')!.value = password;
      const submit = new Event('submit', { cancelable: true });
      page.querySelector('form')!.dispatchEvent(submit);
      harness.detectChanges();
      expect(submit.defaultPrevented, 'the page must not reload').toBe(true);
      return TestBed.inject(HttpTestingController).expectOne('/api/auth/register');
    }

    async function fail(status: number, code: string | null) {
      send().flush(code && { code }, { status, statusText: 'Refused' });
      await new Promise((resolve) => setTimeout(resolve));
      harness.detectChanges();
      return page.textContent!;
    }

    return { harness, button, field, send, fail };
  }

  it('sends the name, the email and the password', async () => {
    const { send } = await open();
    const { request } = send('Anna', 'anna@zerotick.test', 'secret-word');
    expect(request.method).toBe('POST');
    expect(request.body).toEqual({
      displayName: 'Anna',
      email: 'anna@zerotick.test',
      password: 'secret-word',
    });
  });

  it('logs in right after signing up', async () => {
    const { send } = await open();
    send().flush({ accessToken: 'fresh-token', expiresIn: 900 });
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/catalog'));
    expect(TestBed.inject(Auth).token()).toBe('fresh-token');
  });

  it('says when the email is taken', async () => {
    const { button, fail } = await open();
    expect(await fail(409, 'EMAIL_TAKEN')).toContain('This email is already registered');
    expect(TestBed.inject(Router).url).toBe('/signup');
    expect(button().disabled).toBe(false);
  });

  it('says when the server does not answer', async () => {
    const { fail } = await open();
    expect(await fail(502, null)).toContain('Could not sign up');
  });

  it('does not allow a second click while waiting', async () => {
    const { button, send } = await open();
    expect(button().disabled).toBe(false);
    send();
    expect(button().disabled).toBe(true);
  });

  it('checks the fields before sending', async () => {
    const { field } = await open();
    expect(field('text')!.required).toBe(true);
    expect(field('text')!.minLength).toBe(2);
    expect(field('text')!.maxLength).toBe(40);
    expect(field('email')!.required).toBe(true);
    expect(field('password')!.required).toBe(true);
    expect(field('password')!.minLength).toBe(8);
    expect(field('password')!.autocomplete).toBe('new-password');
  });

  it.each([
    ['Ivan', true],
    ['Štefan Kováč', true],
    ["Anne-Marie O'Neil", true],
    ['RoToN4iK', true],
    ['Іван', false],
    ['Ivаn', false],
  ])('checks that %s is written in Latin letters: %s', async (name, valid) => {
    const { field } = await open();
    field('text')!.value = name;
    expect(field('text')!.validity.patternMismatch).toBe(!valid);
  });

  it.each(['/login', '/signup'])('has both tabs on %s', async (url) => {
    const { harness } = await open();
    await harness.navigateByUrl(url);
    harness.detectChanges();
    const page = harness.routeNativeElement!;
    expect(page.querySelector('.tabs a[href="/login"]')?.textContent).toContain('Log in');
    expect(page.querySelector('.tabs a[href="/signup"]')?.textContent).toContain('Sign up');
    expect(page.querySelector('.tabs a.active')?.getAttribute('href')).toBe(url);
  });
});
