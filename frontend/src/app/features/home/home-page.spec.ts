import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { DemoOptions } from '../../core/api/demo';
import { Auth } from '../../core/auth/auth';
import { Wallet } from '../../core/wallet/wallet';

const OPTIONS: DemoOptions = {
  presets: [
    { name: 'Quick sale', lanes: 1, cars: 3, bots: ['Max'] },
    { name: 'Full house', lanes: 3, cars: 4, bots: ['Max', 'Nina'] },
  ],
  bots: [
    { name: 'Max', loves: [] },
    { name: 'Nina', loves: ['PORSCHE', 'BMW'] },
  ],
};

describe('HomePage', () => {
  async function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/');
    const page = harness.routeNativeElement!;
    const http = TestBed.inject(HttpTestingController);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    async function settle() {
      await new Promise((resolve) => setTimeout(resolve));
      harness.detectChanges();
    }

    async function load() {
      http.expectOne('/api/demo').flush(OPTIONS);
      await settle();
    }

    const button = (text: string) =>
      [...page.querySelectorAll<HTMLButtonElement>('button')].find(
        (b) => b.getAttribute('aria-label') === text || b.textContent!.trim() === text,
      )!;
    const choose = (label: string) =>
      [...page.querySelectorAll('label')].find((l) => l.textContent!.trim().startsWith(label))!;
    const inGroup = (legend: string, label: string) => {
      const group = [...page.querySelectorAll('fieldset')].find((f) =>
        f.querySelector('legend')!.textContent!.includes(legend),
      )!;
      return [...group.querySelectorAll('label')].find((l) => l.textContent!.trim() === label)!;
    };
    const sent = () =>
      http.expectOne(({ method, url }) => method === 'POST' && url === '/api/demo');

    return { harness, page, http, navigate, settle, load, button, choose, inGroup, sent };
  }

  it('describes every preset', async () => {
    const { page, load } = await open();
    await load();
    expect(page.textContent).toContain('3 cars, 1 bot');
    expect(page.textContent).toContain('3 lanes at once, 4 cars each, 2 bots');
  });

  it('starts a preset and opens its lane', async () => {
    const { load, button, sent, settle, navigate } = await open();
    await load();
    button('Start Quick sale').click();
    const request = sent();
    expect(request.request.body).toEqual({ lanes: 1, cars: 3, bots: ['Max'] });

    request.flush({ accessToken: 'guest-token', expiresIn: 900, laneIds: [42] });
    await settle();
    expect(TestBed.inject(Auth).token()).toBe('guest-token');
    expect(navigate).toHaveBeenCalledWith('/live/42');
  });

  it('opens the list when there are many lanes', async () => {
    const { load, button, sent, settle, navigate } = await open();
    await load();
    button('Start Full house').click();
    sent().flush({ accessToken: 'guest-token', expiresIn: 900, laneIds: [1, 2, 3] });
    await settle();
    expect(navigate).toHaveBeenCalledWith('/live');
  });

  it('sends own settings', async () => {
    const { harness, load, button, choose, inGroup, sent } = await open();
    await load();
    choose('Max').querySelector('input')!.click();
    inGroup('Lanes', '2').querySelector('input')!.click();
    inGroup('Cars', '5').querySelector('input')!.click();
    harness.detectChanges();
    button('Start my demo').click();
    expect(sent().request.body).toEqual({ lanes: 2, cars: 5, bots: ['Nina'] });
  });

  it('needs at least one bot', async () => {
    const { harness, page, load, button, choose } = await open();
    await load();
    choose('Max').querySelector('input')!.click();
    choose('Nina').querySelector('input')!.click();
    harness.detectChanges();
    expect(button('Start my demo').disabled).toBe(true);
    expect(page.textContent).toContain('Invite at least one bot');
  });

  it('cannot be started twice', async () => {
    const { harness, load, button } = await open();
    await load();
    button('Start Quick sale').click();
    harness.detectChanges();
    expect(button('Start Quick sale').disabled).toBe(true);
    expect(button('Start Full house').disabled).toBe(true);
    expect(button('Start my demo').disabled).toBe(true);
  });

  it('says when the demo did not start', async () => {
    const { page, load, button, sent, settle, navigate } = await open();
    await load();
    button('Start Quick sale').click();
    sent().flush(null, { status: 500, statusText: 'Server Error' });
    await settle();
    expect(page.querySelector('[role="alert"]')!.textContent).toContain('Could not start the demo');
    expect(button('Start Quick sale').disabled).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('says when too many demos are running', async () => {
    const { page, load, button, sent, settle } = await open();
    await load();
    button('Start Quick sale').click();
    sent().flush({ code: 'TOO_MANY_DEMOS' }, { status: 503, statusText: 'Service Unavailable' });
    await settle();
    expect(page.querySelector('[role="alert"]')!.textContent).toContain(
      'Too many demos are running',
    );
  });

  it('offers the catalog when there is no demo', async () => {
    const { page, http, settle } = await open();
    http.expectOne('/api/demo').flush(null, { status: 404, statusText: 'Not Found' });
    await settle();
    expect(page.textContent).toContain('not available');
    expect(page.querySelector('a')!.getAttribute('href')).toBe('/catalog');
  });

  it('forgets the previous user and wallet', async () => {
    const { http, load, button, sent, settle } = await open();
    await load();
    const auth = TestBed.inject(Auth);
    const wallet = TestBed.inject(Wallet);
    auth.token.set('anna-token');
    await settle();
    http.expectOne('/api/me').flush({ id: 1, displayName: 'Anna', role: 'BUYER' });
    await settle();
    http.expectOne('/api/me/wallet').flush({ available: 100 });
    await settle();

    button('Start Quick sale').click();
    sent().flush({ accessToken: 'guest-token', expiresIn: 900, laneIds: [42] });
    await settle();
    http.expectOne('/api/me').flush({ id: 2, displayName: 'Guest', role: 'BUYER' });
    await settle();
    http.expectOne('/api/me/wallet').flush({ available: 100000 });
    await settle();
    expect(auth.user.value()!.displayName).toBe('Guest');
    expect(wallet.balance.value()!.available).toBe(100000);
  });
});
