import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Role } from './api/users';
import { Auth } from './auth/auth';
import { Ping } from './live/ping';
import { Navbar } from './navbar';

const wallet = {
  deposit: 10000,
  buyingPower: 100000,
  reserved: 14250,
  available: 85750,
  selfDepositRemaining: 2000,
  recentEntries: [],
};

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

  it('changes all the colors at once', async () => {
    const { click } = await open();
    const root = document.documentElement;
    const changing: boolean[] = [];
    const set = root.setAttribute.bind(root);
    const spy = vi.spyOn(root, 'setAttribute').mockImplementation((name, value) => {
      changing.push(root.classList.contains('changing-theme'));
      set(name, value);
    });
    await click();
    spy.mockRestore();
    expect(changing).toEqual([true]);
    expect(theme()).toBe('dark');
    expect(root.classList).not.toContain('changing-theme');
  });

  it('remembers the choice', async () => {
    const { fixture, click } = await open();
    await click();
    fixture.destroy();
    document.documentElement.removeAttribute('data-bs-theme');

    await open();
    expect(theme()).toBe('dark');
  });

  it('switches the sound off and on', async () => {
    const { fixture } = await open();
    const sound = () => {
      const buttons = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')];
      return buttons.find((button) => button.textContent.includes('Sound'))!;
    };
    expect(sound().textContent).toContain('Sound off');
    sound().click();
    await fixture.whenStable();
    expect(TestBed.inject(Ping).enabled()).toBe(false);
    expect(sound().textContent).toContain('Sound on');
  });

  it('links to the login page', async () => {
    const { fixture } = await open();
    expect(fixture.nativeElement.querySelector('a[href="/login"]')?.textContent).toContain(
      'Log in',
    );
  });

  async function logIn(role: Role = 'BUYER', walletStatus = 200) {
    const { fixture } = await open();
    const navbar = fixture.nativeElement as HTMLElement;
    TestBed.inject(Auth).token.set('my-token');
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/api/me').flush({
      id: 4,
      email: 'anna@zerotick.test',
      displayName: 'Anna',
      role,
      alias: 'Bidder #4E1C07',
    });
    await vi.waitFor(() => {
      TestBed.tick();
      expect(navbar.textContent).toContain('Anna');
    });
    TestBed.tick();
    const asked = TestBed.inject(HttpTestingController).match('/api/me/wallet');
    asked.forEach((request) =>
      request.flush(walletStatus === 200 ? wallet : null, { status: walletStatus, statusText: '' }),
    );
    await fixture.whenStable();
    const logOut = () =>
      [...navbar.querySelectorAll('button')].find((b) => b.textContent!.includes('Log out'));
    return { fixture, navbar, logOut, asked: asked.length };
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

  describe('balance', () => {
    it('shows a buyer how much they can still bid', async () => {
      const { navbar, asked } = await logIn();
      expect(asked).toBe(1);
      expect(navbar.querySelector('.balance')?.textContent).toContain('€85,750');
    });

    it.each<Role>(['SELLER', 'ADMIN'])('is not for the role %s', async (role) => {
      const { navbar, asked } = await logIn(role);
      expect(asked).toBe(0);
      expect(navbar.textContent).toContain('Anna');
      expect(navbar.querySelector('.balance')).toBeNull();
    });

    it('keeps the navbar when the wallet does not load', async () => {
      const { navbar, asked } = await logIn('BUYER', 502);
      expect(asked).toBe(1);
      expect(navbar.textContent).toContain('Anna');
      expect(navbar.querySelector('.balance')).toBeNull();
    });

    it('goes away after the log out', async () => {
      const { fixture, navbar, logOut } = await logIn();
      expect(navbar.querySelector('.balance')).not.toBeNull();
      logOut()!.click();
      TestBed.inject(HttpTestingController).expectOne('/api/auth/logout').flush(null);
      await vi.waitFor(() => expect(TestBed.inject(Auth).token()).toBeNull());
      await fixture.whenStable();
      expect(navbar.querySelector('.balance')).toBeNull();
    });
  });
});
