import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Auth } from './auth/auth';
import { Navbar } from './navbar';

describe('Navbar', () => {
  const theme = () => document.documentElement.getAttribute('data-bs-theme');

  beforeEach(() =>
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClientTesting()] }),
  );

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-bs-theme');
  });

  async function open() {
    const fixture = TestBed.createComponent(Navbar);
    await fixture.whenStable();
    const click = async () => {
      const button = [...fixture.nativeElement.querySelectorAll('button')].find((b) =>
        b.textContent.includes('theme'),
      );
      expect(button, 'a theme button in the navbar').toBeDefined();
      button.click();
      await fixture.whenStable();
    };
    return { fixture, click };
  }

  it('is light at first', async () => {
    await open();
    expect(theme()).toBe('light');
  });

  it('switches to dark and back', async () => {
    const { click } = await open();
    await click();
    expect(theme()).toBe('dark');
    await click();
    expect(theme()).toBe('light');
  });

  it('remembers the choice', async () => {
    const { fixture, click } = await open();
    await click();
    fixture.destroy();
    document.documentElement.removeAttribute('data-bs-theme');

    await open();
    expect(theme()).toBe('dark');
  });

  it('links to the login page', async () => {
    const { fixture } = await open();
    expect(fixture.nativeElement.querySelector('a[href="/login"]')?.textContent).toContain(
      'Log in',
    );
  });

  async function logIn() {
    const { fixture } = await open();
    const navbar = fixture.nativeElement as HTMLElement;
    TestBed.inject(Auth).token.set('my-token');
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/api/me').flush({
      id: 4,
      email: 'anna@zerotick.test',
      displayName: 'Anna',
      role: 'BUYER',
      alias: 'Bidder #4E1C07',
    });
    await fixture.whenStable();
    const logOut = () =>
      [...navbar.querySelectorAll('button')].find((b) => b.textContent!.includes('Log out'));
    return { fixture, navbar, logOut };
  }

  it('does not ask who a guest is', async () => {
    const { fixture } = await open();
    TestBed.inject(HttpTestingController).expectNone('/api/me');
    expect(fixture.nativeElement.textContent).not.toContain('Log out');
  });

  it('shows who is logged in', async () => {
    const { navbar, logOut } = await logIn();
    expect(navbar.textContent).toContain('Anna');
    expect(logOut()).toBeDefined();
    expect(navbar.querySelector('a[href="/login"]')).toBeNull();
  });

  it('logs out', async () => {
    const { fixture, navbar, logOut } = await logIn();
    logOut()!.click();
    const request = TestBed.inject(HttpTestingController).expectOne('/api/auth/logout');
    expect(request.request.method).toBe('POST');
    request.flush(null, { status: 204, statusText: 'No Content' });

    await vi.waitFor(() => expect(TestBed.inject(Auth).token()).toBeNull());
    await fixture.whenStable();
    expect(navbar.textContent).not.toContain('Anna');
    expect(navbar.querySelector('a[href="/login"]')).not.toBeNull();
  });
});
