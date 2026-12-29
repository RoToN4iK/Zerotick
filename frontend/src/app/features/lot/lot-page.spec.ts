import { signal } from '@angular/core';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { Subject } from 'rxjs';
import { LaneMessage } from '../../core/api/lanes';
import { LotDetails, LotStatus } from '../../core/api/lots';
import { LaneFeed } from '../../core/live/lane-feed';
import { Ping } from '../../core/live/ping';
import { Role } from '../../core/api/users';
import { Auth } from '../../core/auth/auth';
import { Wallet } from '../../core/wallet/wallet';

const golf: LotDetails = {
  id: 7,
  status: 'PRE_BIDDING',
  price: 1500,
  startingBid: 1500,
  currentBid: null,
  reserveMet: null,
  photos: [],
  vehicle: {
    id: 3,
    vin: 'WVWZZZ1JZXW000001',
    make: 'VOLKSWAGEN',
    model: 'Golf',
    year: 2019,
    bodyType: null,
    engine: '1.5 TSI',
    fuel: null,
    transmission: null,
    drive: null,
    odometerKm: 84000,
    primaryDamage: 'FRONT_END',
    secondaryDamage: null,
    titleType: 'SALVAGE',
    hasKeys: true,
    runAndDrive: false,
    yard: { id: 1, name: 'Brno South', city: 'Brno', country: 'CZ' },
    createdAt: '2026-12-26T10:00:00Z',
  },
  bids: [],
  laneId: 5,
  nextBid: 1500,
  leader: null,
  closesAt: null,
  lastChance: false,
  roundSeconds: 15,
  serverTime: '2026-12-26T10:00:00Z',
};

