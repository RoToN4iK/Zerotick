import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { LotDetails, LotStatus } from '../../core/api/lots';
import { Role } from '../../core/api/users';
import { Auth } from '../../core/auth/auth';

const golf: LotDetails = {
  id: 7,
  status: 'PRE_BIDDING',
  price: 1500,
  startingBid: 1500,
  currentBid: null,
  reserveMet: null,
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
};

describe('LotPage', () => {
  async function open() {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClientTesting()],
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
    return { page, answer };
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
      expect(text).toContain('Starting price');
      expect(text).toContain('Auction scheduled');
      expect(text).not.toContain('Loading');
    });

    it('shows the current bid', async () => {
      const { answer } = await open();
      const text = await answer({ ...golf, currentBid: 2300, price: 2300 });
      expect(text).toContain('Current bid');
      expect(text).toContain('€2,300');
      expect(text).not.toContain('Starting price');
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
      again.flush({ ...golf, currentBid: 1500, price: 1500 });
      await vi.waitFor(() => {
        TestBed.tick();
        expect(page.querySelector('.deal')?.textContent).toContain('Current bid');
      });
    });
  });
});