describe('LotPage', () => {
  beforeEach(() => (HTMLElement.prototype.animate = vi.fn()));
  afterEach(() => Reflect.deleteProperty(HTMLElement.prototype, 'animate'));

  async function open() {
    const messages = new Subject<LaneMessage>();
    const watch = vi.fn((_: number | string) => messages);
    const connected$ = new Subject<void>();
    const play = vi.fn(() => Promise.resolve());
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClientTesting(),
        { provide: LaneFeed, useValue: { watch, connected$, lost: signal(false) } },
        { provide: Ping, useValue: { play, tick: vi.fn(), outbid: vi.fn(), closed: vi.fn() } },
        { provide: Wallet, useValue: { balance: { reload: vi.fn() } } },
      ],
    });
    const harness = await RouterTestingHarness.create('/lots/7');
    const page = harness.routeNativeElement!;
    const answer = async (body: LotDetails | null, status = 200) => {
      TestBed.inject(HttpTestingController)
        .expectOne('/api/lots/7')
        .flush(body, { status, statusText: 'Answer' });
      await harness.fixture.whenStable();
      return page.textContent!.replace(/\s+/g, ' ');
    };
    return { harness, page, answer, messages, watch, play, connected$ };
  }

  describe('price', () => {
    it('says that the lot is loading', async () => {
      const { page } = await open();
      expect(page.textContent).toContain('Loading');
    });

    it('shows the car and the starting price', async () => {
      const { page, answer } = await open();
      const text = await answer(golf);
      expect(page.querySelector('h1')?.textContent).toContain('2019 VOLKSWAGEN Golf');
      expect(page.querySelector('.deal strong')?.textContent).toContain('€1,500');
      expect(text).toContain('No bids yet');
      expect(text).toContain('Next bid €1,500');
      expect(text).not.toContain('Loading');
    });

    it('shows the current bid', async () => {
      const { answer } = await open();
      const text = await answer({
        ...golf,
        currentBid: 2300,
        price: 2300,
        leader: 'Bidder #7242A0',
        bids: [{ amount: 2300, bidder: 'Bidder #7242A0', createdAt: golf.serverTime }],
      });
      expect(text).toContain('€2,300');
      expect(text).toContain('Bidder #7242A0 leads');
      expect(text).not.toContain('No bids yet');
    });

    it('says when the lot could not be loaded', async () => {
      const { answer } = await open();
      expect(await answer(null, 500)).toContain('Could not load the lot');
    });
  });

  describe('car', () => {
    it('shows the facts', async () => {
      const { page, answer } = await open();
      await answer(golf);
      const facts = page.querySelector('dl')?.textContent.replace(/\s+/g, ' ');
      for (const fact of ['WVWZZZ1JZXW000001', '84,000 km', 'Front end', 'Salvage', 'Brno South']) {
        expect(facts).toContain(fact);
      }
      expect(facts).toMatch(/Keys\s*Yes/);
      expect(facts).toMatch(/Runs and drives\s*No/);
      expect(page.querySelector('app-damage-diagram')).not.toBeNull();
      expect(page.querySelector('app-gallery')).toBeNull();
    });

    it('shows photos instead of the diagram', async () => {
      const { page, answer } = await open();
      await answer({ ...golf, photos: ['https://photos.test/front.jpeg'] });
      expect(page.querySelector('app-gallery img')?.getAttribute('src')).toBe(
        'https://photos.test/front.jpeg',
      );
      expect(page.querySelector('app-damage-diagram')).toBeNull();
    });

    it('hides unknown facts', async () => {
      const { page, answer } = await open();
      await answer(golf);
      const facts = page.querySelector('dl')?.textContent;
      expect(facts).toContain('1.5 TSI');
      expect(facts).not.toContain('Fuel');
      expect(facts).not.toContain('Also damaged');
    });

    it('names the second damage in plain words', async () => {
      const { page, answer } = await open();
      await answer({ ...golf, vehicle: { ...golf.vehicle, secondaryDamage: 'REAR_END' } });
      expect(page.querySelector('dl')?.textContent).toMatch(/Also damaged\s*Rear end/);
    });
  });

  describe('bids', () => {
    it('shows bids from the newest', async () => {
      const { page, answer } = await open();
      await answer({
        ...golf,
        currentBid: 1550,
        bids: [
          { amount: 1550, bidder: 'Bidder #A7F2', createdAt: '2026-12-26T10:05:00Z' },
          { amount: 1500, bidder: 'Bidder #03BC', createdAt: '2026-12-26T10:04:00Z' },
        ],
      });
      const bids = [...page.querySelectorAll('.bids li')].map((li) => li.textContent);
      expect(bids).toHaveLength(2);
      expect(bids[0]).toContain('€1,550');
      expect(bids[0]).toContain('Bidder #A7F2');
      expect(bids[1]).toContain('€1,500');
    });

    it('says when there are no bids', async () => {
      const { answer } = await open();
      expect(await answer(golf)).toContain('No bids yet');
    });

    it('tells whether the reserve is met', async () => {
      const { answer } = await open();
      expect(await answer({ ...golf, reserveMet: false })).toContain('Reserve not met');
    });

    it('tells when there is no reserve', async () => {
      const { answer } = await open();
      expect(await answer(golf)).toContain('No reserve');
    });
  });

  describe('live', () => {
    const bid = (lotId: number): LaneMessage => ({
      type: 'BID_PLACED',
      seq: 4,
      laneId: 5,
      serverTime: golf.serverTime,
      lotId,
      amount: 1550,
      nextBid: 1600,
      leader: 'Bidder #7242A0',
      closesAt: golf.serverTime,
      roundSeconds: 15,
      lotStatus: 'LIVE',
    });

    it('shows a new bid without a page refresh', async () => {
      const { page, answer, messages, watch } = await open();
      await answer({ ...golf, status: 'LIVE' });
      expect(watch.mock.calls.map(([lane]) => String(lane))).toEqual(['5']);

      messages.next(bid(7));
      const again = await vi.waitFor(() => {
        TestBed.tick();
        return TestBed.inject(HttpTestingController).expectOne('/api/lots/7');
      });
      expect(page.querySelector('h1')?.textContent).toContain('Golf');
      const bids = [{ amount: 1550, bidder: 'Bidder #7242A0', createdAt: golf.serverTime }];
      again.flush({ ...golf, status: 'LIVE', price: 1550, leader: 'Bidder #7242A0', bids });
      await vi.waitFor(() => {
        TestBed.tick();
        expect(page.querySelector('.deal')?.textContent).toContain('€1,550');
      });
      expect(page.querySelectorAll('.bids li')).toHaveLength(1);
      expect(watch).toHaveBeenCalledTimes(1);
    });

    it('does not care about other lots of the lane', async () => {
      const { answer, messages } = await open();
      await answer({ ...golf, status: 'LIVE' });
      expect(messages.observed).toBe(true);
      messages.next(bid(8));
      TestBed.tick();
      TestBed.inject(HttpTestingController).expectNone('/api/lots/7');
    });

    it('does not listen when the lot has no lane', async () => {
      const { answer, watch } = await open();
      await answer({ ...golf, status: 'LISTED', laneId: null, nextBid: null });
      expect(watch).not.toHaveBeenCalled();
    });

    it('makes a sound only for a bid on this lot', async () => {
      const { answer, messages, play } = await open();
      await answer({ ...golf, status: 'LIVE' });
      messages.next(bid(8));
      expect(play).not.toHaveBeenCalled();
      messages.next(bid(7));
      expect(play).toHaveBeenCalledOnce();
    });

    it('stops listening when the page is closed', async () => {
      const { harness, answer, messages } = await open();
      await answer(golf);
      expect(messages.observed).toBe(true);
      await harness.navigateByUrl('/does-not-exist');
      expect(messages.observed).toBe(false);
    });
  });

  it('says when there is no such lot', async () => {
    const { answer } = await open();
    const text = await answer(null, 404);
    expect(text).toContain('There is no such lot');
    expect(text).not.toContain('Could not load');
  });

  describe('my bid', () => {
    async function openAs(role: Role | null, status: LotStatus = 'PRE_BIDDING') {
      const { page, answer } = await open();
      const http = TestBed.inject(HttpTestingController);
      if (role) {
        TestBed.inject(Auth).token.set('my-token');
        TestBed.tick();
        http
          .expectOne('/api/me')
          .flush({ id: 4, email: 'a@b.c', displayName: 'Anna', role, alias: 'Bidder #4E1C07' });
      }
      await answer({ ...golf, status });
      return { page, http };
    }

    it.each<LotStatus>(['PRE_BIDDING', 'LIVE'])(
      'lets a buyer bid when the lot is %s',
      async (s) => {
        const { page } = await openAs('BUYER', s);
        expect(page.querySelector('app-max-bid')).not.toBeNull();
      },
    );

    it.each<LotStatus>(['LISTED', 'ON_APPROVAL', 'SOLD', 'PAID', 'NOT_SOLD'])(
      'hides the form when the lot is %s',
      async (s) => {
        const { page } = await openAs('BUYER', s);
        expect(page.querySelector('app-max-bid')).toBeNull();
      },
    );

    it('invites a guest to log in', async () => {
      const { page } = await openAs(null);
      expect(page.querySelector('app-max-bid')).toBeNull();
      expect(page.querySelector('a[href="/login"]')?.textContent).toContain('Log in to bid');
    });

    it.each<Role>(['SELLER', 'ADMIN'])('hides the form from %s', async (role) => {
      const { page } = await openAs(role);
      expect(page.querySelector('app-max-bid')).toBeNull();
      expect(page.querySelector('a[href="/login"]')).toBeNull();
    });

    it('refreshes the price without hiding the page', async () => {
      const { page, http } = await openAs('BUYER');
      const form = page.querySelector('app-max-bid form')!;
      form.querySelector('input')!.value = '2000';
      form.dispatchEvent(new Event('submit', { cancelable: true }));
      http
        .expectOne('/api/lots/7/max-bids')
        .flush({ lotId: 7, maxAmount: 2000, status: 'ACTIVE', currentBid: 1500, leading: true });
      const again = await vi.waitFor(() => {
        TestBed.tick();
        return http.expectOne('/api/lots/7');
      });

      expect(page.querySelector('h1')?.textContent).toContain('Golf');
      expect(page.querySelector('app-max-bid form')).toBe(form);
      again.flush({ ...golf, currentBid: 1500, leader: 'Bidder #4E1C07' });
      await vi.waitFor(() => {
        TestBed.tick();
        expect(page.querySelector('.deal')?.textContent).toContain('You are leading');
      });
    });
  });

  describe('connection', () => {
    it('reads the lot again when the connection is back', async () => {
      const { harness, page, answer, connected$ } = await open();
      await answer({ ...golf, laneId: 5 });
      connected$.next();
      await vi.waitFor(() => {
        TestBed.tick();
        TestBed.inject(HttpTestingController)
          .expectOne('/api/lots/7')
          .flush({ ...golf, laneId: 5, price: 2300 });
      });
      await harness.fixture.whenStable();
      expect(page.querySelector('.deal strong')?.textContent).toContain('€2,300');
    });

    it('forgets the connection when the page is closed', async () => {
      const { harness, answer, connected$ } = await open();
      await answer({ ...golf, laneId: 5 });
      expect(connected$.observed).toBe(true);
      harness.fixture.destroy();
      expect(connected$.observed).toBe(false);
    });
  });

  describe('payment', () => {
    const ME = 'Bidder #4E1C07';

    async function openWon(status: LotStatus, leader: string, loggedIn = true) {
      const { page, answer } = await open();
      const http = TestBed.inject(HttpTestingController);
      if (loggedIn) {
        TestBed.inject(Auth).token.set('my-token');
        TestBed.tick();
        http
          .expectOne('/api/me')
          .flush({ id: 4, email: 'a@b.c', displayName: 'Anna', role: 'BUYER', alias: ME });
      }
      const text = await answer({ ...golf, status, leader, price: 1200, nextBid: null });
      return { page, http, text };
    }

    it('lets the winner pay', async () => {
      const { page, text } = await openWon('SOLD', ME);
      expect(text).toContain('You won');
      expect(page.querySelector('app-pay button')?.textContent).toContain('Pay €1,200');
    });

    it('shows the lot as paid after the payment', async () => {
      const { page, http } = await openWon('SOLD', ME);
      page.querySelector<HTMLButtonElement>('app-pay button')!.click();
      http.expectOne('/api/lots/7/pay').flush({});
      const again = await vi.waitFor(() => {
        TestBed.tick();
        return http.expectOne('/api/lots/7');
      });
      again.flush({ ...golf, status: 'PAID', leader: ME, price: 1200, nextBid: null });
      await vi.waitFor(() => {
        TestBed.tick();
        expect(page.textContent).toContain('Paid. The car is yours');
      });
      expect(page.querySelector('app-pay')).toBeNull();
    });

    it.each<[LotStatus, string, boolean]>([
      ['SOLD', 'Bidder #7242A0', true],
      ['SOLD', ME, false],
      ['PAID', ME, true],
      ['ON_APPROVAL', ME, true],
      ['LIVE', ME, true],
    ])('hides the button when the lot is %s, %s leads, logged in: %s', async (...lot) => {
      const { page, text } = await openWon(...lot);
      expect(text).toContain('Golf');
      expect(page.querySelector('app-pay')).toBeNull();
    });

    it('says that it is paid only to the winner', async () => {
      const { text } = await openWon('PAID', 'Bidder #7242A0');
      expect(text).toContain('Sold');
      expect(text).not.toContain('Paid. The car is yours');
    });
  });
});
